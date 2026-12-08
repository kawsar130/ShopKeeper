package com.shopkeeper.ui.viewmodel

import com.shopkeeper.data.model.Product

/**
 * Category lists and product-code rules shared by screens and view models, as plain functions
 * so tests exercise the real code.
 */
object CatalogRules {

    /** The filter value for every category. A UI-only value from P3-08 on. */
    const val ALL_CATEGORIES = "All"

    /** The first automatic product code. */
    const val FIRST_AUTO_CODE = 1001

    private const val ALL = ALL_CATEGORIES
    private const val GENERAL = "General"

    private fun String.isAll() = equals(ALL, ignoreCase = true)
    private fun String.isGeneral() = equals(GENERAL, ignoreCase = true)

    /**
     * Filter chips on the product list: "All" first, then every category used by a product or
     * created by the user, deduplicated ignoring case and sorted. Empty when there are none.
     */
    fun filterChips(productCategories: Collection<String>, customCategories: Collection<String>): List<String> {
        val distinct = (productCategories.map { it.trim() } + customCategories)
            .filter { it.isNotBlank() && !it.isAll() }
            .distinctBy { it.lowercase() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return if (distinct.isEmpty()) emptyList() else listOf(ALL) + distinct
    }

    /**
     * Categories on the Categories screen and in the picker: "General" always first (it cannot be
     * deleted), then the rest deduplicated ignoring case and sorted.
     */
    fun managedCategories(categories: Collection<String>, products: Collection<Product> = emptyList()): List<String> {
        val others = (categories + products.map { it.category.trim() })
            .filter { it.isNotBlank() && !it.isAll() && !it.isGeneral() }
            .distinctBy { it.lowercase() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return listOf(GENERAL) + others
    }

    /**
     * Quick chips in the category picker: the first [limit] categories, with the selected one
     * always included (put first if it would not otherwise show).
     */
    fun pickerTopChips(categories: List<String>, selectedCategory: String, limit: Int = 5): List<String> {
        val top = categories.take(limit).toMutableList()
        if (selectedCategory.isNotBlank() && top.none { it.equals(selectedCategory, ignoreCase = true) }) {
            top.add(0, selectedCategory)
        }
        return top.distinct().take(limit)
    }

    /**
     * Renaming [oldName] to [newName] would merge it into another existing category (ignoring
     * case). Renaming a category to itself, or only changing its letter case, is not a clash.
     */
    fun renameClashes(newName: String, oldName: String, categories: Collection<String>): Boolean {
        val trimmed = newName.trim()
        return trimmed.isNotBlank() &&
            !trimmed.equals(oldName, ignoreCase = true) &&
            categories.any { it.equals(trimmed, ignoreCase = true) }
    }

    /**
     * Next automatic product code: one more than the highest numeric code ("#1005" or "1005"),
     * starting at 1001. Codes freed by deletions are not reused, so it never collides.
     */
    fun nextProductNumber(products: Collection<Product>): Int {
        val maxExisting = products
            .mapNotNull { it.code.trim().removePrefix("#").toIntOrNull() }
            .maxOrNull() ?: (FIRST_AUTO_CODE - 1)
        return (maxExisting + 1).coerceAtLeast(FIRST_AUTO_CODE)
    }
}
