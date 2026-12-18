package com.shopkeeper.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.InventoryStats
import com.shopkeeper.ui.viewmodel.ProductListAction
import com.shopkeeper.ui.viewmodel.ProductListUiState
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the product list lets the user type and tap, which its screenshots cannot show (P2-18). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ProductListScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val actions = mutableListOf<ProductListAction>()
    private val openedForms = mutableListOf<String?>()
    private var categoriesOpened = 0
    private var settingsOpened = 0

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

    private val populated = ProductListUiState(
        isLoading = false,
        products = persistentListOf(rice, oil),
        stats = InventoryStats(totalCount = 2, lowStockCount = 1),
        categories = persistentListOf("All", "Groceries"),
        currencySymbol = "৳",
        syncStatus = SyncStatus.Success(timestamp = 0L)
    )

    private fun string(id: Int, vararg args: Any): String {
        return ApplicationProvider.getApplicationContext<Context>().getString(id, *args)
    }

    private fun show(state: ProductListUiState) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ProductListScreen(
                    state = state,
                    onAction = { actions += it },
                    onOpenForm = { openedForms += it },
                    onOpenCategories = { categoriesOpened++ },
                    onOpenSettings = { settingsOpened++ }
                )
            }
        }
    }

    /** Scrolls the grid to [product]'s card, then returns its button described by [descriptionId]. */
    private fun cardButton(product: Product, descriptionId: Int) = run {
        val description = string(descriptionId, product.name)
        composeTestRule.onNodeWithTag("product_list").performScrollToNode(hasContentDescription(description))
        composeTestRule.onNodeWithContentDescription(description)
    }

    @Test
    fun `typing in the search field sends what was typed`() {
        show(populated)

        composeTestRule.onNodeWithTag("search_field").performTextInput("oil")

        assertEquals(listOf<ProductListAction>(ProductListAction.SearchChanged("oil")), actions)
    }

    @Test
    fun `the clear button empties the search`() {
        show(populated.copy(searchQuery = "oil", products = persistentListOf(oil)))

        composeTestRule.onNodeWithContentDescription(string(R.string.action_clear_search)).performClick()

        assertEquals(listOf<ProductListAction>(ProductListAction.SearchChanged("")), actions)
    }

    @Test
    fun `a product's edit button opens the form on that product`() {
        show(populated)

        cardButton(oil, R.string.action_edit_product_named).performClick()

        assertEquals(listOf<String?>(oil.id), openedForms)
        assertEquals(emptyList<ProductListAction>(), actions)
    }

    @Test
    fun `the add button opens an empty form`() {
        show(populated)

        composeTestRule.onNodeWithContentDescription(string(R.string.products_add_product)).performClick()

        assertEquals(listOf<String?>(null), openedForms)
        assertEquals(emptyList<ProductListAction>(), actions)
    }

    @Test
    fun `in an empty shop, the empty state's add button opens an empty form`() {
        show(ProductListUiState(isLoading = false))

        composeTestRule.onNodeWithText(string(R.string.products_add_product)).performClick()

        assertEquals(listOf<String?>(null), openedForms)
        assertEquals(emptyList<ProductListAction>(), actions)
    }

    @Test
    fun `when nothing matches, Clear filters sends its action`() {
        show(populated.copy(products = persistentListOf(), searchQuery = "tea"))

        composeTestRule.onNodeWithText(string(R.string.search_clear_filters)).performClick()

        assertEquals(listOf<ProductListAction>(ProductListAction.ClearFilters), actions)
    }

    @Test
    fun `a product's delete button asks to delete that product`() {
        show(populated)

        cardButton(oil, R.string.action_delete_product_named).performClick()

        assertEquals(listOf<ProductListAction>(ProductListAction.DeleteClicked(oil)), actions)
        assertEquals(emptyList<String?>(), openedForms)
    }

    @Test
    fun `the delete dialog names the product and Delete confirms it`() {
        show(populated.copy(pendingDelete = oil))

        composeTestRule.onNodeWithText(string(R.string.product_delete_confirm, oil.name)).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.action_delete)).performClick()

        assertEquals(listOf<ProductListAction>(ProductListAction.DeleteConfirmed), actions)
    }

    @Test
    fun `Cancel in the delete dialog dismisses it without deleting`() {
        show(populated.copy(pendingDelete = oil))

        composeTestRule.onNodeWithText(string(R.string.action_cancel)).performClick()

        assertEquals(listOf<ProductListAction>(ProductListAction.DeleteDismissed), actions)
    }

    @Test
    fun `without a pending delete, no delete dialog is shown`() {
        show(populated)

        composeTestRule.onNodeWithText(string(R.string.product_delete_title)).assertDoesNotExist()
    }

    @Test
    fun `the Categories and Settings buttons open those screens`() {
        show(populated)

        composeTestRule.onNodeWithContentDescription(string(R.string.products_view_categories)).performClick()
        composeTestRule.onNodeWithContentDescription(string(R.string.products_settings)).performClick()

        assertEquals(1, categoriesOpened)
        assertEquals(1, settingsOpened)
        assertEquals(emptyList<ProductListAction>(), actions)
    }
}
