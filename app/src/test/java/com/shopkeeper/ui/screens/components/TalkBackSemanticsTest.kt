package com.shopkeeper.ui.screens.components

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.IconButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.screens.CategoriesScreen
import com.shopkeeper.ui.screens.DeleteAccountDialogContent
import com.shopkeeper.ui.screens.LanguageDialog
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.AppLanguage
import com.shopkeeper.ui.viewmodel.CategoriesUiState
import com.shopkeeper.ui.viewmodel.CategoryGroups
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What TalkBack reads and can do on the shared components, which their screenshots cannot show (P2-14). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TalkBackSemanticsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val capacitor = Product(
        id = "1",
        code = "400MFD",
        name = "ABS Motor Capacitor",
        category = "Electrical",
        purchasePriceMinor = 12000L,
        salesPriceMinor = 18000L,
        quantity = 45,
        unit = "pcs",
        lowStockThreshold = 10
    )

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private val isHiddenFromTalkBack = SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility)

    @Test
    fun `the product card's Edit and Delete buttons name the product`() {
        val edited = mutableListOf<Product>()
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ProductCard(
                    product = capacitor,
                    currencySymbol = "$",
                    onEditClick = { edited += it },
                    onDeleteClick = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Edit ABS Motor Capacitor").assertHasClickAction().performClick()
        composeTestRule.onNodeWithContentDescription("Delete ABS Motor Capacitor").assertHasClickAction()
        assertEquals(listOf(capacitor), edited)
    }

    @Test
    fun `a text field is read with its label, and the label is not a separate stop`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopTextField(value = "Capacitor", onValueChange = {}, label = "Product Name")
            }
        }

        composeTestRule.onNode(hasSetTextAction()).assert(hasContentDescription("Product Name"))
        composeTestRule.onNodeWithText("Product Name", useUnmergedTree = true).assert(isHiddenFromTalkBack)
    }

    @Test
    fun `a text field without a label gets no description`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) { ShopTextField(value = "", onValueChange = {}, placeholder = "Search") }
        }

        val description = composeTestRule.onNode(hasSetTextAction()).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.ContentDescription)
        assertEquals(null, description)
    }

    @Test
    fun `the quantity field is read as the stock quantity`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                QuantityUnitRow(quantityStr = "12", onQuantityChange = {}, selectedUnit = "pcs", onUnitSelected = {})
            }
        }

        composeTestRule.onNode(hasSetTextAction()).assert(hasContentDescription("Stock Quantity"))
        composeTestRule.onNodeWithText("Stock Quantity *", useUnmergedTree = true).assert(isHiddenFromTalkBack)
    }

    @Test
    fun `the sync indicator is a polite live region that says what it is doing`() {
        var status: SyncStatus by mutableStateOf(SyncStatus.Syncing)
        composeTestRule.setContent {
            // Inside an IconButton, as on the product list and the navigation rail.
            ShopKeeperTheme(darkTheme = false) { IconButton(onClick = {}) { SyncStatusIndicator(status = status) } }
        }
        val announcedButton = hasClickAction() and
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

        // The button TalkBack stops on carries both the description and the live region.
        composeTestRule.onNode(announcedButton and hasContentDescription("Syncing")).assertExists()

        status = SyncStatus.Success()
        composeTestRule.onNode(announcedButton and hasContentDescription("Synced")).assertExists()
    }

    @Test
    fun `language rows are radio buttons, and only the current language is selected`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                LanguageDialog(currentLang = AppLanguage.ENGLISH, onChoose = {}, onDismiss = {})
            }
        }

        composeTestRule.onNode(hasRole(Role.RadioButton) and hasText("English")).assertIsSelected()
        composeTestRule.onAllNodes(hasRole(Role.RadioButton)).assertCountEquals(AppLanguage.entries.size)
        composeTestRule.onAllNodes(hasRole(Role.RadioButton) and isSelected()).assertCountEquals(1)
    }

    @Test
    fun `the category sheet's rows are radio buttons, and the chosen category is selected`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoryPickerBottomSheet(
                    selectedCategory = "Electrical",
                    availableCategories =
                        persistentListOf("General", "Electrical", "Groceries", "Hardware", "Stationery"),
                    onCategorySelected = {}
                )
            }
        }

        // "+ Add New" opens the sheet with every category.
        val addNew = ApplicationProvider.getApplicationContext<Context>().getString(R.string.category_add_new_chip)
        composeTestRule.onNodeWithText(addNew).performClick()

        composeTestRule.onNode(hasRole(Role.RadioButton) and hasText("Electrical")).assertIsSelected()
        composeTestRule.onNode(hasRole(Role.RadioButton) and hasText("Groceries")).assertIsNotSelected()
    }

    @Test
    fun `currency rows are radio buttons, and only the shop's currency is selected`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CurrencyPickerDialog(currentCurrency = "USD", onDismiss = {}, onSelectCurrency = {})
            }
        }

        composeTestRule.onNode(hasRole(Role.RadioButton) and hasText("(USD)", substring = true)).assertIsSelected()
        composeTestRule.onAllNodes(hasRole(Role.RadioButton) and isSelected()).assertCountEquals(1)
    }

    @Test
    fun `a confirmation dialog's title is read once, not again for its icon`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopConfirmationDialog(
                    onDismissRequest = {},
                    title = "Delete Kitchen?",
                    onConfirm = {},
                    icon = Icons.Default.DeleteOutline
                )
            }
        }

        composeTestRule.onAllNodes(hasText("Delete Kitchen?") or hasContentDescription("Delete Kitchen?"))
            .assertCountEquals(1)
    }

    @Test
    fun `a required field is read without its star`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopTextField(value = "", onValueChange = {}, label = "Product Name", required = true)
            }
        }

        // The mark is drawn ("Product Name *") but not read.
        composeTestRule.onNodeWithText("Product Name *", useUnmergedTree = true).assertExists()
        composeTestRule.onNode(hasSetTextAction()).assert(hasContentDescription("Product Name"))
    }

    @Test
    fun `the category header says whether it is open and what a tap does`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(listOf(capacitor), listOf("General", "Electrical")),
                        productCount = 1,
                        currencySymbol = "$"
                    ),
                    onAction = {}
                )
            }
        }
        fun header() = composeTestRule.onNode(hasRole(Role.Button) and hasText("Electrical"))
        fun clickLabel() = header().fetchSemanticsNode().config[SemanticsActions.OnClick].label

        header().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))
        assertEquals("Expand", clickLabel())

        header().performClick()

        header().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"))
        assertEquals("Collapse", clickLabel())
    }

    @Test
    fun `a category card's rename and delete buttons name the category`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(
                    state = CategoriesUiState(
                        isLoaded = true,
                        groups = CategoryGroups.build(listOf(capacitor), listOf("General", "Electrical")),
                        productCount = 1,
                        currencySymbol = "$"
                    ),
                    onAction = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Rename Electrical").assertExists()
        composeTestRule.onNodeWithContentDescription("Delete Electrical").assertExists()
        // "General" is built in: it can be neither renamed nor deleted, so it has no buttons.
        composeTestRule.onNodeWithContentDescription("Rename General").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Delete General").assertDoesNotExist()
    }

    @Test
    fun `the low-stock header is one switch that is read with its title`() {
        // The header row, not the Switch inside it, is the switch (U-23), so TalkBack reads the title with it.
        val switched = mutableListOf<Boolean>()
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                LowStockAlertRow(
                    enabled = false,
                    onEnabledChange = { switched += it },
                    threshold = 5,
                    onThresholdChange = {}
                )
            }
        }

        composeTestRule.onAllNodes(hasRole(Role.Switch)).assertCountEquals(1)
        val switch = composeTestRule.onNode(hasRole(Role.Switch))
        val title = ApplicationProvider.getApplicationContext<Context>().getString(R.string.low_stock_alert_title)
        switch.assert(hasText(title))
        switch.assertHeightIsAtLeast(48.dp)
        switch.assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
        switch.performClick()
        assertEquals(listOf(true), switched)
    }

    @Test
    fun `the low-stock steppers stay their own buttons next to the switch`() {
        // The switch merges its row; the threshold's - and + below it must not be swallowed into it.
        val thresholds = mutableListOf<Int>()
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                LowStockAlertRow(
                    enabled = true,
                    onEnabledChange = {},
                    threshold = 5,
                    onThresholdChange = { thresholds += it }
                )
            }
        }
        val context = ApplicationProvider.getApplicationContext<Context>()

        composeTestRule.onNodeWithContentDescription(context.getString(R.string.low_stock_decrease)).performClick()
        composeTestRule.onNodeWithContentDescription(context.getString(R.string.low_stock_increase)).performClick()

        assertEquals(listOf(4, 6), thresholds)
    }

    @Test
    fun `the delete-account acknowledgement is one checkbox row`() {
        // The row, not the box inside it, is the checkbox; the box draws the state and takes no taps.
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                DeleteAccountDialogContent(
                    isOwner = true,
                    isDeletingAccount = false,
                    onCancel = {},
                    onConfirmDelete = {}
                )
            }
        }

        val checkbox = composeTestRule.onNode(hasRole(Role.Checkbox))
        checkbox.assertHeightIsAtLeast(48.dp)
        checkbox.assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
        checkbox.performClick()
        checkbox.assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
    }
}
