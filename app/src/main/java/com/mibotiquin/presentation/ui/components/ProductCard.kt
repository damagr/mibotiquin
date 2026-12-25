package com.mibotiquin.presentation.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mibotiquin.domain.model.ProductUiModel
import com.mibotiquin.presentation.ui.theme.ExpiryColors

/**
 * Fila de producto: recuadro de caducidad + nombre y estado + cantidad.
 * Tocar la fila abre la ficha; − / + cambian la cantidad; agotado ofrece "Reponer".
 */
@Composable
fun ProductCard(
    product: ProductUiModel,
    onClick: () -> Unit,
    onSetQuantity: (Int) -> Unit,
    onRestock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val name = product.product.name
    val quantity = product.product.quantity

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Editar", onClick = onClick)
            .defaultMinSize(minHeight = 72.dp)
            .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExpiryTile(product)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = expiryText(product),
                style = MaterialTheme.typography.bodyMedium,
                color = ExpiryColors(product.expiryStatus).text
            )
        }
        if (quantity > 0) {
            IconButton(onClick = { onSetQuantity(quantity - 1) }) {
                Icon(Icons.Filled.Remove, contentDescription = "Quitar uno de $name", tint = colors.primary)
            }
            Text(
                text = quantity.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 16.dp)
            )
            IconButton(onClick = { onSetQuantity(quantity + 1) }) {
                Icon(Icons.Filled.Add, contentDescription = "Añadir uno de $name", tint = colors.primary)
            }
        } else {
            FilledTonalButton(onClick = onRestock, modifier = Modifier.padding(end = 12.dp)) {
                Text("Reponer")
            }
        }
    }
}
