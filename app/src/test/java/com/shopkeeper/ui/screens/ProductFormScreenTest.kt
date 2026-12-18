package com.shopkeeper.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.ProductDraft
import com.shopkeeper.ui.viewmodel.ProductField
import com.shopkeeper.ui.viewmodel.ProductFormAction
import com.shopkeeper.ui.viewmodel.ProductFormUiState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the product form lets the user type and tap, which its screenshots cannot show (P2-18). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ProductFormScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val actions = mutableListOf<ProductFormAction>()
    private var closes = 0

    private val newProduct = ProductFormUiState(
        draft = ProductDraft(),
        currencySymbol = "৳",
        categories = persistentListOf("All", "General", "Groceries"),
        categoryCounts = persistentMapOf("General" to 2, "Groceries" to 9),
        nextCode = "1008"
    )

    private val editedRice = newProduct.copy(
        isEditing = true,
        draft = ProductDraft(
            name = "Miniket Rice 5kg",
            code = "101",
            category = "Groceries",
            buyingPriceText = "360",
            sellingPriceText = "420.50",
            quantityText = "25",
            unit = "kg"
        )
    )

    private fun string(id: Int, vararg args: Any): String {
        return ApplicationProvider.getApplicationContext<Context>().getString(id, *args)
    }

    private fun show(state: ProductFormUiState) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ProductFormScreen(state = state, onAction = { actions += it }, onClose = { closes++ })
            }
        }
    }

    /** The text field TalkBack names [labelId]; the visible label above it is hidden from TalkBack. */
    private fun field(labelId: Int) = composeTestRule.onNode(
        hasSetTextAction() and hasContentDescription(string(labelId))
    )

    @Test
    fun `a refused save shows the banner and the error under each wrong field`() {
        show(
            newProduct.copy(
                draft = ProductDraft(name = " ", buyingPriceText = "-5", sellingPriceText = "abc", quantityText = "x"),
                fieldErrors = persistentMapOf(
                    ProductField.Name to UiText.StringResource(R.string.name_required_error),
                    ProductField.BuyingPrice to UiText.StringResource(R.string.price_negative_error),
                    ProductField.SellingPrice to UiText.StringResource(R.string.invalid_price_error),
                    ProductField.Quantity to UiText.StringResource(R.string.quantity_invalid_error)
                ),
                formError = UiText.StringResource(R.string.form_fix_errors_message)
            )
        )

        listOf(
            R.string.form_fix_errors_message,
            R.string.name_required_error,
            R.string.price_negative_error,
            R.string.invalid_price_error,
            R.string.quantity_invalid_error
        ).forEach { composeTestRule.onNodeWithText(string(it)).performScrollTo().assertIsDisplayed() }
    }

    @Test
    fun `a code the shop already uses is shown on the code field and in the banner`() {
        val codeTaken = UiText.StringResource(R.string.error_product_code_taken, "101")
        show(
            newProduct.copy(
                draft = ProductDraft(name = "Chinigura Rice 1kg", code = "101", sellingPriceText = "160"),
                fieldErrors = persistentMapOf(ProductField.Code to codeTaken),
                formError = codeTaken
            )
        )

        composeTestRule.onAllNodesWithText(string(R.string.error_product_code_taken, "101")).assertCountEquals(2)
    }

    @Test
    fun `without errors, no error message is shown`() {
        show(editedRice)

        composeTestRule.onNodeWithText(string(R.string.form_fix_errors_message)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.name_required_error)).assertDoesNotExist()
    }

    @Test
    fun `typing the name sends it`() {
        show(newProduct)

        field(R.string.product_name_label).performTextInput("Tea")

        assertEquals(listOf<ProductFormAction>(ProductFormAction.NameChanged("Tea")), actions)
    }

    @Test
    fun `typing a code sends it`() {
        show(newProduct)

        composeTestRule.onNodeWithText(string(R.string.action_add_spec)).performClick()
        field(R.string.spec_code_label).performTextInput("400MFD")

        assertEquals(listOf<ProductFormAction>(ProductFormAction.CodeChanged("400MFD")), actions)
    }

    // One field per test: with a fixed state the typed text never comes back as the field's value, so
    // moving to a second field makes the first one report its value again.
    @Test
    fun `typing a Buying Price sends it`() {
        show(newProduct)

        field(R.string.buying_price_optional_label).performScrollTo().performTextInput("360")

        assertEquals(listOf<ProductFormAction>(ProductFormAction.BuyingPriceChanged("360")), actions)
    }

    @Test
    fun `typing a Selling Price sends it`() {
        show(newProduct)

        field(R.string.selling_price_label).performScrollTo().performTextInput("420.50")

        assertEquals(listOf<ProductFormAction>(ProductFormAction.SellingPriceChanged("420.50")), actions)
    }

    @Test
    fun `the quantity field keeps only the digits typed`() {
        show(editedRice)

        field(R.string.quantity_label).performScrollTo().performTextReplacement("1x2")

        assertEquals(listOf<ProductFormAction>(ProductFormAction.QuantityChanged("12")), actions)
    }

    @Test
    fun `the plus stepper adds one to the quantity`() {
        show(editedRice)

        composeTestRule.onNodeWithContentDescription(string(R.string.quantity_stepper_increase))
            .performScrollTo()
            .performClick()

        assertEquals(listOf<ProductFormAction>(ProductFormAction.QuantityChanged("26")), actions)
    }

    @Test
    fun `tapping a unit selects it`() {
        show(newProduct)

        composeTestRule.onNodeWithText(string(R.string.unit_kg)).performScrollTo().performClick()

        assertEquals(listOf<ProductFormAction>(ProductFormAction.UnitSelected("kg")), actions)
    }

    @Test
    fun `the low-stock switch turns the alert on`() {
        show(newProduct)

        composeTestRule.onNode(hasText(string(R.string.low_stock_alert_title)) and isToggleable())
            .performScrollTo()
            .performClick()

        assertEquals(listOf<ProductFormAction>(ProductFormAction.LowStockAlertSwitched(true)), actions)
    }

    @Test
    fun `Scan barcode sends its action`() {
        show(newProduct)

        composeTestRule.onNodeWithText(string(R.string.action_scan_barcode)).performClick()

        assertEquals(listOf<ProductFormAction>(ProductFormAction.ScanBarcodeClicked), actions)
    }

    @Test
    fun `Add on a new product sends the save action`() {
        show(newProduct)

        composeTestRule.onNodeWithText(string(R.string.action_add)).performScrollTo().performClick()

        assertEquals(listOf<ProductFormAction>(ProductFormAction.SaveClicked), actions)
        assertEquals(0, closes)
    }

    @Test
    fun `Save on an edited product sends the save action`() {
        show(editedRice)

        composeTestRule.onNodeWithText(string(R.string.action_save)).performScrollTo().performClick()

        assertEquals(listOf<ProductFormAction>(ProductFormAction.SaveClicked), actions)
    }

    @Test
    fun `while saving, neither Save nor Cancel can be tapped`() {
        show(editedRice.copy(isSaving = true))

        composeTestRule.onNodeWithTag("product_form_save").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithText(string(R.string.action_cancel)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `Cancel closes the form without an action`() {
        show(editedRice)

        composeTestRule.onNodeWithText(string(R.string.action_cancel)).performScrollTo().performClick()

        assertEquals(1, closes)
        assertEquals(emptyList<ProductFormAction>(), actions)
    }

    @Test
    fun `the close button closes the form without an action`() {
        show(editedRice)

        composeTestRule.onNodeWithContentDescription(string(R.string.action_close)).performClick()

        assertEquals(1, closes)
        assertEquals(emptyList<ProductFormAction>(), actions)
    }

    @Test
    fun `while the product loads, no field or button is shown`() {
        show(newProduct.copy(isEditing = true, isLoading = true))

        field(R.string.product_name_label).assertDoesNotExist()
        composeTestRule.onNodeWithTag("product_form_save").assertDoesNotExist()
    }
}
