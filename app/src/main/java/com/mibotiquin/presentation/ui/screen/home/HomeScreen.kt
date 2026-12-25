package com.mibotiquin.presentation.ui.screen.home

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mibotiquin.domain.model.Cabinet
import com.mibotiquin.domain.model.Category
import com.mibotiquin.domain.model.ExpiryStatus
import com.mibotiquin.domain.model.ProductUiModel
import com.mibotiquin.presentation.ui.components.AddProductSheet
import com.mibotiquin.presentation.ui.components.BodyText
import com.mibotiquin.presentation.ui.components.Group
import com.mibotiquin.presentation.ui.components.GroupRow
import com.mibotiquin.presentation.ui.components.IconTile
import com.mibotiquin.presentation.ui.components.MonthYearPickerDialog
import com.mibotiquin.presentation.ui.components.PillChip
import com.mibotiquin.presentation.ui.components.PrimaryButton
import com.mibotiquin.presentation.ui.components.ProductCard
import com.mibotiquin.presentation.ui.components.SearchBar
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onOpenScanner: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExpiring: () -> Unit = {},
    onManageCabinets: () -> Unit = {},
    scannedCn: String? = null,
    scannedName: String? = null,
    scannedExpiry: String? = null,
    scannedProspectoUrl: String? = null,
    onScanConsumed: () -> Unit = {},
    viewModel: HomeViewModel = viewModel()
) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val cabinets by viewModel.cabinets.collectAsStateWithLifecycle()
    val activeCabinet by viewModel.activeCabinet.collectAsStateWithLifecycle()
    val showProductSheet by viewModel.showProductSheet.collectAsStateWithLifecycle()
    val editingProduct by viewModel.editingProduct.collectAsStateWithLifecycle()

    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current

    // Permiso de notificaciones (API 33+) — launcher FUERA de corrutinas
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        // Sin autofoco: el teclado no se abre solo al entrar
    }

    // Diálogos globales (crear/eliminar botiquín + toast de transferencias + actualización)
    // viven en AppNavHost, compartidos con Ajustes. Aquí solo: sheet de producto.

    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val families by viewModel.families.collectAsStateWithLifecycle()
    val familyFilter by viewModel.familyFilter.collectAsStateWithLifecycle()
    val expiring by viewModel.expiringProducts.collectAsStateWithLifecycle()
    val silencedIds by viewModel.silencedIds.collectAsStateWithLifecycle()

    // Búsqueda plegada en el icono; al cerrarla se limpia
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val closeSearch = {
        searchOpen = false
        viewModel.onSearchQueryChange("")
    }
    BackHandler(enabled = searchOpen, onBack = closeSearch)

    // Botiquín vacío: ni filtros ni botón flotante, la propia pantalla invita a añadir
    val firstUse = products.isEmpty() && query.isBlank() && filter == ProductFilter.ALL

    var restocking by remember { mutableStateOf<ProductUiModel?>(null) }

    Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CabinetHeader(
                    cabinets = cabinets,
                    activeCabinet = activeCabinet,
                    onSelect = viewModel::selectCabinet,
                    onCreate = { viewModel.onShowCreateCabinet(true) },
                    onManage = onManageCabinets,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { if (searchOpen) closeSearch() else searchOpen = true }) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = if (searchOpen) "Cerrar búsqueda" else "Buscar"
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = "Ajustes")
                }
            }

            if (searchOpen) {
                SearchBar(
                    query = query,
                    onQueryChange = viewModel::onSearchQueryChange,
                    focusRequester = focusRequester,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
            } else if (expiring.isNotEmpty()) {
                ReviewBanner(
                    pending = expiring.filter { it.product.id !in silencedIds },
                    silencedCount = silencedIds.size,
                    activeCabinetId = activeCabinet?.id,
                    onClick = onOpenExpiring
                )
            }

            // Filtros por estado y por familia — combinables con la búsqueda
            if (!firstUse) Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    ProductFilter.ALL to "Todo",
                    ProductFilter.UPCOMING to "Por caducar",
                    ProductFilter.EXPIRED to "Caducados",
                    ProductFilter.EMPTY to "Agotados"
                ).forEach { (value, label) ->
                    PillChip(
                        label = label,
                        selected = filter == value && familyFilter == null,
                        onClick = { viewModel.setFilter(value) }
                    )
                }
                if (families.size > 1) families.forEach { family ->
                    PillChip(
                        label = family.displayName,
                        selected = familyFilter == family.displayName,
                        onClick = { viewModel.setFamilyFilter(family.displayName) }
                    )
                }
            }

            ProductList(
                products = products,
                query = query,
                filter = filter,
                onAddProduct = onOpenScanner,
                onProductClick = viewModel::openEditProduct,
                onSetQuantity = viewModel::onQuantityChange,
                onRestock = { product ->
                    // Lo que no caduca se repone directamente; el resto pide la fecha de la caja nueva
                    if (product.product.isNonPerishable) viewModel.restock(product, null)
                    else restocking = product
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!firstUse) ExtendedFloatingActionButton(
            onClick = onOpenScanner,
            // Material oculta el texto a los lectores de pantalla: el nombre va en el icono
            icon = { Icon(Icons.Filled.Add, contentDescription = "Añadir producto") },
            text = { Text("Añadir", style = MaterialTheme.typography.titleMedium) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(20.dp)
        )
    }

    restocking?.let { product ->
        MonthYearPickerDialog(
            title = "¿Cuándo caduca la caja nueva?",
            onConfirm = {
                viewModel.restock(product, it)
                restocking = null
            },
            onDismiss = { restocking = null }
        )
    }

    // CN escaneado → siempre sheet en modo NUEVO con prefills:
    // la deduplicación al guardar decide (suma si misma caja física, nueva entrada si distinta fecha/familia)
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    scannedCn?.let { barcode ->
        LaunchedEffect(barcode) {
            viewModel.lookupBarcode(barcode)
        }

        if (showProductSheet && editingProduct == null) {
            AddProductSheet(
                barcode = barcode,
                existing = null,
                prefillName = scannedName,
                prefillExpiryYearMonth = scannedExpiry,
                prefillCn = barcode,
                prefillCimaName = scannedName,
                prefillProspectoUrl = scannedProspectoUrl,
                categories = allCategories,
                onSave = { code, name, category, quantity, expiry, isNonPerishable ->
                    viewModel.addProduct(code, name, category, quantity, expiry, isNonPerishable)
                    onScanConsumed()
                },
                onSaveAndContinue = { code, name, category, quantity, expiry, isNonPerishable ->
                    // Guarda y deja el formulario abierto para el siguiente (vuelta de la farmacia)
                    viewModel.addProduct(
                        code, name, category, quantity, expiry, isNonPerishable, keepOpen = true
                    )
                },
                onAddFamily = viewModel::addCustomCategoryQuick,
                onDelete = null,
                onDismiss = {
                    viewModel.closeProductSheet()
                    onScanConsumed()
                }
            )
        }
    }

    // Editar producto desde la tarjeta de la lista (sin escaneo previo)
    val editProspectoUrl by viewModel.editProspectoUrl.collectAsStateWithLifecycle()
    editingProduct?.let { product ->
        if (showProductSheet) {
            AddProductSheet(
                barcode = product.product.barcode,
                existing = product,
                prefillName = null,
                prefillExpiryYearMonth = null,
                prefillCn = null,
                prefillCimaName = null,
                prefillProspectoUrl = editProspectoUrl,
                categories = allCategories,
                onSave = { code, name, category, quantity, expiry, isNonPerishable ->
                    viewModel.addProduct(code, name, category, quantity, expiry, isNonPerishable)
                },
                onAddFamily = viewModel::addCustomCategoryQuick,
                onShareProduct = { viewModel.shareProductDirect(product) },
                onDelete = {
                    viewModel.onDeleteProduct(product)
                    viewModel.closeProductSheet()
                },
                onDismiss = {
                    viewModel.closeProductSheet()
                }
            )
        }
    }

}

// ---- Componentes internos ----

@Composable
private fun CabinetHeader(
    cabinets: List<Cabinet>,
    activeCabinet: Cabinet?,
    onSelect: (String) -> Unit,
    onCreate: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clickable(onClickLabel = "Cambiar de botiquín") { expanded = true }
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activeCabinet?.name ?: "Botiquín",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .semantics { heading() }
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
    }

    if (expanded) {
        CabinetSheet(
            cabinets = cabinets,
            activeCabinet = activeCabinet,
            onSelect = onSelect,
            onCreate = onCreate,
            onManage = onManage,
            onDismiss = { expanded = false }
        )
    }
}

/** Panel para cambiar de botiquín, crear otro o ir a gestionarlos */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CabinetSheet(
    cabinets: List<Cabinet>,
    activeCabinet: Cabinet?,
    onSelect: (String) -> Unit,
    onCreate: () -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Se cierra con su animación y después actúa
    val closeAnd: (() -> Unit) -> Unit = { action ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Tus botiquines",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Group {
                cabinets.forEach { cabinet ->
                    val active = cabinet.id == activeCabinet?.id
                    GroupRow(
                        title = cabinet.name,
                        subtitle = if (active) "En uso" else null,
                        rowModifier = Modifier.selectable(
                            selected = active,
                            role = Role.RadioButton,
                            onClick = { closeAnd { onSelect(cabinet.id) } }
                        ),
                        leading = { RadioButton(selected = active, onClick = null) }
                    )
                }
            }
            Group {
                GroupRow(
                    title = "Nuevo botiquín",
                    icon = Icons.Filled.Add,
                    onClick = { closeAnd(onCreate) },
                    trailing = {}
                )
                GroupRow(
                    title = "Gestionar botiquines",
                    icon = Icons.Filled.Settings,
                    onClick = { closeAnd(onManage) }
                )
            }
        }
    }
}

/** Aviso de lo que hay que revisar en todos los botiquines; discreto si ya está todo silenciado */
@Composable
private fun ReviewBanner(
    pending: List<ProductUiModel>,
    silencedCount: Int,
    activeCabinetId: String?,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val urgent = pending.isNotEmpty()
    val expired = pending.count { it.expiryStatus == ExpiryStatus.EXPIRED }
    val soon = pending.size - expired
    val title = when (pending.size) {
        0 -> "Todo revisado"
        1 -> "1 producto por revisar"
        else -> "${pending.size} productos por revisar"
    }
    val detail = if (!urgent) {
        if (silencedCount == 1) "1 aviso silenciado" else "$silencedCount avisos silenciados"
    } else {
        listOfNotNull(
            if (expired > 0) "$expired ${if (expired == 1) "caducado" else "caducados"}" else null,
            if (soon > 0) "$soon a punto de caducar" else null
        ).joinToString(" y ") +
            if (pending.any { it.product.cabinetId != activeCabinetId }) ", en todos tus botiquines" else ""
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (urgent) colors.tertiaryContainer else colors.surfaceVariant,
        contentColor = if (urgent) colors.onTertiaryContainer else colors.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(detail, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
private fun ProductList(
    products: List<ProductUiModel>,
    query: String,
    filter: ProductFilter,
    onAddProduct: () -> Unit,
    onProductClick: (ProductUiModel) -> Unit,
    onSetQuantity: (ProductUiModel, Int) -> Unit,
    onRestock: (ProductUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    if (products.isEmpty()) {
        EmptyState(query = query, filter = filter, onAddProduct = onAddProduct)
        return
    }

    // Por caducidad los estados de fecha van en lista plana; el resto, agrupado por familia
    val flat = filter == ProductFilter.UPCOMING || filter == ProductFilter.EXPIRED
    val groups: List<Pair<Category?, List<ProductUiModel>>> =
        if (flat) listOf(null to products)
        else products.groupBy { it.product.category }.toList().sortedBy { it.first.order }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier,
        // Hueco final para que el botón flotante no tape la última fila
        contentPadding = PaddingValues(bottom = bottomInset + 104.dp)
    ) {
        // Ancla fija: al cambiar filtro o búsqueda estando arriba, la lista sigue arriba
        item(key = "top") { Spacer(Modifier.height(1.dp)) }
        groups.forEach { (category, items) ->
            if (category != null) item(key = "family_${category.displayName}") {
                Text(
                    text = category.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)
                        .semantics { heading() }
                )
            }
            items(items, key = { it.product.id }) { product ->
                ProductCard(
                    product = product,
                    onClick = { onProductClick(product) },
                    onSetQuantity = { onSetQuantity(product, it) },
                    onRestock = { onRestock(product) }
                )
            }
        }
    }
}

@Composable
private fun EmptyState(
    query: String,
    filter: ProductFilter,
    onAddProduct: () -> Unit
) {
    // Solo un botiquín vacío de verdad invita a añadir; un filtro sin resultados, no
    val firstUse = query.isBlank() && filter == ProductFilter.ALL
    val (title, text) = when {
        query.isNotBlank() -> "Sin resultados" to "No hay nada que se llame «$query» en este botiquín."
        filter == ProductFilter.UPCOMING -> "Nada por caducar" to "Ningún producto caduca en los próximos tres meses."
        filter == ProductFilter.EXPIRED -> "Nada caducado" to "Todo lo de este botiquín está en fecha."
        filter == ProductFilter.EMPTY -> "Nada agotado" to "Aquí verás lo que tengas que volver a comprar."
        else -> "Este botiquín está vacío" to "Añade lo primero que tengas a mano: la app busca el nombre por el código de la caja."
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 32.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconTile(if (query.isNotBlank()) Icons.Filled.SearchOff else Icons.Filled.Medication)
        Text(title, style = MaterialTheme.typography.headlineSmall)
        BodyText(text)
        if (firstUse) {
            PrimaryButton(
                "Añadir el primer producto",
                onClick = onAddProduct,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }
    }
}
