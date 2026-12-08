package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before

/**
 * The shop the product list tests share: three products in Room, a custom category, and mocked
 * repositories. [ProductListViewModelTest] and [ProductListFormTest] extend it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ProductListViewModelFixture {

    protected val dispatcher = UnconfinedTestDispatcher()
    protected val rice = Product(
        id = "1",
        code = "101",
        name = "Miniket Rice 5kg",
        category = "Groceries",
        purchasePriceMinor = 36_000L,
        salesPriceMinor = 42_000L,
        quantity = 2,
        lowStockThreshold = 5
    )
    protected val oil = Product(id = "2", code = "102", name = "Soybean Oil 1L", category = "Groceries", quantity = 3)
    protected val bulb = Product(
        id = "3",
        code = "#1007",
        name = "LED Bulb 15W",
        category = "Electronics",
        quantity = 4
    )
    protected val rows = MutableStateFlow(listOf(rice, oil, bulb))
    protected val subscriptions = AtomicInteger(0)
    protected val syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    protected val firstDownloadPending = MutableStateFlow(false)
    protected val custom = MutableStateFlow(setOf("Snacks"))
    protected lateinit var repository: ProductRepository
    protected lateinit var session: UserSessionRepository
    protected var savedState = SavedStateHandle()
    protected val created = mutableListOf<ProductListViewModel>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk(relaxed = true)
        every { repository.allProducts } returns flow {
            subscriptions.incrementAndGet()
            emitAll(rows)
        }
        every { repository.syncStatus } returns syncStatus
        every { repository.isFirstDownloadPending } returns firstDownloadPending
        coEvery { repository.addProduct(any()) } answers { Result.success(firstArg()) }
        coEvery { repository.updateProduct(any()) } answers { Result.success(firstArg()) }
        coEvery { repository.deleteProduct(any()) } returns Result.success(Unit)
        session = mockk(relaxed = true)
        every { session.currencySymbolFlow } returns MutableStateFlow("৳")
        every { session.customCategoriesFlow } returns custom
    }

    @After
    fun tearDown() {
        // Their flows outlive the test otherwise, and fail a later one when the main dispatcher is reset.
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    /** A ViewModel whose state is being watched, as the screen does. */
    protected fun TestScope.viewModel(state: SavedStateHandle = savedState): ProductListViewModel {
        val vm = ProductListViewModel(repository, session, state, dispatcher)
        created += vm
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    /** What process death keeps: a new handle with the saved values only. */
    protected fun SavedStateHandle.afterProcessDeath() = SavedStateHandle(keys().associateWith { get<Any?>(it) })

    protected fun TestScope.waitForSearch() {
        advanceTimeBy(SEARCH_DEBOUNCE_MS)
        runCurrent()
    }

    protected fun ProductListViewModel.names() = state.value.products.map { it.name }

    protected fun input(
        id: String? = null,
        code: String = "",
        name: String = "Sugar 1kg",
        category: String = "Groceries",
        quantity: Int = 10
    ) = ProductInput(
        id = id,
        code = code,
        name = name,
        category = category,
        purchasePriceMinor = 9_000L,
        salesPriceMinor = 11_000L,
        quantity = quantity,
        unit = "pcs",
        lowStockThreshold = 0
    )

    protected fun message(kind: UserMessage.Kind, resId: Int, vararg args: Any): ProductListEffect {
        val text = UiText.StringResource(resId, *args)
        return ProductListEffect.ShowMessage(UserMessage(text, kind))
    }

    protected companion object {
        const val SEARCH_DEBOUNCE_MS = 150L
    }
}
