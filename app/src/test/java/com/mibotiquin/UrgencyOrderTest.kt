package com.mibotiquin

import com.mibotiquin.domain.model.Category
import com.mibotiquin.domain.model.Product
import com.mibotiquin.domain.model.ProductUiModel
import com.mibotiquin.presentation.ui.screen.home.urgencyOrder
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth
import java.time.ZoneId

class UrgencyOrderTest {

    private fun product(name: String, months: Long, quantity: Int = 1, nonPerishable: Boolean = false) =
        ProductUiModel(
            Product(
                id = 0, barcode = "", name = name, category = Category.Medicamentos, quantity = quantity,
                expiryDate = if (nonPerishable) 0 else YearMonth.now().plusMonths(months).atDay(1)
                    .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                cabinetId = "c", createdAt = 0, updatedAt = 0, isNonPerishable = nonPerishable
            )
        )

    @Test
    fun `caducado primero, luego por fecha, no perecedero y agotado al final`() {
        val sorted = listOf(
            product("agotado", months = -5, quantity = 0),
            product("vendas", months = 0, nonPerishable = true),
            product("lejano", months = 20),
            product("proximo", months = 1),
            product("caducado", months = -2)
        ).sortedWith(urgencyOrder).map { it.product.name }

        assertEquals(listOf("caducado", "proximo", "lejano", "vendas", "agotado"), sorted)
    }
}
