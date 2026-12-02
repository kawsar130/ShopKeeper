package com.shopkeeper.ui.viewmodel

import com.shopkeeper.data.model.Product

/**
 * Category and search filtering for the product list, as plain functions so the view model can
 * run them off the main thread and tests can call the real logic.
 */
object ProductFilter {

    private val WHITESPACE = "\\s+".toRegex()

    /** A product with its search text built once per data change, not once per keystroke. */
    class Indexed(val product: Product) {
        val searchText: String = "${product.name} ${product.code} ${product.category}"
    }

    fun index(products: List<Product>): List<Indexed> = products.map(::Indexed)

    /**
     * Keeps products in [category] (or all for "All"/blank) whose name, code or category contain
     * every whitespace-separated token of [query], ignoring case. A leading "#" on a token is
     * optional, so "#101" also finds code "101".
     */
    fun filter(products: List<Indexed>, query: String, category: String): List<Product> {
        val byCategory = if (category != "All" && category.isNotBlank()) {
            products.filter { it.product.category.equals(category, ignoreCase = true) }
        } else {
            products
        }
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank()) return byCategory.map { it.product }

        val tokens = trimmedQuery.split(WHITESPACE).filter { it.isNotBlank() }
        return byCategory
            .filter { indexed ->
                tokens.all { token ->
                    val cleanToken = token.removePrefix("#")
                    indexed.searchText.contains(token, ignoreCase = true) ||
                        (cleanToken.isNotEmpty() && indexed.searchText.contains(cleanToken, ignoreCase = true))
                }
            }
            .map { it.product }
    }

    fun filterProducts(products: List<Product>, query: String, category: String): List<Product> =
        filter(index(products), query, category)

    fun stats(products: List<Product>): InventoryStats = InventoryStats(
        totalCount = products.size,
        lowStockCount = products.count { it.isLowStock },
        totalPurchaseValueMinor = products.sumOf { it.totalPurchaseValueMinor },
        totalSalesValueMinor = products.sumOf { it.totalSalesValueMinor }
    )
}
