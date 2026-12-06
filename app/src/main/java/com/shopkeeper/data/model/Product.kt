package com.shopkeeper.data.model

import java.util.UUID

/**
 * Domain model representing a product in the shop.
 * All financial amounts are exact Long minor units (e.g. cents, paisa: 1.50 -> 150L). There are
 * deliberately no Double money accessors; convert only through [MinorUnits] or the UI formatters.
 */
data class Product(
    val id: String = "",
    val code: String = "",
    val name: String = "",
    val category: String = "General",
    val purchasePriceMinor: Long = 0L,
    val salesPriceMinor: Long = 0L,
    val quantity: Int = 0,
    val unit: String = "pcs",
    val lowStockThreshold: Int = 0,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val updatedAt: String = ""
) {
    /**
     * Profit per single unit in minor units (Sales Price - Purchase Price)
     */
    val profitMinor: Long
        get() = salesPriceMinor - purchasePriceMinor

    /**
     * Markup as a percentage of purchase cost: ((Sales Price - Purchase Price) / Purchase Price) * 100
     * Answers: "How much did I mark up the cost?"
     */
    val markupPercentage: Double
        get() = when {
            purchasePriceMinor > 0L -> ((salesPriceMinor - purchasePriceMinor).toDouble() / purchasePriceMinor.toDouble()) * 100.0

            salesPriceMinor > 0L -> 100.0

            // Pure profit on promotional or zero-cost stock
            else -> 0.0
        }

    /**
     * Gross Profit Margin as a percentage of sales price: ((Sales Price - Purchase Price) / Sales Price) * 100
     * Answers: "What percentage of the selling price is profit?"
     */
    val profitMarginPercentage: Double
        get() = when {
            salesPriceMinor > 0L -> ((salesPriceMinor - purchasePriceMinor).toDouble() / salesPriceMinor.toDouble()) * 100.0
            else -> 0.0
        }

    /**
     * Low stock flag: true when low-stock alerts are enabled (threshold > 0) and quantity is between 1 and threshold.
     * When lowStockThreshold is 0, alerts are disabled.
     */
    val isLowStock: Boolean
        get() = lowStockThreshold > 0 && quantity in 1..lowStockThreshold

    /**
     * Total inventory value at purchase cost in minor units
     */
    val totalPurchaseValueMinor: Long
        get() = purchasePriceMinor * quantity.coerceAtLeast(0)

    /**
     * Total inventory value at sales price in minor units
     */
    val totalSalesValueMinor: Long
        get() = salesPriceMinor * quantity.coerceAtLeast(0)
}
