package com.shopkeeper.ui.screenshot

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.navigation.Destination
import com.shopkeeper.ui.navigation.ShopNavigationSuite
import com.shopkeeper.ui.screens.CategoriesScreen
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.CategoriesUiState
import com.shopkeeper.ui.viewmodel.CategoryDialog
import com.shopkeeper.ui.viewmodel.CategoryGroups
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ScreensScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleProducts = listOf(
        Product(
            id = "1",
            code = "101",
            name = "Organic Green Tea (500g)",
            category = "Beverages",
            purchasePriceMinor = 12000L,
            salesPriceMinor = 18000L,
            quantity = 45,
            unit = "pcs"
        ),
        Product(
            id = "2",
            code = "102",
            name = "Ceramic Coffee Mug",
            category = "Kitchen",
            purchasePriceMinor = 5000L,
            salesPriceMinor = 7500L,
            quantity = 3,
            unit = "pcs"
        ),
        Product(
            id = "3",
            code = "103",
            name = "Wireless Optical Mouse",
            category = "Electronics",
            purchasePriceMinor = 25000L,
            salesPriceMinor = 22000L,
            quantity = 0,
            unit = "pcs"
        )
    )

    private val sampleCategories = listOf("All", "Beverages", "Kitchen", "Electronics")

    @Test
    fun categoryScreen_populated_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(sampleProducts, sampleCategories),
                        productCount = sampleProducts.size,
                        currencySymbol = "$"
                    ),
                    onAction = {}
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun categoryScreen_populated_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(sampleProducts, sampleCategories),
                        productCount = sampleProducts.size,
                        currencySymbol = "$"
                    ),
                    onAction = {}
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun categoryScreen_populated_bengali() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(sampleProducts, sampleCategories),
                        productCount = sampleProducts.size,
                        currencySymbol = "৳"
                    ),
                    onAction = {}
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "es-" + RobolectricDeviceQualifiers.Pixel7)
    fun categoryScreen_populated_spanish() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(sampleProducts, sampleCategories),
                        productCount = sampleProducts.size,
                        currencySymbol = "€"
                    ),
                    onAction = {}
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun categoryScreen_empty_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(emptyList(), listOf("All", "General")),
                        currencySymbol = "$"
                    ),
                    onAction = {}
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun categoryScreen_empty_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(emptyList(), listOf("All", "General")),
                        currencySymbol = "$"
                    ),
                    onAction = {}
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = DeviceQualifiers.TABLET)
    fun categoryScreen_expanded_tablet_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(sampleProducts, sampleCategories),
                        productCount = sampleProducts.size,
                        currencySymbol = "$"
                    ),
                    onAction = {}
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = DeviceQualifiers.FOLDABLE)
    fun categoryScreen_medium_foldable_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(sampleProducts, sampleCategories),
                        productCount = sampleProducts.size,
                        currencySymbol = "$"
                    ),
                    onAction = {}
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    /** The shop's navigation around a section: a rail on a tablet, a bottom bar on a phone (P2-15). */
    private fun captureNavigation() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopNavigationSuite(
                    currentDestination = Destination.Categories,
                    syncStatus = SyncStatus.Success(),
                    onNavigate = {},
                    onRefreshSync = {}
                ) {
                    CategoriesScreen(
                        state = CategoriesUiState(
                            isLoaded = true,
                            groups = CategoryGroups.build(sampleProducts, sampleCategories),
                            productCount = sampleProducts.size,
                            currencySymbol = "$"
                        ),
                        onAction = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = DeviceQualifiers.TABLET)
    fun shopNavigation_tablet_light() = captureNavigation()

    @Test
    fun shopNavigation_phone_light() = captureNavigation()

    private fun captureCategoriesDialog(dialog: CategoryDialog) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(sampleProducts, sampleCategories),
                        productCount = sampleProducts.size,
                        currencySymbol = "$",
                        dialog = dialog
                    ),
                    onAction = {}
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun categoryScreen_renameMergeDialog_light() = captureCategoriesDialog(
        CategoryDialog.Rename(oldName = "Kitchen", input = "Beverages", error = null, mergesInto = true)
    )

    @Test
    fun categoryScreen_deleteDialog_light() = captureCategoriesDialog(
        CategoryDialog.Delete(
            name = "Kitchen",
            productCount = 1,
            targets = persistentListOf("General", "Beverages", "Electronics"),
            target = "General"
        )
    )

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun categoryScreen_deleteDialog_bengali() = captureCategoriesDialog(
        CategoryDialog.Delete(
            name = "Kitchen",
            productCount = 1,
            targets = persistentListOf("General", "Beverages", "Electronics"),
            target = "General"
        )
    )

    // Two more Beverages, so an open category shows several rows, a divider between each and the footer.
    private val openCategoryProducts = sampleProducts + listOf(
        Product(
            id = "4",
            code = "104",
            name = "Sparkling Water (1L)",
            category = "Beverages",
            purchasePriceMinor = 6000L,
            salesPriceMinor = 9000L,
            quantity = 24,
            unit = "pcs"
        ),
        Product(
            id = "5",
            code = "105",
            name = "Instant Coffee (200g)",
            category = "Beverages",
            purchasePriceMinor = 30000L,
            salesPriceMinor = 38000L,
            quantity = 7,
            unit = "pcs"
        )
    )

    @Test
    fun categoryScreen_categoryOpen_light() = captureOpenCategory(darkTheme = false)

    @Test
    fun categoryScreen_categoryOpen_dark() = captureOpenCategory(darkTheme = true)

    @Test
    @Config(qualifiers = DeviceQualifiers.TABLET)
    fun categoryScreen_categoryOpen_tablet_light() = captureOpenCategory(darkTheme = false)

    // A wholesaler's prices on a small phone: every total and price shows all its digits (U-27).
    private val wholesaleProducts = openCategoryProducts.map {
        it.copy(purchasePriceMinor = it.purchasePriceMinor * 113 + 27, salesPriceMinor = it.salesPriceMinor * 113 + 53)
    }

    @Test
    @Config(qualifiers = "bn-" + DeviceQualifiers.SMALL_PHONE)
    fun categoryScreen_largeTotals_bengali() {
        captureOpenCategory(darkTheme = false, products = wholesaleProducts, currencySymbol = "৳")
    }

    @Test
    @Config(qualifiers = DeviceQualifiers.SMALL_PHONE, fontScale = 2.0f)
    fun categoryScreen_largeTotals_fontScale2() = captureOpenCategory(darkTheme = false, products = wholesaleProducts)

    /** Opens the Beverages card, as a tap on its header does, and captures the screen once it settles. */
    private fun captureOpenCategory(
        darkTheme: Boolean,
        products: List<Product> = openCategoryProducts,
        currencySymbol: String = "$"
    ) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = darkTheme) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(products, sampleCategories),
                        productCount = products.size,
                        currencySymbol = currencySymbol
                    ),
                    onAction = {}
                )
            }
        }
        // Tap the name itself: the merged header row's centre could land on its edit or delete button.
        composeTestRule.onNodeWithText("Beverages", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        // A golden of a closed card must never be recorded by mistake.
        composeTestRule.onNodeWithText("Sparkling Water (1L)").assertExists()
        composeTestRule.onRoot().captureScreenshot()
    }
}
