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
        val others = (categories + products.map { it.category })
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.isAll() && !it.isGeneral() }
            .distinctBy { it.lowercase() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return listOf(GENERAL) + others
    }

    /**
     * What the category picker sheet shows for a search: the categories to list, the name it
     * offers to create, if any, and whether the search is the reserved name "All", which the sheet
     * explains instead of offering it.
     */
    data class PickerSearch(val matches: List<String>, val createName: String?, val isReserved: Boolean = false)

    /**
     * What "All" and "General" are called in the app language, so a search for "সাধারণ" finds
     * General and never offers to create a second category that looks the same on screen.
     */
    data class ReservedLabels(val all: String = ALL, val general: String = GENERAL)

    /**
     * The category picker's search over [categories] (from [managedCategories]). A blank search
     * lists them all. Otherwise it lists those containing [query] and offers to create the trimmed
     * query, unless that name is already listed (ignoring case) or reserved ("All", "General").
     * Searching a reserved name that matches nothing lists every category, so the sheet is never empty.
     * A search for "All" is flagged [PickerSearch.isReserved] so the sheet can say why nothing is offered.
     * The reserved names also match in the app language ([labels]).
     */
    fun pickerSearch(
        categories: List<String>,
        query: String,
        labels: ReservedLabels = ReservedLabels()
    ): PickerSearch {
        val name = query.trim()
        if (name.isEmpty()) return PickerSearch(categories, createName = null)
        val matches = categories.filter {
            it.contains(name, ignoreCase = true) || (it.isGeneral() && labels.general.contains(name, ignoreCase = true))
        }
        val isReserved = name.isAll() || name.equals(labels.all, ignoreCase = true)
        val isGeneral = name.isGeneral() || name.equals(labels.general, ignoreCase = true)
        val canCreate = !isReserved && !isGeneral && categories.none { it.equals(name, ignoreCase = true) }
        return when {
            canCreate -> PickerSearch(matches, createName = name)
            matches.isEmpty() -> PickerSearch(categories, createName = null, isReserved = isReserved)
            else -> PickerSearch(matches, createName = null, isReserved = isReserved)
        }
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
