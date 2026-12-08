package com.shopkeeper.ui.viewmodel

import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.util.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

/** The last checks before a product is saved, and the product that is saved. */
class ProductInputRulesTest {

    private val oversold = Product(id = "7", code = "107", name = "Eggs", quantity = -3)
    private val shop = listOf(
        oversold,
        Product(id = "8", code = "#1004", name = "Milk"),
        Product(id = "9", code = "BARCODE-1", name = "Tea")
    )

    private val base = ProductInput(
        id = null,
        code = "",
        name = "Sugar",
        category = "Groceries",
        purchasePriceMinor = 9_000L,
        salesPriceMinor = 11_000L,
        quantity = 10,
        unit = "kg",
        lowStockThreshold = 2
    )

    /** [base] with the given changes; only what a case is about is named. */
    private fun input(
        id: String? = base.id,
        code: String = base.code,
        name: String = base.name,
        buying: Long = base.purchasePriceMinor,
        selling: Long = base.salesPriceMinor,
        quantity: Int = base.quantity
    ) = base.copy(
        id = id,
        code = code,
        name = name,
        purchasePriceMinor = buying,
        salesPriceMinor = selling,
        quantity = quantity
    )

    private fun problemWith(input: ProductInput, products: List<Product> = shop): Int? {
        val problem = ProductInputRules.problem(input, products) as UiText.StringResource?
        return problem?.resId
    }

    @Test
    fun `each rule refuses what it should and lets its boundary through`() {
        val cases: List<Pair<ProductInput, Int?>> = listOf(
            input() to null,
            input(name = "") to R.string.error_product_name_empty,
            input(name = "   ") to R.string.error_product_name_empty,
            input(selling = -1L) to R.string.error_prices_negative,
            input(buying = -1L) to R.string.error_prices_negative,
            input(buying = 0L, selling = 0L) to null,
            input(quantity = -1) to R.string.error_quantity_negative,
            input(quantity = 0) to null,
            input(selling = MAX_PRICE_MINOR) to null,
            input(buying = MAX_PRICE_MINOR) to null,
            input(selling = MAX_PRICE_MINOR + 1) to R.string.error_price_exceed_limit,
            input(buying = MAX_PRICE_MINOR + 1) to R.string.error_price_exceed_limit,
            input(quantity = MAX_QUANTITY) to null,
            input(quantity = MAX_QUANTITY + 1) to R.string.error_quantity_exceed_limit
        )
        cases.forEach { (input, expected) -> assertEquals(input.toString(), expected, problemWith(input)) }
    }

    @Test
    fun `the first broken rule is the one reported`() {
        assertEquals(R.string.error_product_name_empty, problemWith(input(name = "", selling = -1L, quantity = -1)))
        assertEquals(R.string.error_prices_negative, problemWith(input(selling = -1L, quantity = -1)))
        assertEquals(R.string.error_quantity_negative, problemWith(input(quantity = -1, selling = MAX_PRICE_MINOR + 1)))
    }

    @Test
    fun `oversold stock may be saved unchanged, but not changed to another negative value`() {
        assertEquals(null, problemWith(input(id = "7", quantity = -3)))
        assertEquals(R.string.error_quantity_negative, problemWith(input(id = "7", quantity = -4)))
        assertEquals(null, problemWith(input(id = "7", quantity = 5)))
    }

    @Test
    fun `a negative quantity is refused for a new product or one not on the list`() {
        assertEquals(R.string.error_quantity_negative, problemWith(input(id = null, quantity = -3)))
        assertEquals(R.string.error_quantity_negative, problemWith(input(id = "unknown", quantity = -3)))
    }

    @Test
    fun `an empty code gets the next automatic number`() {
        val cases = listOf(
            Triple("", emptyList<Product>(), "#1001"),
            Triple("  ", emptyList(), "#1001"),
            Triple("#", emptyList(), "#1001"),
            Triple("", shop, "#1005"),
            Triple("", listOf(Product(code = "5")), "#1001"),
            Triple("", listOf(Product(code = "2000")), "#2001")
        )
        cases.forEach { (code, products, expected) ->
            assertEquals("code '$code'", expected, ProductInputRules.toProduct(input(code = code), products).code)
        }
    }

    @Test
    fun `a typed code is kept as typed, without the spaces`() {
        assertEquals("BARCODE-2", ProductInputRules.toProduct(input(code = " BARCODE-2 "), shop).code)
        assertEquals("#1010", ProductInputRules.toProduct(input(code = "#1010"), shop).code)
    }

    @Test
    fun `the saved product is the input, tidied`() {
        val saved = ProductInputRules.toProduct(
            input(id = "8", code = "#1004", name = "  Milk 1L ").copy(category = " Dairy ", unit = "L"),
            shop
        )

        assertEquals(
            Product(
                id = "8",
                code = "#1004",
                name = "Milk 1L",
                category = "Dairy",
                purchasePriceMinor = 9_000L,
                salesPriceMinor = 11_000L,
                quantity = 10,
                unit = "L",
                lowStockThreshold = 2
            ),
            saved
        )
    }

    @Test
    fun `missing details get their defaults`() {
        val saved = ProductInputRules.toProduct(
            input(buying = -1L).copy(category = "  ", unit = " ", lowStockThreshold = -5),
            emptyList()
        )

        assertEquals("", saved.id)
        assertEquals("General", saved.category)
        assertEquals("pcs", saved.unit)
        assertEquals(0, saved.lowStockThreshold)
        assertEquals(0L, saved.purchasePriceMinor)
    }

    @Test
    fun `oversold stock is saved unchanged`() {
        assertEquals(-3, ProductInputRules.toProduct(input(id = "7", code = "107", quantity = -3), shop).quantity)
    }

    private companion object {
        const val MAX_PRICE_MINOR = 100_000_000_000L
        const val MAX_QUANTITY = 1_000_000
    }
}
