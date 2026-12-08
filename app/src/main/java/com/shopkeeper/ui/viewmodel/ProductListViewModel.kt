package com.shopkeeper.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.ProductCodeTakenException
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.di.Dispatcher
import com.shopkeeper.di.ShopDispatchers
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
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

/** The product form, open over the list. P2-06 makes it its own destination. */
@Immutable
data class ProductFormState(
    /** The product being edited, or null when adding one. */
    val product: Product?,
    val isSaving: Boolean = false,
    /** Why the last save failed; shown in the form. */
    val error: UiText? = null
)

/** Everything the product list shows (ADR-0007 part 2). */
@Immutable
data class ProductListUiState(
    /** Until Room answers; the screen shows progress, never an empty state that is not true. */
    val isLoading: Boolean = true,
    /** The products that match the search and the category filter. */
    val products: ImmutableList<Product> = persistentListOf(),
    val stats: InventoryStats = InventoryStats(),
    /** What is typed in the search field; the list follows once typing pauses. */
    val searchQuery: String = "",
    val selectedCategory: String = CatalogRules.ALL_CATEGORIES,
    /** The filter chips, "All" first. */
    val categories: ImmutableList<String> = persistentListOf(),
    val currencySymbol: String = "$",
    val syncStatus: SyncStatus = SyncStatus.Idle,
    /** Products are on their way from the cloud: a sync is running, or the shop was never downloaded here. */
    val isDownloading: Boolean = false,
    /** How many products each category holds, for the form's category picker. */
    val categoryCounts: ImmutableMap<String, Int> = persistentMapOf(),
    /** The number the form suggests for a new product's code. */
    val nextProductNumber: Int = CatalogRules.FIRST_AUTO_CODE,
    val form: ProductFormState? = null,
    /** The product the "delete this?" dialog asks about. */
    val pendingDelete: Product? = null
) {
    val isFiltered: Boolean get() = searchQuery.isNotEmpty() || selectedCategory != CatalogRules.ALL_CATEGORIES
}

/** What the form sends when the user saves. Checked again here before it is written. */
data class ProductInput(
    val id: String?,
    val code: String,
    val name: String,
    val category: String,
    val purchasePriceMinor: Long,
    val salesPriceMinor: Long,
    val quantity: Int,
    val unit: String,
    val lowStockThreshold: Int
)

/** Every interaction on the product list (ADR-0007 part 3). */
sealed interface ProductListAction {
    data class SearchChanged(val query: String) : ProductListAction
    data class CategorySelected(val category: String) : ProductListAction
    data object ClearFilters : ProductListAction
    data object RefreshClicked : ProductListAction
    data object AddClicked : ProductListAction
    data class EditClicked(val product: Product) : ProductListAction
    data object FormDismissed : ProductListAction

    /** The user edited the form after a failed save, so its error can go. */
    data object FormEdited : ProductListAction
    data class SaveClicked(val input: ProductInput) : ProductListAction
    data class CategoryCreated(val name: String) : ProductListAction
    data object ScanBarcodeClicked : ProductListAction
    data class DeleteClicked(val product: Product) : ProductListAction
    data object DeleteConfirmed : ProductListAction
    data object DeleteDismissed : ProductListAction

    /** From Categories (a navigation result): show [category], and search for [code] when given. */
    data class ShowOnList(val category: String, val code: String?) : ProductListAction

    /** From Categories: a filter on [oldName] follows it to [newName]. */
    data class CategoryRenamed(val oldName: String, val newName: String) : ProductListAction

    /** From Categories: a filter on [name] falls back to every category. */
    data class CategoryDeleted(val name: String) : ProductListAction
}

/** One-time things the product list does (ADR-0007 part 4). */
sealed interface ProductListEffect {
    data class ShowMessage(val message: UserMessage) : ProductListEffect
}

/**
 * The product list: search, the category filter, the stock totals, deleting, and the product form
 * over it. Reads only Room (rule 6); writes go through the repository, which syncs them.
 */
@HiltViewModel
class ProductListViewModel @Inject constructor(
    private val repository: ProductRepository,
    private val userSession: UserSessionRepository,
    private val savedState: SavedStateHandle,
    @param:Dispatcher(ShopDispatchers.Default) private val defaultDispatcher: CoroutineDispatcher
) : ViewModel() {

    private val effectChannel = Channel<ProductListEffect>(Channel.BUFFERED)
    val effects: Flow<ProductListEffect> = effectChannel.receiveAsFlow()

    private val searchQuery = savedState.getStateFlow(KEY_QUERY, "")
    private val selectedCategory = savedState.getStateFlow(KEY_CATEGORY, CatalogRules.ALL_CATEGORIES)

    /** The form's open/saving/error state; which product it edits is saved by id. */
    private val formProgress = MutableStateFlow(FormProgress())

    /** The shop's products, read from Room once and shared by everything below. */
    private val products: Flow<List<Product>> = repository.allProducts
        .flowOn(defaultDispatcher)
        .shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    private val categories: Flow<List<String>> = combine(
        products.map { list -> list.map { it.category.trim() }.distinct() }.distinctUntilChanged(),
        userSession.customCategoriesFlow.distinctUntilChanged()
    ) { productCategories, customCategories ->
        CatalogRules.filterChips(productCategories, customCategories)
    }.flowOn(defaultDispatcher)

    /**
     * The query the list is filtered by. The field shows [searchQuery] at once; the list follows
     * once typing pauses, so a fast typist doesn't trigger a filter per letter. Clearing applies at once.
     */
    @OptIn(FlowPreview::class)
    private val appliedQuery: Flow<String> = searchQuery
        .debounce { query -> if (query.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
        .distinctUntilChanged()

    // The search index, totals and counts change only when the data changes, not on every keystroke.
    private val catalog: Flow<Catalog> = products
        .map { list ->
            Catalog(
                indexed = ProductFilter.index(list),
                stats = ProductFilter.stats(list),
                categoryCounts = list.groupingBy { it.category }.eachCount().toImmutableMap(),
                nextProductNumber = CatalogRules.nextProductNumber(list)
            )
        }
        .flowOn(defaultDispatcher)

    private val filtered: Flow<Filtered> = combine(
        catalog,
        appliedQuery,
        selectedCategory
    ) { catalog, query, category ->
        Filtered(catalog, category, ProductFilter.filter(catalog.indexed, query, category).toImmutableList())
    }.flowOn(defaultDispatcher)

    // Which dialog is open is saved, so it comes back after process death; an edited or deleted
    // product is found again once the list is loaded. (P2-06 saves the form's draft whole.)
    private val dialogs: Flow<Dialogs> = combine(
        formProgress,
        savedState.getStateFlow(KEY_FORM_OPEN, false),
        savedState.getStateFlow<String?>(KEY_EDITING_ID, null),
        savedState.getStateFlow<String?>(KEY_DELETE_ID, null),
        products
    ) { progress, isOpen, editingId, deleteId, list ->
        Dialogs(
            form = when {
                !isOpen -> null
                editingId != null -> list.firstOrNull { it.id == editingId }?.let { progress.toState(it) }
                else -> progress.toState(null)
            },
            pendingDelete = deleteId?.let { id -> list.firstOrNull { it.id == id } }
        )
    }

    private val shop: Flow<ShopStatus> = combine(
        userSession.currencySymbolFlow,
        repository.syncStatus,
        repository.isFirstDownloadPending
    ) { currency, sync, isFirstDownload ->
        ShopStatus(currency, sync, isDownloading = isFirstDownload || sync is SyncStatus.Syncing)
    }

    val state: StateFlow<ProductListUiState> = combine(
        filtered,
        searchQuery,
        categories,
        shop,
        dialogs
    ) { filtered, query, chips, (currency, sync, isDownloading), dialogs ->
        val catalog = filtered.catalog
        ProductListUiState(
            isLoading = false,
            products = filtered.visible,
            stats = catalog.stats,
            searchQuery = query,
            selectedCategory = filtered.category,
            categories = chips.toImmutableList(),
            currencySymbol = currency,
            syncStatus = sync,
            isDownloading = isDownloading,
            categoryCounts = catalog.categoryCounts,
            nextProductNumber = catalog.nextProductNumber,
            form = dialogs.form,
            pendingDelete = dialogs.pendingDelete
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ProductListUiState())

    /** The latest full list, for the checks a save makes. */
    private val allProducts: StateFlow<List<Product>> = products
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // An emptied shop (all deleted, or another account) starts with no search and no filter.
        viewModelScope.launch {
            products.collect { list ->
                if (list.isEmpty()) clearFilters()
            }
        }
    }

    fun onAction(action: ProductListAction) {
        when (action) {
            is ProductListAction.SearchChanged, is ProductListAction.CategorySelected,
            ProductListAction.ClearFilters, is ProductListAction.ShowOnList,
            is ProductListAction.CategoryRenamed, is ProductListAction.CategoryDeleted -> onFilterAction(action)

            ProductListAction.AddClicked, is ProductListAction.EditClicked, ProductListAction.FormDismissed,
            ProductListAction.FormEdited,
            is ProductListAction.SaveClicked, is ProductListAction.CategoryCreated,
            ProductListAction.ScanBarcodeClicked -> onFormAction(action)

            is ProductListAction.DeleteClicked -> savedState[KEY_DELETE_ID] = action.product.id

            ProductListAction.DeleteConfirmed -> confirmDelete()

            ProductListAction.DeleteDismissed -> savedState[KEY_DELETE_ID] = null

            ProductListAction.RefreshClicked -> viewModelScope.launch { repository.syncFromRemote() }
        }
    }

    /** The search and the category filter, including what Categories hands back. */
    private fun onFilterAction(action: ProductListAction) {
        when (action) {
            is ProductListAction.SearchChanged -> savedState[KEY_QUERY] = action.query

            is ProductListAction.CategorySelected -> savedState[KEY_CATEGORY] = action.category

            ProductListAction.ClearFilters -> clearFilters()

            is ProductListAction.ShowOnList -> {
                savedState[KEY_CATEGORY] = action.category
                // Without a code, an old search would hide the category's products.
                savedState[KEY_QUERY] = action.code.orEmpty()
            }

            is ProductListAction.CategoryRenamed -> if (isFilteredOn(action.oldName)) {
                savedState[KEY_CATEGORY] = action.newName.trim()
            }

            is ProductListAction.CategoryDeleted -> if (isFilteredOn(action.name)) {
                savedState[KEY_CATEGORY] = CatalogRules.ALL_CATEGORIES
            }

            else -> Unit
        }
    }

    private fun onFormAction(action: ProductListAction) {
        when (action) {
            ProductListAction.AddClicked -> openForm(editingId = null)

            is ProductListAction.EditClicked -> openForm(editingId = action.product.id)

            ProductListAction.FormDismissed -> closeForm()

            ProductListAction.FormEdited -> formProgress.value = formProgress.value.copy(error = null)

            is ProductListAction.SaveClicked -> save(action.input)

            is ProductListAction.CategoryCreated ->
                viewModelScope.launch { userSession.saveCustomCategory(action.name) }

            ProductListAction.ScanBarcodeClicked ->
                send(UserMessage.info(UiText.StringResource(R.string.barcode_scanner_coming_soon)))

            else -> Unit
        }
    }

    private fun isFilteredOn(category: String) = selectedCategory.value.equals(category.trim(), ignoreCase = true)

    private fun clearFilters() {
        if (selectedCategory.value != CatalogRules.ALL_CATEGORIES) {
            savedState[KEY_CATEGORY] = CatalogRules.ALL_CATEGORIES
        }
        if (searchQuery.value.isNotEmpty()) savedState[KEY_QUERY] = ""
    }

    private fun openForm(editingId: String?) {
        savedState[KEY_EDITING_ID] = editingId
        savedState[KEY_FORM_OPEN] = true
        formProgress.value = FormProgress()
    }

    private fun closeForm() {
        savedState[KEY_FORM_OPEN] = false
        savedState[KEY_EDITING_ID] = null
        formProgress.value = FormProgress()
    }

    private fun save(input: ProductInput) {
        if (formProgress.value.isSaving) return
        val problem = ProductInputRules.problem(input, allProducts.value)
        if (problem != null) {
            formProgress.value = formProgress.value.copy(error = problem)
            return
        }
        formProgress.value = formProgress.value.copy(isSaving = true, error = null)
        viewModelScope.launch {
            val product = ProductInputRules.toProduct(input, allProducts.value)
            val isNew = input.id.isNullOrEmpty()
            val result = if (isNew) repository.addProduct(product) else repository.updateProduct(product)
            result
                .onSuccess {
                    userSession.saveCustomCategory(product.category)
                    closeForm()
                    val saved = if (isNew) R.string.product_toast_added else R.string.product_toast_updated
                    send(UserMessage.success(UiText.StringResource(saved)))
                }
                .onFailure { error ->
                    val message = if (error is ProductCodeTakenException) {
                        UiText.StringResource(R.string.error_product_code_taken, error.code)
                    } else {
                        UiText.StringResource(R.string.product_toast_save_failed, error.message ?: "")
                    }
                    formProgress.value = formProgress.value.copy(isSaving = false, error = message)
                }
        }
    }

    private fun confirmDelete() {
        val id = savedState.get<String>(KEY_DELETE_ID) ?: return
        savedState[KEY_DELETE_ID] = null
        val product = allProducts.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            repository.deleteProduct(product)
                .onSuccess {
                    send(UserMessage.success(UiText.StringResource(R.string.product_toast_deleted, product.name)))
                }
                .onFailure { err ->
                    val reason = err.message ?: ""
                    send(UserMessage.error(UiText.StringResource(R.string.product_toast_delete_failed, reason)))
                }
        }
    }

    private fun send(message: UserMessage) {
        effectChannel.trySend(ProductListEffect.ShowMessage(message))
    }

    /** The product data, worked out once per change. */
    private class Catalog(
        val indexed: List<ProductFilter.Indexed>,
        val stats: InventoryStats,
        val categoryCounts: ImmutableMap<String, Int>,
        val nextProductNumber: Int
    )

    private class Filtered(val catalog: Catalog, val category: String, val visible: ImmutableList<Product>)

    private class Dialogs(val form: ProductFormState?, val pendingDelete: Product?)

    private data class ShopStatus(val currency: String, val sync: SyncStatus, val isDownloading: Boolean)

    private data class FormProgress(
        val isSaving: Boolean = false,
        val error: UiText? = null
    ) {
        fun toState(product: Product?) = ProductFormState(product = product, isSaving = isSaving, error = error)
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 150L
        const val STOP_TIMEOUT_MS = 5_000L
        const val KEY_QUERY = "searchQuery"
        const val KEY_CATEGORY = "selectedCategory"
        const val KEY_FORM_OPEN = "formOpen"
        const val KEY_EDITING_ID = "editingProductId"
        const val KEY_DELETE_ID = "deleteProductId"
    }
}
