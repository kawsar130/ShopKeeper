package com.shopkeeper.ui.viewmodel

import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * The product list must read Room once, filter off the main thread, and keep totals independent
 * of the search, without starting a full cloud sync of its own.
 */
class ProductViewModelFlowTest {

    private val subscriptions = AtomicInteger(0)
    private val rows = MutableStateFlow(
        listOf(
            Product(id = "1", code = "101", name = "Miniket Rice 5kg", category = "Groceries", quantity = 2),
            Product(id = "2", code = "102", name = "Soybean Oil 1L", category = "Groceries", quantity = 3),
            Product(id = "3", code = "201", name = "LED Bulb 15W", category = "Electronics", quantity = 4)
        )
    )
    private lateinit var repository: ProductRepository
    private lateinit var viewModel: ProductViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = mockk(relaxed = true)
        every { repository.allProducts } returns flow {
            subscriptions.incrementAndGet()
            emitAll(rows)
        }
        every { repository.syncStatus } returns MutableStateFlow(SyncStatus.Idle)
        val session = mockk<UserSessionRepository>(relaxed = true)
        every { session.currencySymbolFlow } returns flowOf("$")
        every { session.customCategoriesFlow } returns flowOf(emptySet())
        viewModel = ProductViewModel(repository, session)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun <T> awaitValue(block: suspend () -> T): T = runBlocking { withTimeout(5_000) { block() } }

    @Test
    fun `all list state comes from a single Room subscription`() {
        runBlocking {
            val collectors = listOf(
                launch { viewModel.unfilteredProducts.collect {} },
                launch { viewModel.categories.collect {} },
                launch { viewModel.uiState.collect {} }
            )
            awaitValue { viewModel.uiState.first { !it.isLoading } }
            awaitValue { viewModel.categories.first { it.isNotEmpty() } }
            collectors.forEach { it.cancel() }
        }
        assertEquals(1, subscriptions.get())
    }

    @Test
    fun `search filters the list but totals still count every product`() {
        viewModel.onSearchQueryChanged("rice")

        val state = awaitValue { viewModel.uiState.first { it.products.size == 1 } }

        assertEquals("Miniket Rice 5kg", state.products.single().name)
        assertEquals(3, state.stats.totalCount)
    }

    @Test
    fun `loading ends once the first list is ready`() {
        assertEquals(false, awaitValue { viewModel.isLoading.first { !it } })
    }

    @Test
    fun `creating the view model does not start a full cloud sync`() {
        awaitValue { viewModel.uiState.first { !it.isLoading } }
        coVerify(exactly = 0) { repository.syncFromRemote() }
    }
}
