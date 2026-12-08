package com.shopkeeper.ui.viewmodel

import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.ProductFormValidator.MAX_PRICE_MINOR
import com.shopkeeper.ui.viewmodel.ProductFormValidator.MAX_QUANTITY
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/** Every rule a product draft passes before it is saved, and the product that is saved (P2-06). */
class ProductFormValidatorTest {

    private val oversold = Product(id = "7", code = "107", name = "Eggs", quantity = -3)
    private val milk = Product(id = "8", code = "#1004", name = "Milk")
    private val tea = Product(id = "9", code = "BARCODE-1", name = "Tea")
    private val shop = listOf(oversold, milk, tea)

    /** A draft every rule accepts; each case changes only what it is about. */
    private val valid = ProductDraft(
        name = "Sugar",
        code = "SUGAR-1",
        category = "Groceries",
        buyingPriceText = "90",
        sellingPriceText = "110",
        quantityText = "10",
        unit = "kg",
        isLowStockAlertOn = true,
        lowStockThreshold = 2
    )

    /** The largest price, as the user types it: 1,000,000,000.00. */
    private val maxPriceText = "1000000000"
    private val overMaxPriceText = "1000000000.01"

    private class Case(
        val label: String,
        val draft: ProductDraft,
        val editing: Product? = null,
        val errors: Map<ProductField, UiText> = emptyMap()
    )

    private fun text(id: Int, vararg args: Any) = UiText.StringResource(id, *args)

    private fun validate(
        draft: ProductDraft,
        separator: Char = '.',
        products: List<Product> = shop,
        editing: Product? = null
    ) = ProductFormValidator.validate(draft, separator, products, editing)

    private fun errorsOf(result: ProductValidation): Map<ProductField, UiText> = when (result) {
        is ProductValidation.Invalid -> result.errors
        is ProductValidation.Valid -> emptyMap()
    }

    private fun saved(
        draft: ProductDraft,
        separator: Char = '.',
        products: List<Product> = shop,
        editing: Product? = null
    ): Product = when (val result = validate(draft, separator, products, editing)) {
        is ProductValidation.Valid -> result.product
        is ProductValidation.Invalid -> fail("Refused with ${result.errors.keys}") as Nothing
    }

    /** Only [field] is wrong, with this message. */
    private fun only(field: ProductField, id: Int, vararg args: Any) = mapOf(field to text(id, *args))

    private fun assertCases(cases: List<Case>) = cases.forEach { case ->
        assertEquals(case.label, case.errors, errorsOf(validate(case.draft, editing = case.editing)))
    }

    @Test
    fun `a complete draft passes`() {
        assertEquals(emptyMap<ProductField, UiText>(), errorsOf(validate(valid)))
    }

    @Test
    fun `the name is required`() = assertCases(
        listOf(
            Case("empty", valid.copy(name = ""), errors = only(ProductField.Name, R.string.name_required_error)),
            Case("blanks", valid.copy(name = "   "), errors = only(ProductField.Name, R.string.name_required_error)),
            Case("one letter", valid.copy(name = "x"))
        )
    )

    @Test
    fun `the Selling Price is required, a number, not negative and within the limit`() = assertCases(
        listOf(
            Case(
                "empty",
                valid.copy(sellingPriceText = ""),
                errors = only(ProductField.SellingPrice, R.string.selling_price_required_error)
            ),
            Case(
                "blanks",
                valid.copy(sellingPriceText = "  "),
                errors = only(ProductField.SellingPrice, R.string.selling_price_required_error)
            ),
            Case(
                "unreadable",
                valid.copy(sellingPriceText = "12a"),
                errors = only(ProductField.SellingPrice, R.string.invalid_price_error)
            ),
            Case(
                "negative",
                valid.copy(sellingPriceText = "-0.01"),
                errors = only(ProductField.SellingPrice, R.string.price_negative_error)
            ),
            Case("free: 0", valid.copy(sellingPriceText = "0", buyingPriceText = "")),
            Case("at the limit", valid.copy(sellingPriceText = maxPriceText)),
            Case(
                "one minor unit over the limit",
                valid.copy(sellingPriceText = overMaxPriceText),
                errors = only(ProductField.SellingPrice, R.string.price_too_large_error)
            )
        )
    )

    @Test
    fun `the Buying Price is optional, but a number, not negative and within the limit`() = assertCases(
        listOf(
            Case("empty", valid.copy(buyingPriceText = "")),
            Case("blanks", valid.copy(buyingPriceText = "   ")),
            Case(
                "unreadable",
                valid.copy(buyingPriceText = "1,5,0"),
                errors = only(ProductField.BuyingPrice, R.string.invalid_price_error)
            ),
            Case(
                "negative",
                valid.copy(buyingPriceText = "-1"),
                errors = only(ProductField.BuyingPrice, R.string.price_negative_error)
            ),
            Case("at the limit", valid.copy(buyingPriceText = maxPriceText)),
            Case(
                "one minor unit over the limit",
                valid.copy(buyingPriceText = overMaxPriceText),
                errors = only(ProductField.BuyingPrice, R.string.price_too_large_error)
            )
        )
    )

    @Test
    fun `the quantity is a whole number, not negative and within the limit`() = assertCases(
        listOf(
            Case("empty", valid.copy(quantityText = "")),
            Case(
                "a fraction",
                valid.copy(quantityText = "1.5"),
                errors = only(ProductField.Quantity, R.string.quantity_invalid_error)
            ),
            Case(
                "words",
                valid.copy(quantityText = "ten"),
                errors = only(ProductField.Quantity, R.string.quantity_invalid_error)
            ),
            Case(
                "negative",
                valid.copy(quantityText = "-1"),
                errors = only(ProductField.Quantity, R.string.quantity_negative_error)
            ),
            Case("0", valid.copy(quantityText = "0")),
            Case("at the limit", valid.copy(quantityText = MAX_QUANTITY.toString())),
            Case(
                "one over the limit",
                valid.copy(quantityText = (MAX_QUANTITY + 1).toString()),
                errors = only(ProductField.Quantity, R.string.quantity_too_large_error)
            )
        )
    )

    @Test
    fun `a code another product has is refused, but the edited product may keep its own`() = assertCases(
        listOf(
            Case(
                "another product's code",
                valid.copy(code = "BARCODE-1"),
                errors = only(ProductField.Code, R.string.error_product_code_taken, "BARCODE-1")
            ),
            Case(
                "another product's code, with spaces",
                valid.copy(code = " BARCODE-1 "),
                errors = only(ProductField.Code, R.string.error_product_code_taken, "BARCODE-1")
            ),
            Case(
                "another product's code, while editing",
                valid.copy(code = "BARCODE-1"),
                editing = milk,
                errors = only(ProductField.Code, R.string.error_product_code_taken, "BARCODE-1")
            ),
            Case(
                "another product's code in other letter case, as the repository's NOCASE check",
                valid.copy(code = "barcode-1"),
                errors = only(ProductField.Code, R.string.error_product_code_taken, "barcode-1")
            ),
            Case("the edited product keeping its own code", valid.copy(code = "BARCODE-1"), editing = tea),
            Case("the edited product changing its own code's case", valid.copy(code = "Barcode-1"), editing = tea)
        )
    )

    @Test
    fun `oversold stock may be saved as it is, but not changed to another negative value`() {
        val negative = text(R.string.quantity_negative_error)

        assertEquals(-3, saved(valid.copy(code = "107", quantityText = "-3"), editing = oversold).quantity)
        assertEquals(
            mapOf(ProductField.Quantity to negative),
            errorsOf(validate(valid.copy(quantityText = "-4"), editing = oversold))
        )
        assertEquals(5, saved(valid.copy(quantityText = "5"), editing = oversold).quantity)
    }

    @Test
    fun `a negative quantity is refused for a new product even if another product has it`() {
        assertEquals(
            mapOf(ProductField.Quantity to text(R.string.quantity_negative_error)),
            errorsOf(validate(valid.copy(quantityText = "-3"), editing = null))
        )
    }

    @Test
    fun `an empty quantity means one`() {
        assertEquals(1, saved(valid.copy(quantityText = "")).quantity)
        assertEquals(1, saved(valid.copy(quantityText = "   ")).quantity)
        assertEquals(12, saved(valid.copy(quantityText = " 12 ")).quantity)
    }

    @Test
    fun `an empty Buying Price is saved as 0`() {
        assertEquals(0L, saved(valid.copy(buyingPriceText = "")).purchasePriceMinor)
    }

    @Test
    fun `prices at the limit are saved exactly`() {
        val product = saved(valid.copy(buyingPriceText = maxPriceText, sellingPriceText = maxPriceText))
        assertEquals(MAX_PRICE_MINOR, product.purchasePriceMinor)
        assertEquals(MAX_PRICE_MINOR, product.salesPriceMinor)
    }

    @Test
    fun `an empty code gets the next automatic number`() {
        val cases = listOf(
            Triple("", emptyList<Product>(), "#1001"),
            Triple("  ", emptyList(), "#1001"),
            Triple("#", emptyList(), "#1001"),
            Triple(" # ", emptyList(), "#1001"),
            Triple("", shop, "#1005"),
            Triple("", listOf(Product(code = "5")), "#1001"),
            Triple("", listOf(Product(code = "2000")), "#2001")
        )
        cases.forEach { (code, products, expected) ->
            assertEquals("code '$code'", expected, saved(valid.copy(code = code), products = products).code)
        }
    }

    @Test
    fun `an edited product whose code is cleared gets the next automatic number`() {
        assertEquals("#1005", saved(valid.copy(code = ""), editing = milk).code)
    }

    @Test
    fun `a typed code is kept as typed, without the spaces`() {
        assertEquals("BARCODE-2", saved(valid.copy(code = " BARCODE-2 ")).code)
        assertEquals("#1010", saved(valid.copy(code = "#1010")).code)
    }

    @Test
    fun `the saved product is the draft, tidied`() {
        val product = saved(
            valid.copy(
                name = "  Milk 1L ",
                code = "#1004",
                category = " Dairy ",
                buyingPriceText = "90.5",
                sellingPriceText = "110.25",
                unit = "L"
            ),
            editing = milk
        )

        assertEquals(
            Product(
                id = "8",
                code = "#1004",
                name = "Milk 1L",
                category = "Dairy",
                purchasePriceMinor = 9_050L,
                salesPriceMinor = 11_025L,
                quantity = 10,
                unit = "L",
                lowStockThreshold = 2
            ),
            product
        )
    }

    @Test
    fun `a new product has no id yet`() {
        assertEquals("", saved(valid).id)
    }

    @Test
    fun `missing category and unit get their defaults`() {
        val product = saved(valid.copy(category = "  ", unit = " "))
        assertEquals("General", product.category)
        assertEquals("pcs", product.unit)
    }

    @Test
    fun `the low-stock threshold is 0 when the alert is off and at least 1 when it is on`() {
        val cases = listOf(
            Triple(false, 7, 0),
            Triple(false, 0, 0),
            Triple(true, 7, 7),
            Triple(true, 1, 1),
            Triple(true, 0, 1),
            Triple(true, -2, 1)
        )
        cases.forEach { (isOn, threshold, expected) ->
            val draft = valid.copy(isLowStockAlertOn = isOn, lowStockThreshold = threshold)
            assertEquals("alert $isOn, threshold $threshold", expected, saved(draft).lowStockThreshold)
        }
    }

    @Test
    fun `prices are read with the app language's decimal separator`() {
        val cases = listOf(
            Triple("1.500,50", ',', 150_050L),
            Triple("1.500", ',', 150_000L),
            Triple("1.500", '.', 150L),
            Triple("12,5", ',', 1_250L),
            Triple("1,500.50", '.', 150_050L),
            Triple("১২.৫০", '.', 1_250L)
        )
        cases.forEach { (typed, separator, expected) ->
            val product = saved(valid.copy(buyingPriceText = typed, sellingPriceText = typed), separator = separator)
            assertEquals("'$typed' with '$separator'", expected, product.salesPriceMinor)
            assertEquals("'$typed' with '$separator'", expected, product.purchasePriceMinor)
        }
    }

    @Test
    fun `every broken rule is reported at once`() {
        val draft = ProductDraft(
            name = " ",
            code = "107",
            buyingPriceText = "-5",
            sellingPriceText = "abc",
            quantityText = "x"
        )

        assertEquals(
            mapOf(
                ProductField.Name to text(R.string.name_required_error),
                ProductField.Code to text(R.string.error_product_code_taken, "107"),
                ProductField.BuyingPrice to text(R.string.price_negative_error),
                ProductField.SellingPrice to text(R.string.invalid_price_error),
                ProductField.Quantity to text(R.string.quantity_invalid_error)
            ),
            errorsOf(validate(draft))
        )
    }
}
