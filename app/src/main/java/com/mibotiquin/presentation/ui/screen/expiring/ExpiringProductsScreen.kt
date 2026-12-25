package com.mibotiquin.presentation.ui.screen.expiring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mibotiquin.domain.model.ExpiryStatus
import com.mibotiquin.domain.model.ProductUiModel
import com.mibotiquin.presentation.ui.components.ExpiryTile
import com.mibotiquin.presentation.ui.screen.home.HomeViewModel

/**
 * Productos caducados o a punto de caducar de TODOS los botiquines: primero los caducados.
 * Selección múltiple + acciones en lote (Silenciar aviso · Eliminar).
 * Se abre desde el aviso de Inicio y al tocar la notificación de caducidad.
 */
@Composable
fun ExpiringProductsScreen(
    onBack: () -> Unit,
    viewModel: HomeViewModel
) {
    val products by viewModel.expiringProducts.collectAsStateWithLifecycle()
    val silencedIds by viewModel.silencedIds.collectAsStateWithLifecycle()
    val cabinets by viewModel.cabinets.collectAsStateWithLifecycle()
    // Selección persistente (sobrevive rotación): Set<Long> serializable
    var selectedIds by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    // Limpiar selección de productos que ya no están en la lista
    LaunchedEffect(products) {
        val ids = products.map { it.product.id }
        selectedIds = selectedIds.filter { it in ids }.toSet()
    }

    val cabinetNames = cabinets.associate { it.id to it.name }
    val (expired, soon) = products.sortedBy { it.product.expiryDate }
        .partition { it.expiryStatus == ExpiryStatus.EXPIRED }
    val selected = products.filter { it.product.id in selectedIds }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 8.dp, top = 8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
        }
        Text(
            text = "Por revisar",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .semantics { heading() }
        )

        if (products.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Todo en fecha", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "No hay productos caducados ni a punto de caducar.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            return@Column
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            listOf("Caducados" to expired, "A punto de caducar" to soon).forEach { (title, group) ->
                if (group.isEmpty()) return@forEach
                item(key = title) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp)
                            .semantics { heading() }
                    )
                }
                items(group, key = { it.product.id }) { product ->
                    val id = product.product.id
                    ReviewRow(
                        product = product,
                        cabinetName = cabinetNames[product.product.cabinetId] ?: "Sin botiquín",
                        silenced = id in silencedIds,
                        checked = id in selectedIds,
                        onToggle = { selectedIds = if (it) selectedIds + id else selectedIds - id }
                    )
                }
            }
            if (expired.isNotEmpty()) item(key = "sigre") {
                Text(
                    text = "Lleva los caducados al punto SIGRE de tu farmacia.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                )
            }
        }

        HorizontalDivider()
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = when (selected.size) {
                    0 -> "Toca los productos que quieras gestionar"
                    1 -> "1 seleccionado"
                    else -> "${selected.size} seleccionados"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = {
                        viewModel.silenceProducts(selected)
                        selectedIds = emptySet()
                    },
                    enabled = selected.isNotEmpty(),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp)
                ) { Text("Silenciar aviso") }
                Button(
                    onClick = { showDeleteConfirm = true },
                    enabled = selected.isNotEmpty(),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp)
                ) { Text("Eliminar") }
            }
        }
    }

    // Confirmación del borrado en lote (mismo patrón que el borrado individual)
    if (showDeleteConfirm && selected.isNotEmpty()) {
        val what = selected.singleOrNull()?.let { "\"${it.product.name}\"" } ?: "${selected.size} productos"
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar productos") },
            text = { Text("¿Eliminar $what? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteProducts(selected)
                        selectedIds = emptySet()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun ReviewRow(
    product: ProductUiModel,
    cabinetName: String,
    silenced: Boolean,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val quantity = product.product.quantity
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ExpiryTile(product)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = product.product.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$cabinetName, ${if (quantity == 1) "queda 1" else "quedan $quantity"}" +
                    if (silenced) ". Aviso silenciado" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Checkbox(checked = checked, onCheckedChange = null)
    }
}
