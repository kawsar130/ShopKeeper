package com.shopkeeper.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController

/**
 * What other screens hand back to the product list (navigation results, ADR-0007 part 9). They wait
 * in the product list's back stack entry, which is always under the shop's other screens, until the
 * product list shows again and reads them, in the order they were sent.
 */
sealed interface ProductListResult {
    /** Show [category], and search for [code] when given. */
    data class ShowOnList(val category: String, val code: String?) : ProductListResult

    data class CategoryRenamed(val oldName: String, val newName: String) : ProductListResult

    data class CategoryDeleted(val name: String) : ProductListResult

    /** The product form saved a product; [isNew] if it was added. */
    data class ProductSaved(val isNew: Boolean) : ProductListResult

    /** The product form closed because the product it edited was deleted. */
    data object EditedProductGone : ProductListResult
}

/** Leaves [result] for the product list. Does nothing outside the shop, where there is no product list. */
fun NavController.sendToProductList(result: ProductListResult) {
    val handle = runCatching { getBackStackEntry<Destination.Products>().savedStateHandle }.getOrNull() ?: return
    val waiting = handle.get<ArrayList<String>>(KEY_RESULTS).orEmpty()
    handle[KEY_RESULTS] = ArrayList(waiting + result.encode())
}

/** Hands the results waiting in [entry] (the product list's) to [onResult], once each. */
@Composable
fun ReceiveProductListResults(entry: NavBackStackEntry, onResult: (ProductListResult) -> Unit) {
    LaunchedEffect(entry) {
        entry.savedStateHandle.getStateFlow(KEY_RESULTS, ArrayList<String>()).collect { encoded ->
            if (encoded.isEmpty()) return@collect
            entry.savedStateHandle[KEY_RESULTS] = ArrayList<String>()
            decode(encoded).forEach(onResult)
        }
    }
}

private const val KEY_RESULTS = "productListResults"
private const val RECORD_SIZE = 3
private const val SHOW = "show"
private const val SHOW_ALL_CODES = "showCategory"
private const val RENAMED = "renamed"
private const val DELETED = "deleted"
private const val SAVED = "saved"
private const val ADDED = "added"
private const val GONE = "gone"

/** Three strings per result (kind and two values), because a saved state holds only simple types. */
private fun ProductListResult.encode(): List<String> = when (this) {
    is ProductListResult.ShowOnList -> when (code) {
        null -> listOf(SHOW_ALL_CODES, category, "")
        else -> listOf(SHOW, category, code)
    }

    is ProductListResult.CategoryRenamed -> listOf(RENAMED, oldName, newName)

    is ProductListResult.CategoryDeleted -> listOf(DELETED, name, "")

    is ProductListResult.ProductSaved -> listOf(SAVED, if (isNew) ADDED else "", "")

    ProductListResult.EditedProductGone -> listOf(GONE, "", "")
}

private fun decode(encoded: List<String>): List<ProductListResult> {
    val records = encoded.chunked(RECORD_SIZE)
    return records.mapNotNull { (kind, a, b) ->
        when (kind) {
            SHOW -> ProductListResult.ShowOnList(category = a, code = b)
            SHOW_ALL_CODES -> ProductListResult.ShowOnList(category = a, code = null)
            RENAMED -> ProductListResult.CategoryRenamed(oldName = a, newName = b)
            DELETED -> ProductListResult.CategoryDeleted(name = a)
            SAVED -> ProductListResult.ProductSaved(isNew = a == ADDED)
            GONE -> ProductListResult.EditedProductGone
            else -> null
        }
    }
}
