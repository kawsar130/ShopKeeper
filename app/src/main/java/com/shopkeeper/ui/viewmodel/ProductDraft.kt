package com.shopkeeper.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.util.formatInputNumber

/**
 * What the product form holds while the user types: every field as typed, checked only when the
 * user saves ([ProductFormValidator]). It lives in the form ViewModel's [SavedStateHandle], so it
 * survives rotation and process death (ADR-0007 part 8).
 *
 * Categories are still names here; P3-08 makes them an entity with an id.
 */
@Immutable
data class ProductDraft(
    val name: String = "",
    /** Empty means "give it the next automatic number". */
    val code: String = "",
    val category: String = DEFAULT_CATEGORY,
    val buyingPriceText: String = "",
    val sellingPriceText: String = "",
    val quantityText: String = DEFAULT_QUANTITY,
    val unit: String = DEFAULT_UNIT,
    val isLowStockAlertOn: Boolean = false,
    /** Kept while the alert is off, so turning it back on restores it. */
    val lowStockThreshold: Int = DEFAULT_LOW_STOCK_THRESHOLD
) {
    /** Writes every field to [handle], one key each (the handle holds only simple types). */
    fun saveTo(handle: SavedStateHandle) {
        handle[KEY_NAME] = name
        handle[KEY_CODE] = code
        handle[KEY_CATEGORY] = category
        handle[KEY_BUYING] = buyingPriceText
        handle[KEY_SELLING] = sellingPriceText
        handle[KEY_QUANTITY] = quantityText
        handle[KEY_UNIT] = unit
        handle[KEY_ALERT_ON] = isLowStockAlertOn
        handle[KEY_THRESHOLD] = lowStockThreshold
    }

    companion object {
        const val DEFAULT_CATEGORY = "General"
        const val DEFAULT_UNIT = "pcs"
        const val DEFAULT_QUANTITY = "1"
        const val DEFAULT_LOW_STOCK_THRESHOLD = 5

        private const val KEY_NAME = "draft.name"
        private const val KEY_CODE = "draft.code"
        private const val KEY_CATEGORY = "draft.category"
        private const val KEY_BUYING = "draft.buyingPrice"
        private const val KEY_SELLING = "draft.sellingPrice"
        private const val KEY_QUANTITY = "draft.quantity"
        private const val KEY_UNIT = "draft.unit"
        private const val KEY_ALERT_ON = "draft.lowStockAlertOn"
        private const val KEY_THRESHOLD = "draft.lowStockThreshold"

        /** The form filled in with [product], prices as the user would type them. */
        fun of(product: Product) = ProductDraft(
            name = product.name,
            code = product.code,
            category = product.category,
            // An unknown Buying Price is stored as 0 and shown as an empty field.
            buyingPriceText = product.purchasePriceMinor.takeIf { it > 0L }?.let(::formatInputNumber).orEmpty(),
            sellingPriceText = formatInputNumber(product.salesPriceMinor),
            quantityText = product.quantity.toString(),
            unit = product.unit,
            isLowStockAlertOn = product.lowStockThreshold > 0,
            lowStockThreshold = product.lowStockThreshold.takeIf { it > 0 } ?: DEFAULT_LOW_STOCK_THRESHOLD
        )

        /** The draft saved in [handle], or null when none was saved yet. */
        fun restoreFrom(handle: SavedStateHandle): ProductDraft? {
            if (!handle.contains(KEY_NAME)) return null
            val defaults = ProductDraft()
            return ProductDraft(
                name = handle[KEY_NAME] ?: defaults.name,
                code = handle[KEY_CODE] ?: defaults.code,
                category = handle[KEY_CATEGORY] ?: defaults.category,
                buyingPriceText = handle[KEY_BUYING] ?: defaults.buyingPriceText,
                sellingPriceText = handle[KEY_SELLING] ?: defaults.sellingPriceText,
                quantityText = handle[KEY_QUANTITY] ?: defaults.quantityText,
                unit = handle[KEY_UNIT] ?: defaults.unit,
                isLowStockAlertOn = handle[KEY_ALERT_ON] ?: defaults.isLowStockAlertOn,
                lowStockThreshold = handle[KEY_THRESHOLD] ?: defaults.lowStockThreshold
            )
        }
    }
}
