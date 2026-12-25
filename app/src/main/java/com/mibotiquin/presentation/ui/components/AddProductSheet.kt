package com.mibotiquin.presentation.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mibotiquin.domain.model.Category
import com.mibotiquin.domain.model.ProductUiModel
import java.time.YearMonth
import java.time.ZoneId

/**
 * Formulario de añadir/editar producto, a pantalla completa.
 * - Nombre, caducidad (obligatoria salvo "No caduca"), cantidad y familia
 * - En edición: compartir y eliminar (con confirmación) en la cabecera
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddProductSheet(
    barcode: String,
    existing: ProductUiModel? = null,
    prefillName: String? = null,            // nombre consultado de CIMA
    prefillExpiryYearMonth: String? = null, // "yyyy-MM" del parser GS1 (DataMatrix)
    prefillCn: String? = null,              // CN 6 dígitos para link prospecto CIMA
    prefillCimaName: String? = null,        // nombre CIMA confirmado (solo si existe en CIMA)
    prefillProspectoUrl: String? = null,    // URL exacta del prospecto (CIMA docs tipo 2)
    categories: List<Category>,             // lista de categorías disponibles (Medicamentos + custom)
    onSave: (barcode: String, name: String, category: Category, quantity: Int, expiryDate: Long, isNonPerishable: Boolean) -> Unit,
    onAddFamily: (String) -> Unit = {},     // crear familia rápida sin salir del sheet
    onSaveAndContinue: ((barcode: String, name: String, category: Category, quantity: Int, expiryDate: Long, isNonPerishable: Boolean) -> Unit)? = null,
    onShareProduct: (() -> Unit)? = null,   // compartir este producto (solo en edición)
    onDelete: (() -> Unit)? = null,   // solo en edición
    onDismiss: () -> Unit
) {
    // rememberSaveable: sobrevive rotación y cierre inesperado
    // Prioridad: producto existente (edición) > prefills (CIMA/DataMatrix) > defaults
    var name by rememberSaveable {
        mutableStateOf(existing?.product?.name ?: prefillName ?: "")
    }
    // Código del producto en curso: se vacía tras "Guardar y añadir otro" para que el siguiente
    // no herede el código del anterior (se fusionaría con él al guardar)
    var currentBarcode by rememberSaveable { mutableStateOf(barcode) }
    // Categoría como String (serializable): CustomCategory es data class no-Serializable,
    // guardar el objeto en rememberSaveable crashearía al serializar el estado
    var categoryDisplayName by rememberSaveable {
        mutableStateOf(existing?.product?.category?.displayName ?: Category.Medicamentos.displayName)
    }
    val category = categories.firstOrNull { it.displayName == categoryDisplayName }
        ?: Category.Medicamentos
    var quantity by rememberSaveable { mutableIntStateOf(existing?.product?.quantity ?: 1) }

    // Caducidad: existente > DataMatrix > sin elegir ("" = falta; nunca se inventa una fecha)
    var expiryMonth by rememberSaveable {
        mutableStateOf(
            (existing?.product?.takeIf { !it.isNonPerishable }?.expiryMonth
                ?: prefillExpiryYearMonth?.toYearMonthOrNull())?.toString() ?: ""
        )
    }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    // No perecedero: sin caducidad (vendas, cinta, etc.). Prioridad: existente > false
    var isNonPerishable by rememberSaveable {
        mutableStateOf(existing?.product?.isNonPerishable ?: false)
    }
    // Familia rápida: diálogo para crear sin salir del sheet
    var showQuickFamilyDialog by rememberSaveable { mutableStateOf(false) }
    var quickFamilyName by rememberSaveable { mutableStateOf("") }

    // Launcher para abrir prospecto CIMA en navegador
    val openProspectoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { }

    val parsedExpiryMonth = expiryMonth.toYearMonthOrNull()
    var expiryYear by rememberSaveable {
        mutableIntStateOf(parsedExpiryMonth?.year ?: YearMonth.now(ZoneId.systemDefault()).year)
    }
    // No perecedero: expiryDate 0 (sin significado; display por isNonPerishable)
    val expiryMillis = if (isNonPerishable) 0L else parsedExpiryMonth?.atDay(1)
        ?.atStartOfDay(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
    val canSave = name.isNotBlank() && expiryMillis != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RectangleShape,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
        // A pantalla completa: la cabecera debe quedar por debajo de la barra de estado
        contentWindowInsets = { WindowInsets.systemBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 16.dp)
        ) {
            // ---- Contenido (scrollable, a altura completa: no se ve la app detrás) ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Header custom: título a la izquierda, icono eliminar a la derecha (solo edición)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.offset(x = (-12).dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Cerrar sin guardar")
                    }
                    Text(
                        text = if (existing != null) "Editar producto" else "Añadir producto",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    if (existing != null) {
                        Row {
                            if (onShareProduct != null) {
                                IconButton(onClick = onShareProduct) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = "Compartir producto",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (onDelete != null) {
                                IconButton(
                                    onClick = { showDeleteConfirm = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Eliminar producto",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.replace("\n", " ") },
                        label = { Text("Nombre del producto") },
                        textStyle = MaterialTheme.typography.titleLarge,
                        maxLines = 3,
                        supportingText = {
                            Text(if (currentBarcode.isBlank()) "Sin código de barras" else "Código $currentBarcode")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Prospecto: solo si tenemos la URL exacta de CIMA (docs tipo 2)
                    if (prefillProspectoUrl != null && currentBarcode.isNotBlank()) {
                        TextButton(
                            onClick = {
                                openProspectoLauncher.launch(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(prefillProspectoUrl)
                                    )
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 8.dp).size(20.dp)
                            )
                            Text("Ver prospecto")
                        }
                    }
                }

                // Caducidad en la propia pantalla: año + rejilla de meses
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isNonPerishable) {
                        Text("¿Cuándo caduca?", style = MaterialTheme.typography.titleMedium)
                    } else {
                        YearRow(
                            title = "¿Cuándo caduca?",
                            subtitle = parsedExpiryMonth?.let {
                                "${MONTH_SHORT_NAMES[it.monthValue - 1]} ${it.year}"
                            } ?: "Mira la fecha en la caja",
                            year = expiryYear,
                            onYearChange = { expiryYear = it }
                        )
                        MonthGrid(
                            selected = parsedExpiryMonth?.takeIf { it.year == expiryYear }?.monthValue,
                            onSelect = { expiryMonth = YearMonth.of(expiryYear, it).toString() }
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = isNonPerishable,
                                role = Role.Switch,
                                onValueChange = { isNonPerishable = it }
                            )
                            .defaultMinSize(minHeight = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "No caduca (vendas, tijeras…)",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        )
                        Switch(checked = isNonPerishable, onCheckedChange = null)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Cantidad",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { quantity-- }, enabled = quantity > 0) {
                            Icon(Icons.Filled.Remove, contentDescription = "Quitar uno")
                        }
                        Text(
                            text = quantity.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(min = 28.dp)
                        )
                        IconButton(onClick = { quantity++ }) {
                            Icon(Icons.Filled.Add, contentDescription = "Añadir uno")
                        }
                    }
                }
                // Marcar como agotado de golpe (solo tiene sentido con un producto ya guardado)
                if (existing != null && quantity > 1) {
                    TextButton(onClick = { quantity = 0 }, modifier = Modifier.align(Alignment.End)) {
                        Text("Marcar como agotado")
                    }
                }

                // Familias: los chips se envuelven + atajo para crear una
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Familia", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.forEach { cat ->
                            PillChip(
                                label = cat.displayName,
                                selected = category == cat,
                                onClick = { categoryDisplayName = cat.displayName }
                            )
                        }
                        TextButton(
                            onClick = {
                                quickFamilyName = ""
                                showQuickFamilyDialog = true
                            },
                            modifier = Modifier.height(40.dp)
                        ) { Text("Nueva") }
                    }
                }
            }

            // ---- Acciones (fijas, ancho completo: nunca se solapan) ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Acción principal: si falta algo, el propio botón dice qué
                Button(
                    onClick = {
                        expiryMillis?.let {
                            onSave(currentBarcode, name.trim(), category, quantity, it, isNonPerishable)
                        }
                    },
                    enabled = canSave,
                    shape = RoundedCornerShape(18.dp),
                    // Desactivado, el texto es una instrucción: tiene que leerse bien
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(
                        text = when {
                            name.isBlank() -> "Escribe el nombre para guardar"
                            expiryMillis == null -> "Elige el mes para guardar"
                            existing != null -> "Guardar cambios"
                            else -> "Guardar"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                // Solo en modo nuevo: guardar y dejar el formulario listo para el siguiente
                if (existing == null && onSaveAndContinue != null && canSave) {
                    TextButton(
                        onClick = {
                            expiryMillis?.let {
                                onSaveAndContinue(
                                    currentBarcode, name.trim(), category, quantity, it, isNonPerishable
                                )
                            }
                            // Limpiar el formulario (se conserva la familia elegida).
                            // Código y caducidad leídos eran del producto ya guardado
                            currentBarcode = ""
                            name = ""
                            quantity = 1
                            isNonPerishable = false
                            expiryMonth = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Guardar y añadir otro")
                    }
                }
            }
        }
    }

    // Confirmación de borrado
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar producto") },
            text = { Text("¿Eliminar \"${existing?.product?.name}\" de tu botiquín? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete?.invoke()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            }
        )
    }

    // Diálogo familia rápida (crear sin salir del sheet)
    if (showQuickFamilyDialog) {
        AlertDialog(
            onDismissRequest = { showQuickFamilyDialog = false },
            title = { Text("Nueva familia") },
            text = {
                OutlinedTextField(
                    value = quickFamilyName,
                    onValueChange = { quickFamilyName = it },
                    label = { Text("Nombre de la familia") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = quickFamilyName.trim()
                        if (name.isNotBlank()) {
                            // Crear + auto-seleccionar (el chip aparece al actualizarse la lista)
                            onAddFamily(name)
                            categoryDisplayName = name
                            showQuickFamilyDialog = false
                        }
                    }
                ) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickFamilyDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

/** Título a la izquierda y selector de año ◀ ▶ a la derecha */
@Composable
private fun YearRow(title: String, subtitle: String?, year: Int, onYearChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = { onYearChange(year - 1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Año anterior")
        }
        Text(year.toString(), style = MaterialTheme.typography.titleLarge)
        IconButton(onClick = { onYearChange(year + 1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Año siguiente")
        }
    }
}

/** Rejilla de meses (3 filas × 4). Los medicamentos caducan por MES, así que no se elige día. */
@Composable
private fun MonthGrid(selected: Int?, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MONTH_SHORT_NAMES.chunked(4).forEachIndexed { rowIndex, rowMonths ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowMonths.forEachIndexed { colIndex, label ->
                    val month = rowIndex * 4 + colIndex + 1
                    val isSelected = selected == month
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) colors.primary else colors.surfaceVariant)
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onSelect(month) }
                            )
                            .defaultMinSize(minHeight = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) colors.onPrimary else colors.onSurface
                        )
                    }
                }
            }
        }
    }
}

/** Diálogo de mes/año. Sin mes preseleccionado: hay que elegirlo mirando la caja. */
@Composable
fun MonthYearPickerDialog(
    title: String = "¿Cuándo caduca?",
    onConfirm: (YearMonth) -> Unit,
    onDismiss: () -> Unit
) {
    var year by rememberSaveable { mutableIntStateOf(YearMonth.now(ZoneId.systemDefault()).year) }
    var month by rememberSaveable { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                YearRow(title = "Año", subtitle = null, year = year, onYearChange = { year = it })
                MonthGrid(selected = month, onSelect = { month = it })
            }
        },
        confirmButton = {
            Button(
                onClick = { month?.let { onConfirm(YearMonth.of(year, it)) } },
                enabled = month != null
            ) { Text("Aceptar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

private fun String.toYearMonthOrNull(): YearMonth? = runCatching { YearMonth.parse(this) }.getOrNull()
