package com.shopkeeper.ui.screens

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.CategoriesUiState
import com.shopkeeper.ui.viewmodel.CategoryDialog
import com.shopkeeper.ui.viewmodel.CategoryGroups

// Previews of CategoriesScreen (ADR-0007 part 1). The screenshot tests render similar states.

private val previewProducts = listOf(
    Product(
        id = "1",
        code = "101",
        name = "Miniket Rice 5kg",
        category = "Groceries",
        purchasePriceMinor = 36000L,
        salesPriceMinor = 42000L,
        quantity = 25
    ),
    Product(
        id = "2",
        code = "102",
        name = "Soybean Oil 1L",
        category = "Groceries",
        purchasePriceMinor = 17500L,
        salesPriceMinor = 19500L,
        quantity = 40
    ),
    Product(
        id = "3",
        code = "103",
        name = "LED Bulb 15W",
        category = "Electronics",
        purchasePriceMinor = 12000L,
        salesPriceMinor = 16000L,
        quantity = 50
    )
)

private val previewState = CategoriesUiState(
    isLoaded = true,
    groups = CategoryGroups.build(previewProducts, setOf("Mobile")),
    productCount = previewProducts.size,
    currencySymbol = "৳"
)

@Preview(name = "Categories")
@Composable
private fun CategoriesScreenPreview() {
    ShopKeeperTheme { CategoriesScreen(state = previewState, onAction = {}, onBack = {}) }
}

@Preview(name = "Categories, dark, on a tablet", uiMode = Configuration.UI_MODE_NIGHT_YES, widthDp = 900)
@Composable
private fun CategoriesScreenTabletPreview() {
    ShopKeeperTheme(darkTheme = true) { CategoriesScreen(state = previewState, onAction = {}, onBack = null) }
}

@Preview(name = "Rename that merges")
@Composable
private fun CategoriesScreenRenamePreview() {
    ShopKeeperTheme {
        CategoriesScreen(
            state = previewState.copy(
                dialog = CategoryDialog.Rename(
                    oldName = "Mobile",
                    input = "Electronics",
                    error = null,
                    mergesInto = true
                )
            ),
            onAction = {},
            onBack = {}
        )
    }
}
