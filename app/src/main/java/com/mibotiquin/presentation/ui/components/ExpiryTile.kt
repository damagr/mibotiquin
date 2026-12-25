package com.mibotiquin.presentation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mibotiquin.domain.model.ExpiryStatus
import com.mibotiquin.domain.model.ProductUiModel
import com.mibotiquin.presentation.ui.theme.ExpiryColors

val MONTH_SHORT_NAMES =
    listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")

/** Recuadro con el mes y el año de caducidad, como la fecha impresa en la caja; el color es el estado. */
@Composable
fun ExpiryTile(product: ProductUiModel, modifier: Modifier = Modifier) {
    val colors = ExpiryColors(product.expiryStatus)
    val (top, bottom) = when {
        product.expiryStatus == ExpiryStatus.EMPTY -> "–" to "agotado"
        product.product.isNonPerishable -> "Sin" to "fecha"
        else -> product.product.expiryMonth.let { MONTH_SHORT_NAMES[it.monthValue - 1] to it.year.toString() }
    }
    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 52.dp)
            .background(colors.container, RoundedCornerShape(12.dp))
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = top,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.onContainer
        )
        Text(text = bottom, style = MaterialTheme.typography.labelMedium, color = colors.onContainer)
    }
}

/** Estado en palabras, para no depender solo del color */
fun expiryText(product: ProductUiModel): String = when {
    product.expiryStatus == ExpiryStatus.EMPTY -> "No queda ninguno"
    product.product.isNonPerishable -> "No caduca"
    product.expiryStatus == ExpiryStatus.EXPIRED -> "Caducado"
    product.expiryStatus == ExpiryStatus.OK -> "En fecha"
    else -> "Caduca ${product.formattedMonthsUntilExpiry}"
}
