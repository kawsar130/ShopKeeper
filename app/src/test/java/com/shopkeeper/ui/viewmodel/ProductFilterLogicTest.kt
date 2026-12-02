package com.shopkeeper.ui.viewmodel

import com.shopkeeper.data.model.Product
import org.junit.Assert.assertEquals
import org.junit.Test

class ProductFilterLogicTest {

    private val sampleProducts = listOf(
        Product(id = "1", code = "101", name = "Miniket Rice 5kg", category = "Groceries"),
        Product(id = "2", code = "102", name = "Soybean Cooking Oil 1L", category = "Groceries"),
        Product(id = "3", code = "201", name = "LED Bulb 15W", category = "Electronics"),
        Product(id = "4", code = "202", name = "Extension Cord 3M", category = "Electronics"),
        Product(id = "5", code = "301", name = "Cotton Bath Towel", category = "Clothing")
    )

    // Tests the production filter (ProductFilter), not a copy of it.
    private fun filterProducts(products: List<Product>, query: String, category: String): List<Product> =
        ProductFilter.filterProducts(products, query, category)

    @Test
    fun `category filter returns all products when category is All`() {
        val result = filterProducts(sampleProducts, query = "", category = "All")
        assertEquals(5, result.size)
    }

    @Test
    fun `category filter isolates matching category case-insensitively`() {
        val result = filterProducts(sampleProducts, query = "", category = "groceries")
        assertEquals(2, result.size)
        assertEquals(listOf("101", "102"), result.map { it.code })
    }

    @Test
    fun `search filter matches by product name substring`() {
        val result = filterProducts(sampleProducts, query = "rice", category = "All")
        assertEquals(1, result.size)
        assertEquals("Miniket Rice 5kg", result.first().name)
    }

    @Test
    fun `search filter matches by product code with or without hash prefix`() {
        val withoutHash = filterProducts(sampleProducts, query = "201", category = "All")
        assertEquals(1, withoutHash.size)
        assertEquals("LED Bulb 15W", withoutHash.first().name)

        val withHash = filterProducts(sampleProducts, query = "#201", category = "All")
        assertEquals(1, withHash.size)
        assertEquals("LED Bulb 15W", withHash.first().name)
    }

    @Test
    fun `multi-token search matches across name and spec code regardless of word order`() {
        val customProducts = listOf(
            Product(id = "1", code = "400MFD", name = "ABS Capacitor", category = "Electrical"),
            Product(id = "2", code = "200MFD", name = "Metal Capacitor", category = "Electrical")
        )

        val forwardMatch = filterProducts(customProducts, query = "ABS 400", category = "All")
        assertEquals(1, forwardMatch.size)
        assertEquals("ABS Capacitor", forwardMatch.first().name)

        val reverseMatch = filterProducts(customProducts, query = "400 ABS", category = "All")
        assertEquals(1, reverseMatch.size)
        assertEquals("ABS Capacitor", reverseMatch.first().name)
    }

    @Test
    fun `multi-token search matches across name and category simultaneously`() {
        val result = filterProducts(sampleProducts, query = "Cord Electronics", category = "All")
        assertEquals(1, result.size)
        assertEquals("Extension Cord 3M", result.first().name)
    }

    @Test
    fun `combined category and search query filters concurrently`() {
        val result = filterProducts(sampleProducts, query = "Cord", category = "Electronics")
        assertEquals(1, result.size)
        assertEquals("Extension Cord 3M", result.first().name)

        // Searching for "Cord" in "Groceries" should return empty
        val emptyResult = filterProducts(sampleProducts, query = "Cord", category = "Groceries")
        assertEquals(0, emptyResult.size)
    }

    private fun deriveCategories(products: List<Product>): List<String> {
        if (products.isEmpty()) return emptyList()
        val custom = products.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        return listOf("All") + custom
    }

    @Test
    fun `deriveCategories returns empty list when inventory has 0 products`() {
        val result = deriveCategories(emptyList())
        assertEquals(emptyList<String>(), result)
    }

    @Test
    fun `deriveCategories prepends All when inventory has at least one product`() {
        val result = deriveCategories(sampleProducts)
        assertEquals(listOf("All", "Clothing", "Electronics", "Groceries"), result)
    }

    @Test
    fun `deriveCategories returns only All when all products have blank categories`() {
        val productsWithBlankCategories = listOf(
            Product(id = "1", code = "101", name = "Item A", category = ""),
            Product(id = "2", code = "102", name = "Item B", category = "   ")
        )
        val result = deriveCategories(productsWithBlankCategories)
        assertEquals(listOf("All"), result)
    }

    private fun calculateNextProductCode(products: List<Product>): String {
        val maxExisting = products
            .mapNotNull { it.code.trim().removePrefix("#").toIntOrNull() }
            .maxOrNull() ?: 1000
        val nextNumber = (maxExisting + 1).coerceAtLeast(1001)
        return "#$nextNumber"
    }

    @Test
    fun `calculateNextProductCode returns 1001 when inventory is empty`() {
        val result = calculateNextProductCode(emptyList())
        assertEquals("#1001", result)
    }

    @Test
    fun `calculateNextProductCode increments from max numeric code without colliding on deletion`() {
        // Products #1001, #1003, #1005 (e.g. #1002 and #1004 were deleted)
        val products = listOf(
            Product(id = "1", code = "#1001", name = "Item 1"),
            Product(id = "3", code = "1003", name = "Item 3"),
            Product(id = "5", code = "#1005", name = "Item 5")
        )
        // With simple size + 1001, next would be 1001 + 3 = 1004 (or 1003 collision).
        // With maxExisting + 1, it must be 1006.
        val result = calculateNextProductCode(products)
        assertEquals("#1006", result)
    }

    @Test
    fun `calculateNextProductCode ignores non-numeric specs gracefully`() {
        val products = listOf(
            Product(id = "1", code = "400MFD", name = "Capacitor"),
            Product(id = "2", code = "XL-RED", name = "Shirt"),
            Product(id = "3", code = "#1010", name = "Bulb")
        )
        val result = calculateNextProductCode(products)
        assertEquals("#1011", result)
    }

    @Test
    fun `stats count every product regardless of the search`() {
        val products = sampleProducts.mapIndexed { i, p ->
            p.copy(purchasePriceMinor = 100L, salesPriceMinor = 150L, quantity = i + 1, lowStockThreshold = if (i == 0) 5 else 0)
        }
        val stats = ProductFilter.stats(products)
        assertEquals(5, stats.totalCount)
        assertEquals(1, stats.lowStockCount)
        assertEquals((1..5).sum() * 100L, stats.totalPurchaseValueMinor)
        assertEquals((1..5).sum() * 150L, stats.totalSalesValueMinor)
    }
}
