package com.mibotiquin.presentation.ui.screen.home

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mibotiquin.BuildConfig
import com.mibotiquin.MiBotiquinApplication
import com.mibotiquin.data.transfer.CabinetTransferManager
import com.mibotiquin.data.update.UpdateChecker
import com.mibotiquin.di.PreferencesManager
import com.mibotiquin.domain.model.Cabinet
import com.mibotiquin.domain.model.Category
import com.mibotiquin.domain.model.ExpiryStatus
import com.mibotiquin.domain.model.Product
import com.mibotiquin.domain.model.ProductUiModel
import com.mibotiquin.domain.repository.ProductRepository
import com.mibotiquin.domain.usecase.*
import com.mibotiquin.notifications.ExpiryCheckWorker
import com.mibotiquin.notifications.ExpiryNotificationHelper
import com.mibotiquin.ui.UpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val getCabinetsUseCase: GetCabinetsUseCase,
    private val createCabinetUseCase: CreateCabinetUseCase,
    private val deleteCabinetUseCase: DeleteCabinetUseCase,
    private val getProductsUseCase: GetProductsUseCase,
    private val searchProductsUseCase: SearchProductsUseCase,
    private val updateProductQuantityUseCase: UpdateProductQuantityUseCase,
    private val updateProductExpiryDateUseCase: UpdateProductExpiryDateUseCase,
    private val deleteProductUseCase: DeleteProductUseCase,
    private val addProductUseCase: AddProductUseCase,
    private val getProductByBarcodeUseCase: GetProductByBarcodeUseCase,
    private val transferManager: CabinetTransferManager,
    private val preferences: PreferencesManager,
    private val updateChecker: UpdateChecker,
    private val getProspectoUrlUseCase: GetProspectoUrlUseCase,
    private val context: Context,
    private val productRepository: ProductRepository
) : ViewModel() {

    // ---- Configuración ----

    private val _useCamera = MutableStateFlow(preferences.useCamera)
    val useCamera: StateFlow<Boolean> = _useCamera.asStateFlow()

    fun setUseCamera(enabled: Boolean) {
        preferences.useCamera = enabled
        _useCamera.value = enabled
    }

    /** Nombre de la carpeta de copias automáticas; null = sin carpeta (no se hacen) */
    private val _backupFolder = MutableStateFlow(
        if (preferences.backupFolderUri == null) null else preferences.backupFolderDisplayName ?: "Carpeta elegida"
    )
    val backupFolder: StateFlow<String?> = _backupFolder.asStateFlow()

    fun setBackupFolder(uri: Uri): Boolean {
        val ok = preferences.saveBackupFolder(context, uri)
        if (ok) _backupFolder.value = preferences.backupFolderDisplayName ?: "Carpeta elegida"
        else showToast("No se puede usar esa carpeta. Elige otra.")
        return ok
    }

    // ---- Botiquines ----

    val cabinets: StateFlow<List<Cabinet>> = getCabinetsUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _activeCabinet = MutableStateFlow<Cabinet?>(null)
    val activeCabinet: StateFlow<Cabinet?> = _activeCabinet.asStateFlow()

    private val _showCreateCabinet = MutableStateFlow(false)
    val showCreateCabinet: StateFlow<Boolean> = _showCreateCabinet.asStateFlow()

    private val _cabinetToDelete = MutableStateFlow<Cabinet?>(null)
    val cabinetToDelete: StateFlow<Cabinet?> = _cabinetToDelete.asStateFlow()

    private val _transferEvent = MutableStateFlow<String?>(null)
    val transferEvent: StateFlow<String?> = _transferEvent

    // Toast messages para mostrar en la UI
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    init {
        // Al arrancar (VM de scope Activity, una vez por sesión):
        // - con botiquines → restaura el activo persistido (o el primero)
        // - sin ninguno → pide crear el primero (tras setup o tras borrar el último)
        viewModelScope.launch {
            // Versiones anteriores guardaban "Carpeta" como nombre: se relee el real
            val name = withContext(Dispatchers.IO) { preferences.readBackupFolderName(context) }
            if (name != null) _backupFolder.value = name
        }
        viewModelScope.launch {
            val list = getCabinetsUseCase().first()
            if (list.isEmpty()) {
                _showCreateCabinet.value = true
            } else {
                val saved = preferences.activeCabinetId
                _activeCabinet.value = list.firstOrNull { it.id == saved } ?: list.first()
                preferences.activeCabinetId = _activeCabinet.value?.id
            }
            // Comprobación automática de actualizaciones (silenciosa, userInitiated=false)
            checkForUpdate(userInitiated = false)
        }
    }

    // ---- Categorías ----

    val allCategories = productRepository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Category.predefined)

    // Botiquín importado con versión local más nueva
    private val _hasNewerRemote = MutableStateFlow(false)
    val hasNewerRemote: StateFlow<Boolean> = _hasNewerRemote

    // ---- Auto-update ----

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.UpToDate)
    val updateState: StateFlow<UpdateState> = _updateState

    /** Job de la actualización en curso (para poder cancelarla) */
    private var updateJob: kotlinx.coroutines.Job? = null

    val showUpdateDialog: StateFlow<Boolean> = _updateState
        .map { it is UpdateState.Available }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    // ---- Sheet de añadir/editar producto ----

    private val _showProductSheet = MutableStateFlow(false)
    val showProductSheet: StateFlow<Boolean> = _showProductSheet

    private val _editingProduct = MutableStateFlow<ProductUiModel?>(null)
    val editingProduct: StateFlow<ProductUiModel?> = _editingProduct

    // Prospecto para la ficha de edición (lookup CIMA por código al abrir)
    private val _editProspectoUrl = MutableStateFlow<String?>(null)
    val editProspectoUrl: StateFlow<String?> = _editProspectoUrl.asStateFlow()

    fun openEditProduct(product: ProductUiModel) {
        _editingProduct.value = product
        _editProspectoUrl.value = null
        _showProductSheet.value = true
        // Lookup CIMA por CN → chip Prospecto disponible al revisar un artículo ya guardado
        val barcode = product.product.barcode
        if (barcode.isNotBlank()) {
            viewModelScope.launch {
                _editProspectoUrl.value = getProspectoUrlUseCase(barcode)
            }
        }
    }

    fun closeProductSheet() {
        _showProductSheet.value = false
        _editingProduct.value = null
        _editProspectoUrl.value = null
    }

    // ---- Búsqueda / filtros / orden ----

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    // Lista completa del botiquín activo (sin filtros) — base para contadores y filtrado
    private val cabinetProducts: StateFlow<List<ProductUiModel>> =
        _activeCabinet.flatMapLatest { cabinet ->
            if (cabinet == null) flowOf(emptyList()) else getProductsUseCase(cabinet.id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Filtro activo (chip)
    private val _filter = MutableStateFlow(ProductFilter.ALL)
    val filter: StateFlow<ProductFilter> = _filter.asStateFlow()
    fun setFilter(value: ProductFilter) {
        _filter.value = value
        _family.value = null
    }

    /** Familias con productos en el botiquín activo (chips) */
    val families: StateFlow<List<Category>> = cabinetProducts
        .map { list -> list.map { it.product.category }.distinct().sortedBy { it.order } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Familia elegida; se ignora si ya no tiene productos (o al cambiar de botiquín)
    private val _family = MutableStateFlow<String?>(null)
    val familyFilter: StateFlow<String?> =
        combine(_family, families) { name, list -> name?.takeIf { n -> list.any { it.displayName == n } } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setFamilyFilter(name: String) {
        _filter.value = ProductFilter.ALL
        _family.value = name
    }

    /**
     * Lista mostrada: texto (sin acentos; busca en nombre, código y familia) + filtro, lo más urgente primero.
     * Filtrado en memoria: el inventario doméstico es pequeño y permite acentos/familia combinados.
     */
    val products: StateFlow<List<ProductUiModel>> =
        combine(cabinetProducts, _searchQuery, _filter, familyFilter) { list, query, filter, family ->
            val q = query.normalizeForSearch()
            list.filter { p ->
                val matchesQuery = q.isBlank() ||
                        p.product.name.normalizeForSearch().contains(q) ||
                        p.product.barcode.normalizeForSearch().contains(q) ||
                        p.product.category.displayName.normalizeForSearch().contains(q)
                val matchesFilter = when (filter) {
                    ProductFilter.ALL -> true
                    ProductFilter.UPCOMING ->
                        p.expiryStatus == ExpiryStatus.SOON || p.expiryStatus == ExpiryStatus.CRITICAL
                    ProductFilter.EXPIRED -> p.expiryStatus == ExpiryStatus.EXPIRED
                    ProductFilter.EMPTY -> p.expiryStatus == ExpiryStatus.EMPTY
                }
                matchesQuery && matchesFilter &&
                        (family == null || p.product.category.displayName == family)
            }.sortedWith(urgencyOrder)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onSearchQueryChange(query: String) { _searchQuery.value = query.trim() }

    fun onQuantityChange(product: ProductUiModel, newQuantity: Int) {
        viewModelScope.launch { updateProductQuantityUseCase(product.product.id, newQuantity.coerceAtLeast(0)) }
    }

    /** Reponer un agotado: una unidad, con la caducidad de la caja nueva (null = no caduca) */
    fun restock(product: ProductUiModel, expiry: java.time.YearMonth?) {
        viewModelScope.launch {
            try {
                addProductUseCase(
                    product.product.copy(
                        quantity = 1,
                        expiryDate = expiry?.atDay(1)
                            ?.atStartOfDay(java.time.ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
                            ?: product.product.expiryDate,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } catch (e: Exception) {
                _transferEvent.value = "Error al reponer el producto"
            }
        }
    }

    fun onExpiryDateChange(product: ProductUiModel, newExpiryDate: Long) {
        viewModelScope.launch { updateProductExpiryDateUseCase(product.product.id, newExpiryDate) }
    }

    fun onDeleteProduct(product: ProductUiModel) {
        viewModelScope.launch { deleteProductUseCase(product.product.id) }
    }

    fun addProduct(
        barcode: String, name: String, category: Category, quantity: Int, expiryDate: Long,
        isNonPerishable: Boolean = false,
        keepOpen: Boolean = false   // true = "Guardar y añadir otro" (no cerrar el sheet)
    ) {
        val cabinet = _activeCabinet.value ?: return
        viewModelScope.launch {
            val existing = _editingProduct.value?.product
            try {
                val result = addProductUseCase(
                    Product(
                        id = existing?.id ?: 0,
                        barcode = barcode, name = name, category = category,
                        quantity = quantity, expiryDate = expiryDate,
                        cabinetId = cabinet.id,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                        isNonPerishable = isNonPerishable
                    )
                )
                if (result.merged) {
                    _transferEvent.value =
                        "Ya tenías este producto: +$quantity → total ${result.newTotal}"
                }
            } catch (e: Exception) {
                _transferEvent.value = "Error al guardar el producto"
            }
            if (!keepOpen) closeProductSheet()
        }
    }

    // ---- Búsqueda por código de barras (re-escaneo) ----

    fun lookupBarcode(barcode: String) {
        // Re-escaneo: siempre modo nuevo — la deduplicación al guardar decide
        // (suma si misma caja física, nueva entrada si distinta fecha/familia)
        _showProductSheet.value = true
    }

    // ---- Botiquín CRUD ----

    fun selectCabinet(id: String) {
        val cabinet = cabinets.value.firstOrNull { it.id == id } ?: return
        _activeCabinet.value = cabinet
        preferences.activeCabinetId = cabinet.id
    }

    /** Activa un botiquín recién importado (o el primero): consulta fresca, sin depender de [cabinets] */
    private suspend fun activateImported(id: String?) {
        val list = getCabinetsUseCase().first()
        val cabinet = list.firstOrNull { it.id == id } ?: list.firstOrNull() ?: return
        _activeCabinet.value = cabinet
        preferences.activeCabinetId = cabinet.id
        _showCreateCabinet.value = false
    }

    fun onShowCreateCabinet(show: Boolean) { _showCreateCabinet.value = show }

    fun createCabinet(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try {
                val cabinet = createCabinetUseCase(name.trim())
                _activeCabinet.value = cabinet
                preferences.activeCabinetId = cabinet.id
                _showCreateCabinet.value = false
            } catch (e: Exception) {
                // Nombre duplicado u otro error: aviso sin cerrar el diálogo
                showToast(e.message ?: "No se pudo crear el botiquín")
                if (_activeCabinet.value == null) _showCreateCabinet.value = true
            }
        }
    }

    fun onRequestDeleteCabinet(cabinet: Cabinet) { _cabinetToDelete.value = cabinet }
    fun onDismissDeleteCabinet() { _cabinetToDelete.value = null }

    fun deleteCabinet(id: String) {
        viewModelScope.launch {
            deleteCabinetUseCase(id)
            // Consulta fresca: el StateFlow cabinets puede ir desactualizado justo tras el delete
            val remaining = getCabinetsUseCase().first()
            if (remaining.isEmpty()) {
                _activeCabinet.value = null
                preferences.activeCabinetId = null
                _showCreateCabinet.value = true
            } else if (_activeCabinet.value?.id == id) {
                // El eliminado era el activo → pasa al primero restante
                _activeCabinet.value = remaining.first()
                preferences.activeCabinetId = remaining.first().id
            }
            _transferEvent.value = "Botiquín eliminado"
            _cabinetToDelete.value = null
        }
    }

    fun shareCabinet(uri: Uri) {
        val cabinet = _activeCabinet.value ?: return
        viewModelScope.launch {
            val ok = transferManager.exportCabinet(cabinet.id, uri)
            _transferEvent.value = if (ok) "Botiquín exportado" else "Error al exportar"
        }
    }

    /** Compartir botiquín por el share sheet del sistema (WhatsApp, Bluetooth, Quick Share…) */
    fun shareCabinetDirect() {
        val cabinet = _activeCabinet.value ?: return
        viewModelScope.launch {
            val file = transferManager.exportCabinetToShareFile(
                cabinet.id, "botiquin_${cabinet.name.trim()}.json"
            )
            if (file == null) {
                _transferEvent.value = "Error al compartir"
                return@launch
            }
            launchShareSheet(file, "Compartir botiquín")
        }
    }

    /** Compartir backup completo por el share sheet del sistema */
    fun shareBackupDirect() {
        viewModelScope.launch {
            val (file, count) = transferManager.exportAllToShareFile(
                "mibotiquin_backup_${System.currentTimeMillis()}.json"
            )
            if (file == null) {
                _transferEvent.value = "Error al compartir la copia"
                return@launch
            }
            launchShareSheet(file, "Compartir copia ($count botiquines)")
        }
    }

    /** Compartir UN producto por el share sheet (el receptor lo añade a su botiquín activo) */
    fun shareProductDirect(product: ProductUiModel) {
        viewModelScope.launch {
            try {
                val json = transferManager.exportProductJson(product.product)
                val dir = java.io.File(context.cacheDir, "compartir").apply { mkdirs() }
                val file = java.io.File(dir, "producto_${product.product.id}.json")
                file.writeText(json, Charsets.UTF_8)
                launchShareSheet(file, "Compartir producto")
            } catch (e: Exception) {
                _transferEvent.value = "Error al compartir el producto"
            }
        }
    }

    private fun launchShareSheet(file: java.io.File, title: String) {
        val shareUri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            // ClipData: asegura que el permiso de lectura del URI llega a la app destino
            // a través del chooser (quirk conocido de Android)
            clipData = android.content.ClipData.newRawUri(title, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            // El context del VM es applicationContext: exige este flag para startActivity
            // (mismo patrón que installApk) — sin él, AndroidRuntimeException y crash
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun importCabinet(uri: Uri) {
        viewModelScope.launch {
            val result = transferManager.importAny(uri)
            // Chequeo inmediato: los productos importados pueden requerir atención al momento
            when (result) {
                is CabinetTransferManager.ImportResult.Success,
                is CabinetTransferManager.ImportResult.MultiSuccess,
                is CabinetTransferManager.ImportResult.ProductAdded ->
                    ExpiryCheckWorker.runCheck(context)
                else -> Unit
            }
            when (result) {
                is CabinetTransferManager.ImportResult.Success -> {
                    activateImported(result.cabinetId)
                    _transferEvent.value = "Botiquín '${result.name}' importado (${result.productCount} productos)"
                }
                is CabinetTransferManager.ImportResult.MultiSuccess -> {
                    // Móvil nuevo: restaurar la copia evita tener que crear un botiquín
                    if (_activeCabinet.value == null) activateImported(null)
                    _transferEvent.value =
                        "Copia restaurada (${result.cabinetCount} botiquines, ${result.productCount} productos)"
                }
                is CabinetTransferManager.ImportResult.RejectedOlderLocal ->
                    _transferEvent.value = "Importación rechazada: tu versión local es más reciente"
                is CabinetTransferManager.ImportResult.SameData ->
                    _transferEvent.value = "Ya tienes estos datos (nada que importar)"
                is CabinetTransferManager.ImportResult.ProductAdded ->
                    _transferEvent.value =
                        if (result.merged) "Producto '${result.name}' sumado (total ${result.newTotal})"
                        else "Producto '${result.name}' añadido a tu botiquín"
                is CabinetTransferManager.ImportResult.Error ->
                    _transferEvent.value = result.message
            }
        }
    }

    /** Backup completo: TODOS los botiquines a un JSON (vía SAF) */
    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val (ok, count) = transferManager.exportAllTo(uri)
            _transferEvent.value = if (ok) "Copia guardada ($count botiquines)" else "Error al guardar la copia"
        }
    }

    fun onTransferEventShown() { _transferEvent.value = null }

    // ---- Categorías personalizadas ----

    suspend fun addCustomCategory(name: String) {
        try {
            productRepository.addCustomCategory(name)
        } catch (e: Exception) {
            // Sin rethrow: muestra el error y evita crash de la app
            showToast("Error al crear familia: ${e.message}")
        }
    }

    /** Crear familia rápida desde el sheet de producto (callback no-suspend) */
    fun addCustomCategoryQuick(name: String) {
        viewModelScope.launch { addCustomCategory(name) }
    }

    suspend fun renameCustomCategory(id: String, newName: String) {
        try {
            productRepository.renameCustomCategory(id, newName)
        } catch (e: Exception) {
            // Sin rethrow: muestra el error y evita crash de la app
            showToast("Error al renombrar familia: ${e.message}")
        }
    }

    suspend fun deleteCustomCategory(id: String) {
        try {
            productRepository.deleteCustomCategory(id)
        } catch (e: Exception) {
            // Sin rethrow: muestra el error y evita crash de la app
            showToast("Error al eliminar familia: ${e.message}")
        }
    }

    // ---- Avisos de caducidad ----

    /** Día del mes del aviso (1..28) */
    private val _notifDayOfMonth = MutableStateFlow(preferences.notifDayOfMonth)
    val notifDayOfMonth: StateFlow<Int> = _notifDayOfMonth.asStateFlow()

    fun setNotifDayOfMonth(day: Int) {
        preferences.notifDayOfMonth = day
        _notifDayOfMonth.value = preferences.notifDayOfMonth
    }

    /** Hora del día de los avisos (0..23, sin minutos) */
    private val _notifHour = MutableStateFlow(preferences.notifHour)
    val notifHour: StateFlow<Int> = _notifHour.asStateFlow()

    fun setNotifHour(hour: Int) {
        preferences.notifHour = hour
        _notifHour.value = preferences.notifHour
        // Reprogramar la comprobación con la nueva hora
        MiBotiquinApplication.rescheduleExpiryChecks(context)
    }

    /** Productos SOON/CRITICAL/EXPIRED de TODOS los botiquines (pantalla de gestión) */
    val expiringProducts: StateFlow<List<ProductUiModel>> = productRepository.getAllProducts()
        .map { list ->
            list.filter {
                it.expiryStatus == ExpiryStatus.SOON ||
                it.expiryStatus == ExpiryStatus.CRITICAL ||
                it.expiryStatus == ExpiryStatus.EXPIRED
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Productos por revisar con el aviso silenciado en su estado actual */
    val silencedIds: StateFlow<Set<Long>> = combine(expiringProducts, preferences.notifStateChanges) { list, _ ->
        list.filter { p ->
            preferences.notifState(p.product.id)?.let { it.silenced && it.status == p.expiryStatus.name } == true
        }.map { it.product.id }.toSet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Silenciar productos seleccionados (hasta el próximo empeoramiento) */
    fun silenceProducts(products: List<ProductUiModel>) {
        val now = System.currentTimeMillis()
        products.forEach { p ->
            preferences.setNotifState(
                p.product.id, p.expiryStatus.name, now, silenced = true
            )
            ExpiryNotificationHelper.cancelProduct(context, p.product.id)
        }
    }

    /** Eliminar productos seleccionados */
    fun deleteProducts(products: List<ProductUiModel>) {
        viewModelScope.launch {
            products.forEach { p ->
                deleteProductUseCase(p.product.id)
                preferences.clearNotifState(p.product.id)
                ExpiryNotificationHelper.cancelProduct(context, p.product.id)
            }
            ExpiryNotificationHelper.cancelSummary(context)
        }
    }

    // ---- Auto-update ----

    fun checkForUpdate(userInitiated: Boolean = false) {
        _updateState.value = UpdateState.Checking
        viewModelScope.launch {
            try {
                val release = withContext(Dispatchers.IO) {
                    updateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
                }
                if (release != null) {
                    _updateState.value = UpdateState.Available(release)
                } else {
                    _updateState.value = UpdateState.UpToDate
                    if (userInitiated) {
                        _transferEvent.value = "Ya tienes la última versión (v${BuildConfig.VERSION_NAME})"
                    }
                }
            } catch (e: Exception) {
                _updateState.value = UpdateState.UpToDate
                if (userInitiated) {
                    _transferEvent.value = "No se pudo comprobar la actualización"
                }
            }
        }
    }

    fun startUpdate(release: com.mibotiquin.data.api.GitHubRelease) {
        _updateState.value = UpdateState.Preparing
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            try {
                val backupFolderUri = preferences.backupFolderUri
                if (backupFolderUri == null) {
                    _updateState.value = UpdateState.Error(
                        "Antes de actualizar se guarda una copia de tus datos. Elige en qué carpeta.",
                        needsFolder = true
                    )
                    return@launch
                }
                val fileName = "mibotiquin_backup_${BuildConfig.VERSION_NAME}_${System.currentTimeMillis()}.json"
                val backupOk = transferManager.exportAllToFolder(
                    Uri.parse(backupFolderUri), fileName
                )
                if (!backupOk) {
                    _updateState.value = UpdateState.Error(
                        "No se pudo guardar la copia de seguridad. Elige la carpeta otra vez.",
                        needsFolder = true
                    )
                    return@launch
                }

                // Sin assets = build de Actions aún en curso o fallido → error (no salida silenciosa)
                val apkUrl = release.assets.firstOrNull()?.browserDownloadUrl
                if (apkUrl == null) {
                    _updateState.value = UpdateState.Error(
                        "La actualización aún se está preparando. Inténtalo en unos minutos."
                    )
                    return@launch
                }
                val file = withContext(Dispatchers.IO) {
                    updateChecker.downloadApk(apkUrl) { progress ->
                        // Guard: al cancelar, no seguir actualizando el estado
                        if (updateJob?.isActive == true) {
                            _updateState.value = UpdateState.Downloading(progress)
                        }
                    }
                }
                if (updateJob?.isActive == true) {
                    _updateState.value = UpdateState.ReadyToInstall(file)
                }
            } catch (e: Exception) {
                _updateState.value = UpdateState.Error(e.message ?: "Error al descargar actualización")
            }
        }
    }

    /** Cancelar la actualización en curso (backup o descarga) */
    fun cancelUpdate() {
        updateJob?.cancel()
        updateJob = null
        _updateState.value = UpdateState.UpToDate
    }

    fun installApk(file: java.io.File) {
        // Sin cast a Activity: FLAG_ACTIVITY_NEW_TASK permite lanzar desde applicationContext
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        context.startActivity(intent)
    }

    fun dismissUpdateDialog() { _updateState.value = UpdateState.UpToDate }
    fun dismissUpdateError() { _updateState.value = UpdateState.UpToDate }
    fun needsInstallPermission(): Boolean = context.packageManager.canRequestPackageInstalls().not()
}

/** Filtro de la lista del Home (chips) */
enum class ProductFilter { ALL, UPCOMING, EXPIRED, EMPTY }

/** Lo que antes caduca, primero; después lo que no caduca y al final lo agotado */
val urgencyOrder: Comparator<ProductUiModel> = compareBy(
    { it.expiryStatus == ExpiryStatus.EMPTY },
    { it.product.isNonPerishable },
    { it.product.expiryDate },
    { it.product.name }
)

/** Normaliza para búsqueda: minúsculas y sin acentos ("Ácido" → "acido") */
private fun String.normalizeForSearch(): String =
    java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase()
