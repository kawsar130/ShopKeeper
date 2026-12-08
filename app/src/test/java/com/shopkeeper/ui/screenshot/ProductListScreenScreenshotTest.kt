package com.shopkeeper.ui.screenshot

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.screens.ProductListScreen
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.InventoryStats
import com.shopkeeper.ui.viewmodel.ProductFormState
import com.shopkeeper.ui.viewmodel.ProductListUiState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The stateless product list with fixed states (ADR-0007 part 10). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ProductListScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val rice = Product(
        id = "1",
        code = "101",
        name = "Miniket Rice 5kg",
        category = "Groceries",
        purchasePriceMinor = 36_000L,
        salesPriceMinor = 42_000L,
        quantity = 25,
        lowStockThreshold = 5
    )
    private val oil = Product(
        id = "2",
        code = "102",
        name = "Soybean Cooking Oil 1L",
        category = "Groceries",
        purchasePriceMinor = 17_500L,
        salesPriceMinor = 19_500L,
        quantity = 3,
        unit = "L",
        lowStockThreshold = 5
    )
    private val cord = Product(
        id = "3",
        code = "#1003",
        name = "Heavy Duty Extension Cord 3M with Surge Protection",
        category = "Electronics",
        purchasePriceMinor = 28_000L,
        salesPriceMinor = 35_000L,
        quantity = 0
    )

    private val populated = ProductListUiState(
        isLoading = false,
        products = persistentListOf(rice, oil, cord),
        stats = InventoryStats(
            totalCount = 3,
            lowStockCount = 1,
            totalPurchaseValueMinor = 952_500L,
            totalSalesValueMinor = 1_108_500L
        ),
        categories = persistentListOf("All", "Electronics", "Groceries"),
        currencySymbol = "৳",
        syncStatus = SyncStatus.Success(timestamp = 0L),
        categoryCounts = persistentMapOf("Groceries" to 2, "Electronics" to 1),
        nextProductNumber = 1004
    )

    private val emptyShop = ProductListUiState(isLoading = false, currencySymbol = "৳")

    private fun capture(state: ProductListUiState, darkTheme: Boolean = false) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = darkTheme) {
                ProductListScreen(state = state, onAction = {}, onOpenCategories = {}, onOpenSettings = {})
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun productList_populated_light() = capture(populated)

    @Test
    fun productList_populated_dark() = capture(populated, darkTheme = true)

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun productList_populated_bengali() = capture(populated)

    @Test
    @Config(qualifiers = "es-" + RobolectricDeviceQualifiers.Pixel7)
    fun productList_populated_spanish() = capture(populated)

    /** Three of four columns filled, and no sync, Categories or Settings buttons: the side rail has them. */
    @Test
    @Config(qualifiers = DeviceQualifiers.TABLET)
    fun productList_populated_tablet() = capture(populated)

    @Test
    fun productList_emptyShop_light() = capture(emptyShop)

    @Test
    fun productList_noSearchResults_light() = capture(
        populated.copy(products = persistentListOf(), searchQuery = "tea", selectedCategory = "Groceries")
    )

    @Test
    fun productList_loading_light() = capture(ProductListUiState())

    /** A new shop's first download: progress, not the "add a product" invitation. */
    @Test
    fun productList_downloading_light() = capture(emptyShop.copy(syncStatus = SyncStatus.Syncing, isDownloading = true))

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun productList_downloading_bengali() = capture(emptyShop.copy(syncStatus = SyncStatus.Syncing, isDownloading = true))

    @Test
    fun productList_deleteDialog_light() = capture(populated.copy(pendingDelete = oil))

    @Test
    fun productList_formSaveError_light() = capture(
        populated.copy(
            form = ProductFormState(
                product = rice,
                error = UiText.StringResource(R.string.error_product_code_taken, "101")
            )
        )
    )
}
