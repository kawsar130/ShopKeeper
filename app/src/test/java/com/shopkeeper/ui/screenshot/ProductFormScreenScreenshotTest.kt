package com.shopkeeper.ui.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.shopkeeper.R
import com.shopkeeper.ui.screens.ProductFormScreen
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.ProductDraft
import com.shopkeeper.ui.viewmodel.ProductField
import com.shopkeeper.ui.viewmodel.ProductFormUiState
import com.shopkeeper.ui.viewmodel.ProfitPreview
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The stateless product form with fixed states (ADR-0007 part 10), centred as its dialog window
 * draws it. The screen is a Pixel 7 made taller ([TALL_PHONE]): on a real one the form scrolls, and
 * the golden should show every field, the profit line and the buttons.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = ProductFormScreenScreenshotTest.TALL_PHONE)
class ProductFormScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val categories = persistentListOf("All", "Electrical", "General", "Groceries")
    private val counts = persistentMapOf("Electrical" to 4, "General" to 2, "Groceries" to 9)

    private val newProduct = ProductFormUiState(
        draft = ProductDraft(),
        currencySymbol = "৳",
        categories = categories,
        categoryCounts = counts,
        nextCode = "1008"
    )

    /** Buying Price 200, Selling Price 150: a loss of 50, markup -25%. */
    private val editAtLoss = newProduct.copy(
        isEditing = true,
        draft = ProductDraft(
            name = "ABS Capacitor",
            code = "400MFD",
            category = "Electrical",
            buyingPriceText = "200",
            sellingPriceText = "150",
            quantityText = "15",
            isLowStockAlertOn = true
        ),
        profit = ProfitPreview(profitMinor = -5_000L, markupPercent = -25.0)
    )

    /** Buying Price 360, Selling Price 420.50: a profit of 60.50, markup 16.8%. */
    private val editWithProfit = newProduct.copy(
        isEditing = true,
        draft = ProductDraft(
            name = "Miniket Rice 5kg",
            code = "101",
            category = "Groceries",
            buyingPriceText = "360",
            sellingPriceText = "420.50",
            quantityText = "25",
            unit = "kg",
            isLowStockAlertOn = true,
            lowStockThreshold = 5
        ),
        profit = ProfitPreview(profitMinor = 6_050L, markupPercent = 6_050.0 / 36_000.0 * 100.0)
    )

    private val saveRefused = newProduct.copy(
        draft = ProductDraft(name = " ", buyingPriceText = "-5", sellingPriceText = "abc", quantityText = "1.5"),
        fieldErrors = persistentMapOf(
            ProductField.Name to UiText.StringResource(R.string.name_required_error),
            ProductField.BuyingPrice to UiText.StringResource(R.string.price_negative_error),
            ProductField.SellingPrice to UiText.StringResource(R.string.invalid_price_error),
            ProductField.Quantity to UiText.StringResource(R.string.quantity_invalid_error)
        ),
        formError = UiText.StringResource(R.string.form_fix_errors_message),
        profit = ProfitPreview(profitMinor = 500L, markupPercent = 0.0)
    )

    private val codeTaken = UiText.StringResource(R.string.error_product_code_taken, "101")
    private val codeTakenOnSave = newProduct.copy(
        draft = ProductDraft(
            name = "Chinigura Rice 1kg",
            code = "101",
            category = "Groceries",
            sellingPriceText = "160"
        ),
        fieldErrors = persistentMapOf(ProductField.Code to codeTaken),
        formError = codeTaken,
        profit = ProfitPreview(profitMinor = 16_000L, markupPercent = 100.0)
    )

    private fun capture(state: ProductFormUiState, darkTheme: Boolean = false) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = darkTheme) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ProductFormScreen(state = state, onAction = {}, onClose = {})
                    }
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun productForm_new_light() = capture(newProduct)

    /** The red loss warning instead of the profit line. */
    @Test
    fun productForm_editAtLoss_dark() = capture(editAtLoss, darkTheme = true)

    /** A refused save: the banner and an error under each wrong field. */
    @Test
    fun productForm_saveRefused_light() = capture(saveRefused)

    /** The repository refused the code: the same message on the code field and in the banner. */
    @Test
    fun productForm_codeTaken_light() = capture(codeTakenOnSave)

    @Test
    @Config(qualifiers = "bn-$TALL_PHONE")
    fun productForm_edit_bengali() = capture(editWithProfit)

    @Test
    @Config(qualifiers = "es-$TALL_PHONE")
    fun productForm_edit_spanish() = capture(editWithProfit)

    /** The largest system font size (200%): no field, label or button may clip (P2-12). */
    @Test
    @Config(qualifiers = FONT_SCALE_PHONE, fontScale = 2.0f)
    fun productForm_edit_fontScale2() = capture(editWithProfit)

    companion object {
        /** A Pixel 7's width and density, tall enough for the whole form. */
        const val TALL_PHONE =
            "w411dp-h1280dp-normal-long-notround-port-420dpi-finger-keyshidden-nokeys-navhidden-nonav"

        /** Tall enough for the whole form at 200% text; mdpi keeps the image small. */
        const val FONT_SCALE_PHONE =
            "w411dp-h2200dp-normal-long-notround-port-mdpi-finger-keyshidden-nokeys-navhidden-nonav"
    }
}
