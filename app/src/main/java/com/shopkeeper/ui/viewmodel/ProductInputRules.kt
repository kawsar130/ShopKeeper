package com.shopkeeper.ui.viewmodel

import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.util.UiText

/**
 * The checks a product passes before it is saved, and the product that is saved. The form checks
 * the same while typing; these are the last word. P2-06 replaces both with one `ProductDraft` validator.
 */
object ProductInputRules {

    /** 1 billion major units. */
    private const val MAX_PRICE_MINOR = 100_000_000_000L
    private const val MAX_QUANTITY = 1_000_000

    /** Why [input] cannot be saved, or null. [products] is the shop's full list. */
    fun problem(input: ProductInput, products: List<Product>): UiText? {
        // Oversold stock (merged sales from several phones) may be saved unchanged; a new
        // negative value may not.
        val currentQuantity = input.id?.let { id -> products.firstOrNull { it.id == id }?.quantity }
        val message = when {
            input.name.trim().isEmpty() -> R.string.error_product_name_empty

            input.salesPriceMinor < 0L || input.purchasePriceMinor < 0L -> R.string.error_prices_negative

            input.quantity < 0 && input.quantity != currentQuantity -> R.string.error_quantity_negative

            input.salesPriceMinor > MAX_PRICE_MINOR || input.purchasePriceMinor > MAX_PRICE_MINOR ->
                R.string.error_price_exceed_limit

            input.quantity > MAX_QUANTITY -> R.string.error_quantity_exceed_limit

            else -> return null
        }
        return UiText.StringResource(message)
    }

    /** The product to save for [input]. An empty code gets the next automatic number ("#1001"). */
    fun toProduct(input: ProductInput, products: List<Product>): Product {
        val rawCode = input.code.trim().removePrefix("#")
        return Product(
            id = input.id ?: "",
            code = if (rawCode.isEmpty()) "#${CatalogRules.nextProductNumber(products)}" else input.code.trim(),
            name = input.name.trim(),
            category = input.category.trim().ifEmpty { "General" },
            purchasePriceMinor = input.purchasePriceMinor.coerceAtLeast(0L),
            salesPriceMinor = input.salesPriceMinor,
            quantity = input.quantity,
            unit = input.unit.ifBlank { "pcs" },
            lowStockThreshold = input.lowStockThreshold.coerceAtLeast(0)
        )
    }
}
