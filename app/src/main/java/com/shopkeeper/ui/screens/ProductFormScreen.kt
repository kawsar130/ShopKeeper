package com.shopkeeper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shopkeeper.R
import com.shopkeeper.ui.screens.components.CategoryPickerBottomSheet
import com.shopkeeper.ui.screens.components.LowStockAlertRow
import com.shopkeeper.ui.screens.components.QuantityUnitRow
import com.shopkeeper.ui.screens.components.ShopFormDialogContent
import com.shopkeeper.ui.screens.components.ShopSnackbarHost
import com.shopkeeper.ui.screens.components.ShopTextField
import com.shopkeeper.ui.screens.components.SpecCodeInputRow
import com.shopkeeper.ui.theme.ShopMotion
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.theme.fieldText
import com.shopkeeper.ui.util.ObserveEffects
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.decimalSeparatorOf
import com.shopkeeper.ui.util.showUserMessage
import com.shopkeeper.ui.viewmodel.ProductField
import com.shopkeeper.ui.viewmodel.ProductFormAction
import com.shopkeeper.ui.viewmodel.ProductFormEffect
import com.shopkeeper.ui.viewmodel.ProductFormUiState
import com.shopkeeper.ui.viewmodel.ProductFormViewModel
import kotlinx.coroutines.launch

/**
 * The product form, drawn in its navigation dialog window. Collects the
 * ViewModel's state and effects: [onSaveComplete] runs after a save (with whether the product is new),
 * [onProductDelete] when the edited product was deleted, and [onClose]
 * when the form closes without a save.
 */
@Composable
fun ProductFormRoute(
    onSaveComplete: (isNew: Boolean) -> Unit,
    onProductDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProductFormViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Prices are read with the app language's decimal separator ("1.500,50" in Spanish).
    val decimalSeparator = decimalSeparatorOf(LocalConfiguration.current.locales[0])
    LaunchedEffect(decimalSeparator) {
        viewModel.onAction(ProductFormAction.DecimalSeparatorKnown(decimalSeparator))
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is ProductFormEffect.Saved -> onSaveComplete(effect.isNew)

            ProductFormEffect.ProductGone -> onProductDelete()

            // In its own coroutine, so a later effect never waits for a snackbar to go (ObserveEffects).
            is ProductFormEffect.ShowMessage ->
                scope.launch { snackbarHostState.showUserMessage(effect.message, context) }
        }
    }
    ProductFormScreen(
        state = state,
        onAction = viewModel::onAction,
        onClose = onClose,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    )
}

/**
 * Adds or edits a product: name, optional code, category, Buying and Selling Price, stock, unit,
 * low-stock alert and the live profit line. Stateless: everything comes from [state], and every
 * change goes to [onAction]; [onClose] is Cancel and the close button.
 */
@Composable
fun ProductFormScreen(
    state: ProductFormUiState,
    onAction: (ProductFormAction) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Box(modifier = modifier.testTag("product_form")) {
        ShopFormDialogContent(
            onClose = onClose,
            title = stringResource(if (state.isEditing) R.string.dialog_edit_title else R.string.dialog_add_title)
        ) {
            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = ShopSpacing.LoadingInset),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 3.dp)
                }
            } else {
                FormErrorBanner(state.formError)
                Spacer(modifier = Modifier.height(ShopSpacing.Medium))
                ProductFields(state = state, onAction = onAction)
                Spacer(modifier = Modifier.height(ShopSpacing.LargePlus))
                FormButtons(
                    isEditing = state.isEditing,
                    isSaving = state.isSaving,
                    onAction = onAction,
                    onClose = onClose
                )
            }
        }
        Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.BottomCenter) {
            ShopSnackbarHost(snackbarHostState)
        }
    }
}

/** "Fix the errors", or why the save failed, above the fields. */
@Composable
private fun FormErrorBanner(error: UiText?) {
    AnimatedVisibility(visible = error != null, enter = ShopMotion.expandIn(), exit = ShopMotion.collapseOut()) {
        if (error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ShopSpacing.Medium)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(ShopSpacing.Medium),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = error.asString(),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.fieldLabel,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.ProductFields(state: ProductFormUiState, onAction: (ProductFormAction) -> Unit) {
    val draft = state.draft
    val nameError = state.fieldErrors[ProductField.Name]?.asString()
    ShopTextField(
        value = draft.name,
        onValueChange = { onAction(ProductFormAction.NameChanged(it)) },
        label = stringResource(R.string.product_name_label) + " *",
        placeholder = stringResource(R.string.product_name_placeholder),
        isError = nameError != null,
        errorMessage = nameError,
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Inventory,
                contentDescription = null,
                tint = if (nameError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
    )
    Spacer(modifier = Modifier.height(ShopSpacing.Medium))
    SpecCodeInputRow(
        code = draft.code,
        onCodeChange = { onAction(ProductFormAction.CodeChanged(it)) },
        autoGeneratedPlaceholder = state.nextCode,
        errorMessage = state.fieldErrors[ProductField.Code]?.asString(),
        onScanBarcodeClick = { onAction(ProductFormAction.ScanBarcodeClicked) }
    )
    Spacer(modifier = Modifier.height(ShopSpacing.Medium))
    CategoryPickerBottomSheet(
        selectedCategory = draft.category,
        availableCategories = state.categories,
        onCategorySelected = { onAction(ProductFormAction.CategorySelected(it)) },
        categoryItemCounts = state.categoryCounts,
        onCategoryCreated = { onAction(ProductFormAction.CategoryCreated(it)) }
    )
    Spacer(modifier = Modifier.height(ShopSpacing.Medium))
    PriceFields(state = state, onAction = onAction)
    Spacer(modifier = Modifier.height(ShopSpacing.Medium))
    QuantityUnitRow(
        quantityStr = draft.quantityText,
        onQuantityChange = { onAction(ProductFormAction.QuantityChanged(it)) },
        selectedUnit = draft.unit,
        onUnitSelected = { onAction(ProductFormAction.UnitSelected(it)) },
        errorMessage = state.fieldErrors[ProductField.Quantity]?.asString()
    )
    Spacer(modifier = Modifier.height(ShopSpacing.Medium))
    LowStockAlertRow(
        enabled = draft.isLowStockAlertOn,
        onEnabledChange = { onAction(ProductFormAction.LowStockAlertSwitched(it)) },
        threshold = draft.lowStockThreshold,
        onThresholdChange = { onAction(ProductFormAction.LowStockThresholdChanged(it)) },
        unit = draft.unit
    )
    Spacer(modifier = Modifier.height(ShopSpacing.Medium))
    ProfitPreviewBox(profit = state.profit, currencySymbol = state.currencySymbol)
}

/** Buying Price (optional) and Selling Price (required), side by side. */
@Composable
private fun PriceFields(state: ProductFormUiState, onAction: (ProductFormAction) -> Unit) {
    val buyingError = state.fieldErrors[ProductField.BuyingPrice]?.asString()
    val sellingError = state.fieldErrors[ProductField.SellingPrice]?.asString()
    val priceKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)) {
        ShopTextField(
            value = state.draft.buyingPriceText,
            onValueChange = { onAction(ProductFormAction.BuyingPriceChanged(it)) },
            label = stringResource(R.string.buying_price_optional_label),
            placeholder = stringResource(R.string.price_zero_placeholder),
            isError = buyingError != null,
            errorMessage = buyingError,
            leadingIcon = {
                Text(
                    text = state.currencySymbol,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            keyboardOptions = priceKeyboard,
            modifier = Modifier.weight(1f)
        )
        ShopTextField(
            value = state.draft.sellingPriceText,
            onValueChange = { onAction(ProductFormAction.SellingPriceChanged(it)) },
            label = stringResource(R.string.selling_price_label) + " *",
            placeholder = stringResource(R.string.price_zero_placeholder),
            isError = sellingError != null,
            errorMessage = sellingError,
            leadingIcon = {
                Text(
                    text = state.currencySymbol,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
            },
            keyboardOptions = priceKeyboard,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FormButtons(
    isEditing: Boolean,
    isSaving: Boolean,
    onAction: (ProductFormAction) -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onClose,
            // Closing would cancel the save halfway (the ViewModel goes with the form).
            enabled = !isSaving,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.height(48.dp)
        ) {
            Text(
                text = stringResource(R.string.action_cancel),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.fieldText,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.width(ShopSpacing.Medium))
        Button(
            onClick = { onAction(ProductFormAction.SaveClicked) },
            enabled = !isSaving,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.height(48.dp).testTag("product_form_save"),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.primary,
                disabledContentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(ShopSpacing.Small))
            }
            Text(
                text = stringResource(if (isEditing) R.string.action_save else R.string.action_add),
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.fieldText
            )
        }
    }
}
