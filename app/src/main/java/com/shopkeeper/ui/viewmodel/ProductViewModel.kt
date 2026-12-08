package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.ProductCodeTakenException
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InventoryStats(
    val totalCount: Int = 0,
    val lowStockCount: Int = 0,
    /** Stock value at Buying Price, in minor units. */
    val totalPurchaseValueMinor: Long = 0L,
    /** Stock value at Selling Price, in minor units. */
    val totalSalesValueMinor: Long = 0L
)

data class ProductListUiState(
    val isLoading: Boolean = true,
    val products: List<Product> = emptyList(),
    val stats: InventoryStats = InventoryStats()
)

@HiltViewModel
class ProductViewModel @Inject constructor(
    private val repository: ProductRepository,
    private val userSession: UserSessionRepository
) : ViewModel() {

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 150L
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _toastMessage = MutableSharedFlow<UserMessage>()
    val toastMessage: SharedFlow<UserMessage> = _toastMessage.asSharedFlow()

    val syncStatus: StateFlow<SyncStatus> = repository.syncStatus

    val currencySymbol: StateFlow<String> = userSession.currencySymbolFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "$")

    /**
     * The shop's products, read from Room once and shared by everything below. Mapping and all
     * derived work run on [Dispatchers.Default], never on the main thread.
     */
    private val products: SharedFlow<List<Product>> = repository.allProducts
        .flowOn(Dispatchers.Default)
        .shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    val unfilteredProducts: StateFlow<List<Product>> = products
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<String>> = combine(
        products.map { list -> list.map { it.category.trim() }.distinct() }.distinctUntilChanged(),
        userSession.customCategoriesFlow.distinctUntilChanged()
    ) { productCats, customCats ->
        CatalogRules.filterChips(productCats, customCats)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * The query the list is filtered by. The text field shows [searchQuery] immediately; the list
     * follows once typing pauses, so a fast typist doesn't trigger a filter per letter. Clearing
     * the search applies at once.
     */
    @OptIn(FlowPreview::class)
    private val appliedQuery: Flow<String> = _searchQuery
        .debounce { query -> if (query.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
        .distinctUntilChanged()

    // Totals and the search index change only when the data changes, not on every keystroke.
    private val indexedProducts: Flow<Pair<List<ProductFilter.Indexed>, InventoryStats>> = products
        .map { list -> ProductFilter.index(list) to ProductFilter.stats(list) }
        .flowOn(Dispatchers.Default)

    val uiState: StateFlow<ProductListUiState> = combine(
        indexedProducts,
        appliedQuery,
        _selectedCategory
    ) { (indexed, stats), query, category ->
        ProductListUiState(
            isLoading = false,
            products = ProductFilter.filter(indexed, query, category),
            stats = stats
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            ProductListUiState(isLoading = true)
        )

    /** True until the first product list is ready. Changes once, so the app shell reads this, not [uiState]. */
    val isLoading: StateFlow<Boolean> = uiState
        .map { it.isLoading }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    init {
        // Cloud sync is started once by the repository and SessionViewModel; no extra full sync here.

        // Reset filter states when inventory is cleared
        viewModelScope.launch {
            products.collect { list ->
                if (list.isEmpty()) {
                    if (_selectedCategory.value != "All") _selectedCategory.value = "All"
                    if (_searchQuery.value.isNotEmpty()) _searchQuery.value = ""
                }
            }
        }
    }

    fun onSearchQueryChanged(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun onCategorySelected(category: String) {
        _selectedCategory.value = category
    }

    fun addCategory(category: String) {
        viewModelScope.launch {
            userSession.saveCustomCategory(category)
        }
    }

    /** The Categories screen renamed [oldName]: a filter on it follows the new name. */
    fun onCategoryRenamed(oldName: String, newName: String) {
        if (_selectedCategory.value.equals(oldName.trim(), ignoreCase = true)) {
            _selectedCategory.value = newName.trim()
        }
    }

    /** The Categories screen deleted [name]: a filter on it falls back to every category. */
    fun onCategoryDeleted(name: String) {
        if (_selectedCategory.value.equals(name.trim(), ignoreCase = true)) {
            _selectedCategory.value = "All"
        }
    }

    fun refresh() {
        viewModelScope.launch {
            repository.syncFromRemote()
        }
    }

    fun saveProduct(
        id: String?,
        code: String,
        name: String,
        category: String,
        purchasePriceMinor: Long,
        salesPriceMinor: Long,
        quantity: Int,
        unit: String = "pcs",
        lowStockThreshold: Int = 0,
        onSuccess: () -> Unit,
        onError: ((UiText) -> Unit)? = null
    ) {
        val trimmedRawCode = code.trim().removePrefix("#")
        val finalCode = if (trimmedRawCode.isEmpty()) {
            "#${CatalogRules.nextProductNumber(unfilteredProducts.value)}"
        } else {
            code.trim()
        }
        val trimmedName = name.trim()

        if (trimmedName.isEmpty()) {
            val errRes = R.string.error_product_name_empty
            showSaveError(UiText.StringResource(errRes), onError)
            return
        }
        if (salesPriceMinor < 0L || purchasePriceMinor < 0L) {
            val errRes = R.string.error_prices_negative
            showSaveError(UiText.StringResource(errRes), onError)
            return
        }
        // Oversold stock (merged sales from several phones) may be saved unchanged; a new
        // negative value may not.
        val currentQuantity = id?.let { productId -> unfilteredProducts.value.firstOrNull { it.id == productId }?.quantity }
        if (quantity < 0 && quantity != currentQuantity) {
            val errRes = R.string.error_quantity_negative
            showSaveError(UiText.StringResource(errRes), onError)
            return
        }
        // Max 1 billion major units = 100_000_000_000L minor units
        if (salesPriceMinor > 100_000_000_000L || purchasePriceMinor > 100_000_000_000L) {
            val errRes = R.string.error_price_exceed_limit
            showSaveError(UiText.StringResource(errRes), onError)
            return
        }
        if (quantity > 1_000_000) {
            val errRes = R.string.error_quantity_exceed_limit
            showSaveError(UiText.StringResource(errRes), onError)
            return
        }

        viewModelScope.launch {
            val product = Product(
                id = id ?: "",
                code = finalCode,
                name = trimmedName,
                category = category.trim().ifEmpty { "General" },
                purchasePriceMinor = purchasePriceMinor.coerceAtLeast(0L),
                salesPriceMinor = salesPriceMinor,
                quantity = quantity,
                unit = unit.ifBlank { "pcs" },
                lowStockThreshold = lowStockThreshold.coerceAtLeast(0)
            )

            val result = if (id.isNullOrEmpty()) {
                repository.addProduct(product)
            } else {
                repository.updateProduct(product)
            }

            if (result.isSuccess) {
                userSession.saveCustomCategory(product.category)
                val toastRes = if (id.isNullOrEmpty()) R.string.product_toast_added else R.string.product_toast_updated
                emitToast(UserMessage.success(UiText.StringResource(toastRes)))
                onSuccess()
            } else {
                val error = result.exceptionOrNull()
                val message = if (error is ProductCodeTakenException) {
                    UiText.StringResource(R.string.error_product_code_taken, error.code)
                } else {
                    UiText.StringResource(R.string.product_toast_save_failed, error?.message ?: "")
                }
                showSaveError(message, onError)
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            val result = repository.deleteProduct(product)
            if (result.isSuccess) {
                emitToast(UserMessage.success(UiText.StringResource(R.string.product_toast_deleted, product.name)))
            } else {
                val err = result.exceptionOrNull()?.message ?: ""
                emitToast(UserMessage.error(UiText.StringResource(R.string.product_toast_delete_failed, err)))
            }
        }
    }

    fun getSuggestedNextCode(): String = CatalogRules.nextProductNumber(unfilteredProducts.value).toString()

    fun emitToastMessage(msg: UserMessage) {
        emitToast(msg)
    }

    /** Shows a save error in the product form when it is open, otherwise as an error snackbar. */
    private fun showSaveError(message: UiText, onError: ((UiText) -> Unit)?) {
        if (onError != null) onError(message) else emitToast(UserMessage.error(message))
    }

    private fun emitToast(msg: UserMessage) {
        viewModelScope.launch {
            _toastMessage.emit(msg)
        }
    }
}
