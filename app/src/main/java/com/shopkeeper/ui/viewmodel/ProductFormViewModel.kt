package com.shopkeeper.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.repository.ProductCodeTakenException
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.di.Dispatcher
import com.shopkeeper.di.ShopDispatchers
import com.shopkeeper.ui.navigation.Destination
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import com.shopkeeper.ui.util.parseToMinorUnits
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The live profit line under the prices. A price that can't be read counts as 0. */
@Immutable
data class ProfitPreview(
    /** Selling Price minus Buying Price, in minor units; negative is a loss. */
    val profitMinor: Long = 0L,
    /** Markup over the Buying Price, a percentage (not money). */
    val markupPercent: Double = 0.0,
    /** A Selling Price is typed and equals the Buying Price. */
    val isBreakEven: Boolean = false
) {
    val isLoss: Boolean get() = profitMinor < 0L
}

/** Everything the product form shows (ADR-0007 part 2). */
@Immutable
data class ProductFormUiState(
    val isEditing: Boolean = false,
    /** Editing, until the product is read; the form shows progress instead of empty fields. */
    val isLoading: Boolean = false,
    val draft: ProductDraft = ProductDraft(),
    val currencySymbol: String = "$",
    /** The categories the picker offers. */
    val categories: ImmutableList<String> = persistentListOf(),
    /** How many products each category holds, shown in the picker. */
    val categoryCounts: ImmutableMap<String, Int> = persistentMapOf(),
    /** The code an empty code field will get. */
    val nextCode: String = CatalogRules.FIRST_AUTO_CODE.toString(),
    val profit: ProfitPreview = ProfitPreview(),
    /** What is wrong with each field, after a save was refused. */
    val fieldErrors: ImmutableMap<ProductField, UiText> = persistentMapOf(),
    /** Shown above the fields: "fix the errors", or why the save failed. */
    val formError: UiText? = null,
    val isSaving: Boolean = false
)

/** Every interaction on the product form (ADR-0007 part 3). */
sealed interface ProductFormAction {
    data class NameChanged(val name: String) : ProductFormAction
    data class CodeChanged(val code: String) : ProductFormAction
    data class CategorySelected(val category: String) : ProductFormAction

    /** The user made [name] in the picker; it is kept even before any product uses it. */
    data class CategoryCreated(val name: String) : ProductFormAction
    data class BuyingPriceChanged(val text: String) : ProductFormAction
    data class SellingPriceChanged(val text: String) : ProductFormAction
    data class QuantityChanged(val text: String) : ProductFormAction
    data class UnitSelected(val unit: String) : ProductFormAction
    data class LowStockAlertSwitched(val isOn: Boolean) : ProductFormAction
    data class LowStockThresholdChanged(val threshold: Int) : ProductFormAction
    data object ScanBarcodeClicked : ProductFormAction
    data object SaveClicked : ProductFormAction

    /** The app language's decimal separator, which the prices are read with. */
    data class DecimalSeparatorKnown(val separator: Char) : ProductFormAction
}

/** One-time things the product form does (ADR-0007 part 4). */
sealed interface ProductFormEffect {
    /** Saved; the form closes and the list says so. */
    data class Saved(val isNew: Boolean) : ProductFormEffect

    /**
     * The product being edited is gone (deleted, here or on another phone, possibly while the app
     * was in the background); the form closes and the list says why.
     */
    data object ProductGone : ProductFormEffect
    data class ShowMessage(val message: UserMessage) : ProductFormEffect
}

/**
 * The product form, a dialog destination over the product list (ADR-0007 part 6). The draft lives
 * in [SavedStateHandle] ([ProductDraft]); [ProductFormValidator] checks it when the user saves.
 */
@HiltViewModel
class ProductFormViewModel @Inject constructor(
    private val repository: ProductRepository,
    private val userSession: UserSessionRepository,
    private val savedState: SavedStateHandle,
    @param:Dispatcher(ShopDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher
) : ViewModel() {

    private val productId: String? = savedState.toRoute<Destination.ProductForm>().productId

    private val effectChannel = Channel<ProductFormEffect>(Channel.BUFFERED)
    val effects: Flow<ProductFormEffect> = effectChannel.receiveAsFlow()

    private val restored = ProductDraft.restoreFrom(savedState)
    private val draft = MutableStateFlow(restored ?: ProductDraft())
    private val isLoading = MutableStateFlow(productId != null && restored == null)
    private val progress = MutableStateFlow(Progress())
    private val decimalSeparator = MutableStateFlow('.')

    /** The shop's products; null until Room first answers. */
    private val products: StateFlow<List<Product>?> = repository.allProducts
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val catalog: Flow<Catalog> = combine(
        // Empty until Room answers, so what is typed shows at once.
        products.map { it.orEmpty() },
        userSession.customCategoriesFlow,
        userSession.currencySymbolFlow
    ) { list, custom, currency ->
        Catalog(
            categories = CatalogRules.filterChips(list.map { it.category }, custom).toImmutableList(),
            counts = list.groupingBy { it.category }.eachCount().toImmutableMap(),
            nextCode = CatalogRules.nextProductNumber(list).toString(),
            currency = currency
        )
    }.flowOn(defaultDispatcher)

    val state: StateFlow<ProductFormUiState> = combine(
        draft,
        isLoading,
        progress,
        decimalSeparator,
        catalog
    ) { draft, isLoading, progress, separator, catalog ->
        ProductFormUiState(
            isEditing = productId != null,
            isLoading = isLoading,
            draft = draft,
            currencySymbol = catalog.currency,
            categories = catalog.categories,
            categoryCounts = catalog.counts,
            nextCode = catalog.nextCode,
            profit = profitOf(draft, separator),
            fieldErrors = progress.fieldErrors.toImmutableMap(),
            formError = progress.formError,
            isSaving = progress.isSaving
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        ProductFormUiState(isEditing = productId != null, isLoading = isLoading.value, draft = draft.value)
    )

    init {
        if (productId != null) closeIfProductGoes(productId)
        if (isLoading.value) loadProduct()
    }

    fun onAction(action: ProductFormAction) {
        when (action) {
            is ProductFormAction.NameChanged -> edit(ProductField.Name) { it.copy(name = action.name) }

            is ProductFormAction.CodeChanged -> edit(ProductField.Code) { it.copy(code = action.code) }

            is ProductFormAction.CategorySelected -> edit(field = null) { it.copy(category = action.category) }

            is ProductFormAction.CategoryCreated -> {
                edit(field = null) { it.copy(category = action.name) }
                viewModelScope.launch { userSession.saveCustomCategory(action.name) }
            }

            is ProductFormAction.BuyingPriceChanged ->
                edit(ProductField.BuyingPrice) { it.copy(buyingPriceText = action.text) }

            is ProductFormAction.SellingPriceChanged ->
                edit(ProductField.SellingPrice) { it.copy(sellingPriceText = action.text) }

            is ProductFormAction.QuantityChanged -> edit(ProductField.Quantity) { it.copy(quantityText = action.text) }

            is ProductFormAction.UnitSelected -> edit(field = null) { it.copy(unit = action.unit) }

            is ProductFormAction.LowStockAlertSwitched ->
                edit(field = null) { it.copy(isLowStockAlertOn = action.isOn) }

            is ProductFormAction.LowStockThresholdChanged ->
                edit(field = null) { it.copy(lowStockThreshold = action.threshold) }

            ProductFormAction.ScanBarcodeClicked ->
                send(
                    ProductFormEffect.ShowMessage(
                        UserMessage.info(UiText.StringResource(R.string.barcode_scanner_coming_soon))
                    )
                )

            ProductFormAction.SaveClicked -> save()

            is ProductFormAction.DecimalSeparatorKnown -> decimalSeparator.value = action.separator
        }
    }

    /** Fills the form with the product being edited, once; a restored draft wins over it. */
    private fun loadProduct() {
        viewModelScope.launch {
            // A missing product closes the form through closeIfProductGoes.
            val product = products.filterNotNull().first().firstOrNull { it.id == productId } ?: return@launch
            setDraft(ProductDraft.of(product))
            isLoading.value = false
        }
    }

    /**
     * Closes the form as soon as the edited product is not in the shop's list: deleted here, on
     * another phone, or while the app was in the background with the form open.
     */
    private fun closeIfProductGoes(id: String) {
        viewModelScope.launch {
            products.filterNotNull().first { list -> list.none { it.id == id } }
            send(ProductFormEffect.ProductGone)
        }
    }

    /** Applies a change; an edited field loses its error, and the message above the fields goes. */
    private fun edit(field: ProductField?, change: (ProductDraft) -> ProductDraft) {
        setDraft(change(draft.value))
        val current = progress.value
        val clearsField = field != null && field in current.fieldErrors
        if (current.formError != null || clearsField) {
            val fieldErrors = if (field != null) current.fieldErrors - field else current.fieldErrors
            progress.value = current.copy(fieldErrors = fieldErrors, formError = null)
        }
    }

    private fun setDraft(value: ProductDraft) {
        draft.value = value
        value.saveTo(savedState)
    }

    private fun save() {
        if (progress.value.isSaving || isLoading.value) return
        progress.value = progress.value.copy(isSaving = true)
        viewModelScope.launch {
            // The code check, the next number and the edited product need the whole list, so a save
            // made before Room first answers waits for it.
            val list = products.filterNotNull().first()
            val original = productId?.let { id -> list.firstOrNull { it.id == id } }
            if (productId != null && original == null) {
                // closeIfProductGoes closes the form, from this same list.
                progress.value = progress.value.copy(isSaving = false)
                return@launch
            }
            val validation = ProductFormValidator.validate(draft.value, decimalSeparator.value, list, original)
            if (validation is ProductValidation.Invalid) {
                progress.value = Progress(
                    fieldErrors = validation.errors,
                    formError = UiText.StringResource(R.string.form_fix_errors_message)
                )
                return@launch
            }
            write((validation as ProductValidation.Valid).product, isNew = original == null)
        }
    }

    private suspend fun write(product: Product, isNew: Boolean) {
        val result = if (isNew) repository.addProduct(product) else repository.updateProduct(product)
        result
            .onSuccess {
                userSession.saveCustomCategory(product.category)
                send(ProductFormEffect.Saved(isNew))
            }
            .onFailure { error ->
                progress.value = if (error is ProductCodeTakenException) {
                    val message = UiText.StringResource(R.string.error_product_code_taken, error.code)
                    Progress(fieldErrors = mapOf(ProductField.Code to message), formError = message)
                } else {
                    Progress(formError = UiText.StringResource(R.string.product_toast_save_failed, error.message ?: ""))
                }
            }
    }

    private fun send(effect: ProductFormEffect) {
        effectChannel.trySend(effect)
    }

    private class Catalog(
        val categories: ImmutableList<String>,
        val counts: ImmutableMap<String, Int>,
        val nextCode: String,
        val currency: String
    )

    private data class Progress(
        val fieldErrors: Map<ProductField, UiText> = emptyMap(),
        val formError: UiText? = null,
        val isSaving: Boolean = false
    )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L

        /** Profit and markup of what is typed so far. */
        fun profitOf(draft: ProductDraft, separator: Char): ProfitPreview {
            val selling = parseToMinorUnits(draft.sellingPriceText, separator) ?: 0L
            val buying = parseToMinorUnits(draft.buyingPriceText, separator) ?: 0L
            val profit = selling - buying
            val markup = when {
                buying > 0L -> profit.toDouble() / buying.toDouble() * PERCENT
                selling > 0L -> PERCENT
                else -> 0.0
            }
            return ProfitPreview(
                profitMinor = profit,
                markupPercent = markup,
                isBreakEven = profit == 0L && selling > 0L
            )
        }

        const val PERCENT = 100.0
    }
}
