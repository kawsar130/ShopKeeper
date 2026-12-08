package com.shopkeeper.ui.screens

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.ProductDraft
import com.shopkeeper.ui.viewmodel.ProductField
import com.shopkeeper.ui.viewmodel.ProductFormUiState
import com.shopkeeper.ui.viewmodel.ProfitPreview
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

// Previews of ProductFormScreen (ADR-0007 part 1). The screenshot tests render the same states.

private val previewCategories = persistentListOf("All", "Electrical", "General", "Groceries")

@Preview(name = "Add product", widthDp = 380, heightDp = 900)
@Composable
private fun ProductFormNewPreview() {
    ShopKeeperTheme {
        ProductFormScreen(
            state = ProductFormUiState(categories = previewCategories, nextCode = "1006"),
            onAction = {},
            onClose = {}
        )
    }
}

@Preview(
    name = "Edit product, selling at a loss",
    widthDp = 380,
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ProductFormLossPreview() {
    ShopKeeperTheme(darkTheme = true) {
        ProductFormScreen(
            state = ProductFormUiState(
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
                categories = previewCategories,
                profit = ProfitPreview(profitMinor = -5_000L, markupPercent = -25.0)
            ),
            onAction = {},
            onClose = {}
        )
    }
}

@Preview(name = "Save refused", widthDp = 380, heightDp = 900)
@Composable
private fun ProductFormErrorsPreview() {
    ShopKeeperTheme {
        ProductFormScreen(
            state = ProductFormUiState(
                draft = ProductDraft(sellingPriceText = "abc"),
                categories = previewCategories,
                fieldErrors = persistentMapOf(
                    ProductField.Name to UiText.StringResource(R.string.name_required_error),
                    ProductField.SellingPrice to UiText.StringResource(R.string.invalid_price_error)
                ),
                formError = UiText.StringResource(R.string.form_fix_errors_message)
            ),
            onAction = {},
            onClose = {}
        )
    }
}
