package com.shopkeeper.ui.screenshot

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.navigation.AdaptiveNavigationShell
import com.shopkeeper.ui.navigation.Destination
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
                    onAction = {},
                    onBack = {}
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
                    onAction = {},
                    onBack = {}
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
                    onAction = {},
                    onBack = {}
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
                    onAction = {},
                    onBack = {}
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
                    onAction = {},
                    onBack = {}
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
                    onAction = {},
                    onBack = {}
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
                    onAction = {},
                    // The tablet rail is the way back, so the app shows no back arrow (MainActivity).
                    onBack = null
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
                    onAction = {},
                    // The tablet rail is the way back, so the app shows no back arrow (MainActivity).
                    onBack = null
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = DeviceQualifiers.TABLET)
    fun adaptiveNavigationShell_tablet_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                AdaptiveNavigationShell(
                    currentDestination = Destination.Categories,
                    syncStatus = SyncStatus.Success(),
                    onNavigateToProducts = {},
                    onNavigateToCategories = {},
                    onNavigateToSettings = {},
                    onRefreshSync = {}
                ) {
                    CategoriesScreen(
                        state = CategoriesUiState(
                            isLoaded = true,
                            groups = CategoryGroups.build(sampleProducts, sampleCategories),
                            productCount = sampleProducts.size,
                            currencySymbol = "$"
                        ),
                        onAction = {},
                        // The tablet rail is the way back, so the app shows no back arrow (MainActivity).
                        onBack = null
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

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
                    onAction = {},
                    onBack = {}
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
}
