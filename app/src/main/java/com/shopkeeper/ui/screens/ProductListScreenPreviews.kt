package com.shopkeeper.ui.screens

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.InventoryStats
import com.shopkeeper.ui.viewmodel.ProductListUiState
import kotlinx.collections.immutable.persistentListOf

// Previews of ProductListScreen (ADR-0007 part 1). The screenshot tests render the same states.

private val previewProducts = persistentListOf(
    Product(
        id = "1",
        code = "101",
        name = "Miniket Rice 5kg",
        category = "Groceries",
        purchasePriceMinor = 36_000L,
        salesPriceMinor = 42_000L,
        quantity = 25,
        lowStockThreshold = 5
    ),
    Product(
        id = "2",
        code = "102",
        name = "LED Bulb 15W",
        category = "Electronics",
        purchasePriceMinor = 12_000L,
        salesPriceMinor = 16_000L,
        quantity = 3,
        lowStockThreshold = 5
    )
)

@Preview(name = "Products")
@Composable
private fun ProductListScreenPopulatedPreview() {
    ShopKeeperTheme {
        ProductListScreen(
            state = ProductListUiState(
                isLoading = false,
                products = previewProducts,
                stats = InventoryStats(totalCount = 2, lowStockCount = 1),
                categories = persistentListOf("All", "Electronics", "Groceries"),
                currencySymbol = "৳"
            ),
            onAction = {},
            onOpenForm = {},
            onOpenCategories = {},
            onOpenSettings = {}
        )
    }
}

@Preview(name = "Empty shop", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ProductListScreenEmptyPreview() {
    ShopKeeperTheme(darkTheme = true) {
        ProductListScreen(
            state = ProductListUiState(isLoading = false),
            onAction = {},
            onOpenForm = {},
            onOpenCategories = {},
            onOpenSettings = {}
        )
    }
}

@Preview(name = "First download")
@Composable
private fun ProductListScreenDownloadingPreview() {
    ShopKeeperTheme {
        ProductListScreen(
            state = ProductListUiState(isLoading = false, syncStatus = SyncStatus.Syncing, isDownloading = true),
            onAction = {},
            onOpenForm = {},
            onOpenCategories = {},
            onOpenSettings = {}
        )
    }
}
