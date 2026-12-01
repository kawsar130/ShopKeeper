package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class InventoryStats(
    val totalCount: Int = 0,
    val lowStockCount: Int = 0,
    val totalPurchaseValue: Double = 0.0,
    val totalSalesValue: Double = 0.0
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

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _toastMessage = MutableSharedFlow<UiText>()
    val toastMessage: SharedFlow<UiText> = _toastMessage.asSharedFlow()

    val syncStatus: StateFlow<SyncStatus> = repository.syncStatus

    val currencySymbol: StateFlow<String> = userSession.currencySymbolFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "$")

    val unfilteredProducts: StateFlow<List<Product>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<String>> = combine(
        repository.allProducts,
        userSession.customCategoriesFlow
    ) { products, customCats ->
        val productCats = products.map { it.category.trim() }.filter { it.isNotBlank() }
        val allDistinct = (productCats + customCats)
            .filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
        if (allDistinct.isEmpty()) {
            emptyList()
        } else {
            listOf("All") + allDistinct
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<ProductListUiState> = combine(
        repository.allProducts,
        _searchQuery,
        _selectedCategory
    ) { allProducts, query, category ->
        val count = allProducts.size
        val lowStock = allProducts.count { it.isLowStock }
        val purchaseVal = allProducts.sumOf { it.totalPurchaseValue }
        val salesVal = allProducts.sumOf { it.totalSalesValue }
        val calculatedStats = InventoryStats(count, lowStock, purchaseVal, salesVal)

        var list = allProducts

        // 1. Filter by category
        if (category != "All" && category.isNotBlank()) {
            list = list.filter { it.category.equals(category, ignoreCase = true) }
        }

        // 2. Multi-Token Search: all tokens must match simultaneously across name, code, or category
        val trimmedQuery = query.trim()
        if (trimmedQuery.isNotBlank()) {
            val tokens = trimmedQuery.split("\\s+".toRegex()).filter { it.isNotBlank() }
            list = list.filter { product ->
                val searchableText = "${product.name} ${product.code} ${product.category}"
                tokens.all { token ->
                    val cleanToken = token.removePrefix("#")
                    searchableText.contains(token, ignoreCase = true) ||
                        (cleanToken.isNotEmpty() && searchableText.contains(cleanToken, ignoreCase = true))
                }
            }
        }

        ProductListUiState(
            isLoading = false,
            products = list,
            stats = calculatedStats
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        ProductListUiState(isLoading = true)
    )

    init {
        // Auto-sync in background on launch if shop database is linked
        viewModelScope.launch {
            if (userSession.getShopId().isNotEmpty()) {
                repository.syncFromRemote()
            }
        }

        // Reset filter states when inventory is cleared
        viewModelScope.launch {
            repository.allProducts.collect { products ->
                if (products.isEmpty()) {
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

    fun renameCategory(
        oldName: String,
        newName: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim()
        if (trimmedNew.isBlank() || trimmedNew.equals("All", ignoreCase = true)) {
            val err = "Invalid category name."
            emitToast(UiText.StringResource(R.string.category_name_invalid))
            onError(err)
            return
        }
        if (trimmedOld.equals(trimmedNew, ignoreCase = false)) {
            onSuccess()
            return
        }

        viewModelScope.launch {
            val result = repository.reassignCategory(trimmedOld, trimmedNew)
            userSession.renameCustomCategory(trimmedOld, trimmedNew)

            // If current filter was oldName, update filter to newName
            if (_selectedCategory.value.equals(trimmedOld, ignoreCase = true)) {
                _selectedCategory.value = trimmedNew
            }

            val count = result.getOrDefault(0)
            emitToast(UiText.StringResource(R.string.category_renamed_success, count))
            onSuccess()
        }
    }

    fun deleteCategory(
        categoryToDelete: String,
        reassignTo: String = "General",
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val trimmedDelete = categoryToDelete.trim()
        val trimmedTarget = reassignTo.trim().ifBlank { "General" }

        if (trimmedDelete.equals("General", ignoreCase = true)) {
            val err = "Default 'General' category cannot be deleted."
            emitToast(UiText.StringResource(R.string.category_cannot_delete_general))
            onError(err)
            return
        }

        viewModelScope.launch {
            val result = repository.reassignCategory(trimmedDelete, trimmedTarget)
            userSession.deleteCustomCategory(trimmedDelete)

            // Reset filter if deleting active category
            if (_selectedCategory.value.equals(trimmedDelete, ignoreCase = true)) {
                _selectedCategory.value = "All"
            }

            val count = result.getOrDefault(0)
            if (count > 0) {
                emitToast(UiText.StringResource(R.string.category_deleted_reassigned, count, trimmedTarget))
            } else {
                emitToast(UiText.StringResource(R.string.category_deleted_success))
            }
            onSuccess()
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
        onError: ((String) -> Unit)? = null
    ) {
        val trimmedRawCode = code.trim().removePrefix("#")
        val finalCode = if (trimmedRawCode.isEmpty()) {
            val maxExisting = unfilteredProducts.value
                .mapNotNull { it.code.trim().removePrefix("#").toIntOrNull() }
                .maxOrNull() ?: 1000
            val nextNumber = (maxExisting + 1).coerceAtLeast(1001)
            "#$nextNumber"
        } else {
            code.trim()
        }
        val trimmedName = name.trim()

        if (trimmedName.isEmpty()) {
            val errRes = R.string.error_product_name_empty
            if (onError != null) onError("Product Name cannot be empty.") else emitToast(UiText.StringResource(errRes))
            return
        }
        if (salesPriceMinor < 0L || purchasePriceMinor < 0L) {
            val errRes = R.string.error_prices_negative
            if (onError != null) onError("Prices cannot be negative.") else emitToast(UiText.StringResource(errRes))
            return
        }
        // Oversold stock (merged sales from several phones) may be saved unchanged; a new
        // negative value may not.
        val currentQuantity = id?.let { productId -> unfilteredProducts.value.firstOrNull { it.id == productId }?.quantity }
        if (quantity < 0 && quantity != currentQuantity) {
            val errRes = R.string.error_quantity_negative
            if (onError != null) onError("Quantity cannot be negative.") else emitToast(UiText.StringResource(errRes))
            return
        }
        // Max 1 billion major units = 100_000_000_000L minor units
        if (salesPriceMinor > 100_000_000_000L || purchasePriceMinor > 100_000_000_000L) {
            val errRes = R.string.error_price_exceed_limit
            if (onError != null) onError("Price cannot exceed 1,000,000,000.") else emitToast(UiText.StringResource(errRes))
            return
        }
        if (quantity > 1_000_000) {
            val errRes = R.string.error_quantity_exceed_limit
            if (onError != null) onError("Quantity cannot exceed 1,000,000.") else emitToast(UiText.StringResource(errRes))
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
                emitToast(UiText.StringResource(toastRes))
                onSuccess()
            } else {
                val err = result.exceptionOrNull()?.message ?: "Error saving product."
                if (onError != null) {
                    onError(err)
                } else {
                    emitToast(UiText.StringResource(R.string.product_toast_save_failed, err))
                }
            }
        }
    }

    fun saveProduct(
        id: String?,
        code: String,
        name: String,
        category: String,
        purchasePrice: Double,
        salesPrice: Double,
        quantity: Int,
        unit: String = "pcs",
        lowStockThreshold: Int = 0,
        onSuccess: () -> Unit,
        onError: ((String) -> Unit)? = null
    ) {
        val purchasePriceMinor = kotlin.math.round(purchasePrice * 100.0).toLong()
        val salesPriceMinor = kotlin.math.round(salesPrice * 100.0).toLong()
        saveProduct(
            id = id,
            code = code,
            name = name,
            category = category,
            purchasePriceMinor = purchasePriceMinor,
            salesPriceMinor = salesPriceMinor,
            quantity = quantity,
            unit = unit,
            lowStockThreshold = lowStockThreshold,
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            val result = repository.deleteProduct(product)
            if (result.isSuccess) {
                emitToast(UiText.StringResource(R.string.product_toast_deleted, product.name))
            } else {
                val err = result.exceptionOrNull()?.message ?: ""
                emitToast(UiText.StringResource(R.string.product_toast_delete_failed, err))
            }
        }
    }

    fun getSuggestedNextCode(): String {
        val maxExisting = unfilteredProducts.value
            .mapNotNull { it.code.trim().removePrefix("#").toIntOrNull() }
            .maxOrNull() ?: 1000
        return (maxExisting + 1).coerceAtLeast(1001).toString()
    }

    fun emitToastMessage(msg: String) {
        emitToast(UiText.DynamicString(msg))
    }

    fun emitToastMessage(msg: UiText) {
        emitToast(msg)
    }

    private fun emitToast(msg: String) {
        emitToast(UiText.DynamicString(msg))
    }

    private fun emitToast(msg: UiText) {
        viewModelScope.launch {
            _toastMessage.emit(msg)
        }
    }
}
