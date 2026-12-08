package com.shopkeeper.ui.viewmodel

import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.parseToMinorUnits

/** The product form's fields that can be wrong. */
enum class ProductField { Name, Code, BuyingPrice, SellingPrice, Quantity }

/** What [ProductFormValidator] makes of a draft. */
sealed interface ProductValidation {
    /** The draft can be saved as [product]. */
    data class Valid(val product: Product) : ProductValidation

    /** What is wrong, per field. */
    data class Invalid(val errors: Map<ProductField, UiText>) : ProductValidation
}

/**
 * Every rule a product passes before it is saved, in one place: the name and the Selling Price are
 * required, prices are numbers that are not negative and not over the limit, the quantity is a
 * whole number within the limit (an oversold quantity may stay as it is), the code is not another
 * product's, and an empty code gets the next automatic number. Pure Kotlin, so a table of cases
 * tests it.
 */
object ProductFormValidator {

    /** 1 billion major units. */
    const val MAX_PRICE_MINOR = 100_000_000_000L
    const val MAX_QUANTITY = 1_000_000

    /**
     * @param decimalSeparator the app language's decimal separator, for reading the prices.
     * @param products the shop's products, for the code check and the next automatic number.
     * @param editing the product being edited, or null when adding one.
     */
    fun validate(
        draft: ProductDraft,
        decimalSeparator: Char,
        products: List<Product>,
        editing: Product?
    ): ProductValidation {
        val errors = mutableMapOf<ProductField, UiText>()
        val name = draft.name.trim()
        if (name.isEmpty()) errors[ProductField.Name] = text(R.string.name_required_error)

        val sellingPrice = readPrice(draft.sellingPriceText, decimalSeparator, required = true)
        sellingPrice.error?.let { errors[ProductField.SellingPrice] = it }
        val buyingPrice = readPrice(draft.buyingPriceText, decimalSeparator, required = false)
        buyingPrice.error?.let { errors[ProductField.BuyingPrice] = it }

        val quantity = draft.quantityText.trim().ifEmpty { ProductDraft.DEFAULT_QUANTITY }.toIntOrNull()
        quantityProblem(quantity, editing)?.let { errors[ProductField.Quantity] = it }

        val typedCode = draft.code.trim()
        val code = if (typedCode.removePrefix("#").isEmpty()) {
            "#${CatalogRules.nextProductNumber(products)}"
        } else {
            typedCode
        }
        // Letter case doesn't count, as in the repository's own check (ProductDao, COLLATE NOCASE).
        if (products.any { it.id != editing?.id && it.code.equals(code, ignoreCase = true) }) {
            errors[ProductField.Code] = UiText.StringResource(R.string.error_product_code_taken, code)
        }

        if (errors.isNotEmpty()) return ProductValidation.Invalid(errors)
        return ProductValidation.Valid(
            Product(
                id = editing?.id.orEmpty(),
                code = code,
                name = name,
                category = draft.category.trim().ifEmpty { ProductDraft.DEFAULT_CATEGORY },
                purchasePriceMinor = buyingPrice.minor,
                salesPriceMinor = sellingPrice.minor,
                quantity = checkNotNull(quantity),
                unit = draft.unit.ifBlank { ProductDraft.DEFAULT_UNIT },
                lowStockThreshold = if (draft.isLowStockAlertOn) draft.lowStockThreshold.coerceAtLeast(1) else 0
            )
        )
    }

    private class Price(val minor: Long, val error: UiText?)

    /** An optional price left empty is 0. */
    private fun readPrice(input: String, decimalSeparator: Char, required: Boolean): Price {
        val minor = if (input.isBlank()) 0L else parseToMinorUnits(input, decimalSeparator)
        val error = when {
            input.isBlank() -> if (required) text(R.string.selling_price_required_error) else null
            minor == null -> text(R.string.invalid_price_error)
            minor < 0L -> text(R.string.price_negative_error)
            minor > MAX_PRICE_MINOR -> text(R.string.price_too_large_error)
            else -> null
        }
        return Price(minor ?: 0L, error)
    }

    private fun quantityProblem(quantity: Int?, editing: Product?): UiText? = when {
        quantity == null -> text(R.string.quantity_invalid_error)

        // Oversold stock (sales merged from several phones) may be saved as it is while other
        // fields change; a new negative value may not.
        quantity < 0 && quantity != editing?.quantity -> text(R.string.quantity_negative_error)

        quantity > MAX_QUANTITY -> text(R.string.quantity_too_large_error)

        else -> null
    }

    private fun text(id: Int) = UiText.StringResource(id)
}
