package com.mibotiquin.presentation.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.mibotiquin.data.scan.CnExtractor
import com.mibotiquin.domain.model.Category
import com.mibotiquin.domain.model.ProductUiModel
import java.time.YearMonth
import java.time.ZoneId

/**
 * Diálogo de añadir/editar producto (cuadrado, sin bordes redondeados).
 * - Nombre, categoría (chips con FlowRow), cantidad, caducidad MM/AAAA
 * - En edición: botón Eliminar con confirmación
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

    // Caducidad: mes/año. Prioridad: existente > DataMatrix > mismo mes del año siguiente
    val defaultExpiryMonth = remember(existing, prefillExpiryYearMonth) {
        existing?.product?.expiryMonth
            ?: prefillExpiryYearMonth?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
            ?: YearMonth.now(ZoneId.systemDefault()).plusYears(1)
    }
    var expiryMonth by rememberSaveable { mutableStateOf(defaultExpiryMonth.toString()) }
    var showMonthPicker by rememberSaveable { mutableStateOf(false) }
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

    val parsedExpiryMonth = expiryMonth.toYearMonthSafe(defaultExpiryMonth)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RectangleShape,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 16.dp)
        ) {
            // ---- Contenido (scrollable, a altura completa: no se ve la app detrás) ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header custom: título a la izquierda, icono eliminar a la derecha (solo edición)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existing != null) "Editar producto" else "Añadir producto",
                        style = MaterialTheme.typography.headlineSmall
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
                if (currentBarcode.isBlank()) {
                    Text(
                        text = "Sin código de barras",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Código: $currentBarcode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // Chip "Prospecto" si tenemos la URL exacta de CIMA (docs tipo 2)
                if (prefillProspectoUrl != null && currentBarcode.isNotBlank()) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            openProspectoLauncher.launch(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(prefillProspectoUrl)
                                )
                            )
                        },
                        label = { Text("Prospecto") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del producto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Categorías: FlowRow (los chips se envuelven, no se amontonan) + atajo crear familia
                Text("Categoría", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { categoryDisplayName = cat.displayName },
                            label = { Text(cat.displayName) }
                        )
                    }
                    // Atajo: crear familia sin salir del sheet
                    FilterChip(
                        selected = false,
                        onClick = {
                            quickFamilyName = ""
                            showQuickFamilyDialog = true
                        },
                        label = { Text("Nueva") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Crear familia rápida",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                }

                // Cantidad
                Text("Cantidad", style = MaterialTheme.typography.titleSmall)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (quantity > 0) quantity-- },
                        enabled = quantity > 0
                    ) { Text("−") }
                    Text(
                        text = quantity.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    OutlinedButton(onClick = { quantity++ }) { Text("+") }
                }
                // Marcar como agotado de golpe (vaciar)
                if (quantity > 0) {
                    TextButton(onClick = { quantity = 0 }) {
                        Text(
                            "Marcar como agotado",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // No perecedero: sin caducidad (vendas, cinta, etc.)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("No perecedero", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = isNonPerishable,
                        onCheckedChange = { isNonPerishable = it }
                    )
                }

                // Caducidad MM/AAAA (oculta si no perecedero)
                if (!isNonPerishable) {
                    OutlinedButton(
                        onClick = { showMonthPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Caducidad: ${parsedExpiryMonth.monthValue.toString().padStart(2, '0')}/${parsedExpiryMonth.year}")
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
                // Acción principal de la pantalla → relleno
                Button(
                    onClick = {
                        onSave(
                            currentBarcode,
                            name.trim(),
                            category,
                            quantity,
                            // No perecedero: expiryDate 0 (sin significado; display por isNonPerishable)
                            if (isNonPerishable) 0L
                            else parsedExpiryMonth.atDay(1)
                                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                            isNonPerishable
                        )
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (existing != null) "Guardar cambios" else "Guardar")
                }
                // Solo en modo nuevo: guardar y dejar el formulario listo para el siguiente
                if (existing == null && onSaveAndContinue != null) {
                    OutlinedButton(
                        onClick = {
                            onSaveAndContinue(
                                currentBarcode,
                                name.trim(),
                                category,
                                quantity,
                                if (isNonPerishable) 0L
                                else parsedExpiryMonth.atDay(1)
                                    .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                                isNonPerishable
                            )
                            // Limpiar el formulario (se conserva la familia elegida).
                            // Código y caducidad leídos eran del producto ya guardado
                            currentBarcode = ""
                            name = ""
                            quantity = 1
                            isNonPerishable = false
                            expiryMonth = YearMonth.now(ZoneId.systemDefault()).plusYears(1).toString()
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Guardar y añadir otro")
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancelar")
                }
            }
        }
    }

    // Picker mes/año
    if (showMonthPicker) {
        MonthYearPickerDialog(
            initial = parsedExpiryMonth,
            onConfirm = {
                expiryMonth = it.toString()
                showMonthPicker = false
            },
            onDismiss = { showMonthPicker = false }
        )
    }

    // Confirmación de borrado
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RectangleShape,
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
            shape = RectangleShape,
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

private val MONTH_SHORT_NAMES =
    listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")

/**
 * Picker de mes/año tipo calendario: rejilla de meses + selector de año ◀ ▶.
 * Los medicamentos caducan por MES, así que no se elige día.
 */
@Composable
fun MonthYearPickerDialog(
    initial: YearMonth,
    onConfirm: (YearMonth) -> Unit,
    onDismiss: () -> Unit
) {
    var year by remember { mutableStateOf(initial.year) }
    var month by remember { mutableStateOf(initial.monthValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RectangleShape,
        title = { Text("Fecha de caducidad") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Selector de año
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedButton(onClick = { year-- }) { Text("◀") }
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    OutlinedButton(onClick = { year++ }) { Text("▶") }
                }

                // Rejilla de meses (3 filas × 4)
                MONTH_SHORT_NAMES.chunked(4).forEachIndexed { rowIndex, rowMonths ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowMonths.forEachIndexed { colIndex, name ->
                            val monthNumber = rowIndex * 4 + colIndex + 1
                            FilterChip(
                                selected = month == monthNumber,
                                onClick = { month = monthNumber },
                                label = { Text(name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(YearMonth.of(year, month)) }) { Text("Aceptar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

private fun String.toYearMonthSafe(fallback: YearMonth): YearMonth {
    return try {
        YearMonth.parse(this)
    } catch (_: Exception) {
        fallback
    }
}
