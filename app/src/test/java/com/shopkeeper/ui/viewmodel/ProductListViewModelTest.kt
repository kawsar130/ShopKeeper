package com.shopkeeper.ui.viewmodel

import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import io.mockk.coVerify
import io.mockk.every
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The product list's reading, search, filter and process death (ADR-0007 part 10), with the
 * repository mocked. The list reads Room once, filters on the injected dispatcher, keeps its totals
 * independent of the search, and starts no cloud sync of its own. The form and deleting are in
 * [ProductListFormTest].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProductListViewModelTest : ProductListViewModelFixture() {

    // Reading the list

    @Test
    fun `all list state comes from a single Room subscription`() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }

        assertFalse(vm.state.value.isLoading)
        assertEquals(1, subscriptions.get())
    }

    @Test
    fun `loading ends once the first list is ready`() = runTest(dispatcher) {
        val room = MutableSharedFlow<List<Product>>()
        every { repository.allProducts } returns room
        val vm = viewModel()
        assertTrue(vm.state.value.isLoading)

        room.emit(listOf(rice))

        assertFalse(vm.state.value.isLoading)
        assertEquals(listOf(rice), vm.state.value.products)
    }

    @Test
    fun `the state shows the shop's totals, chips, counts, currency and sync`() = runTest(dispatcher) {
        syncStatus.value = SyncStatus.Syncing
        val state = viewModel().state.value

        assertEquals(listOf(rice, oil, bulb), state.products)
        assertEquals(InventoryStats(3, 1, 72_000L, 84_000L), state.stats)
        assertEquals(listOf("All", "Electronics", "Groceries", "Snacks"), state.categories)
        assertEquals(mapOf("Groceries" to 2, "Electronics" to 1), state.categoryCounts)
        assertEquals(1008, state.nextProductNumber)
        assertEquals("৳", state.currencySymbol)
        assertEquals(SyncStatus.Syncing, state.syncStatus)
        assertTrue("A running sync is a download", state.isDownloading)
        assertFalse(state.isFiltered)
        assertNull(state.form)
        assertNull(state.pendingDelete)
    }

    @Test
    fun `a shop never downloaded here shows as downloading whatever the sync status says`() = runTest(dispatcher) {
        // A background push reports success before the first download of a newly opened shop arrives.
        syncStatus.value = SyncStatus.Success(timestamp = 0L)
        firstDownloadPending.value = true
        val vm = viewModel()

        assertTrue(vm.state.value.isDownloading)

        firstDownloadPending.value = false

        assertFalse(vm.state.value.isDownloading)
    }

    @Test
    fun `creating the view model does not start a full cloud sync`() = runTest(dispatcher) {
        viewModel()
        coVerify(exactly = 0) { repository.syncFromRemote() }
    }

    @Test
    fun `refresh downloads the shop's products`() = runTest(dispatcher) {
        viewModel().onAction(ProductListAction.RefreshClicked)
        coVerify(exactly = 1) { repository.syncFromRemote() }
    }

    // Search and filter

    @Test
    fun `search filters the list but totals still count every product`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onAction(ProductListAction.SearchChanged("rice"))
        waitForSearch()

        assertEquals(listOf("Miniket Rice 5kg"), vm.names())
        assertEquals(3, vm.state.value.stats.totalCount)
        assertTrue(vm.state.value.isFiltered)
    }

    @Test
    fun `the field shows typing at once, and the list follows when typing pauses`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onAction(ProductListAction.SearchChanged("bulb"))
        assertEquals("bulb", vm.state.value.searchQuery)
        advanceTimeBy(SEARCH_DEBOUNCE_MS - 1)
        runCurrent()
        assertEquals(3, vm.state.value.products.size)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("LED Bulb 15W"), vm.names())
    }

    @Test
    fun `clearing the search applies at once`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.SearchChanged("bulb"))
        waitForSearch()

        vm.onAction(ProductListAction.SearchChanged(""))

        assertEquals(3, vm.state.value.products.size)
    }

    @Test
    fun `choosing a category filters the list`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onAction(ProductListAction.CategorySelected("Electronics"))

        assertEquals("Electronics", vm.state.value.selectedCategory)
        assertEquals(listOf("LED Bulb 15W"), vm.names())
        assertTrue(vm.state.value.isFiltered)
    }

    @Test
    fun `clearing filters shows every product again`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.CategorySelected("Electronics"))
        vm.onAction(ProductListAction.SearchChanged("rice"))
        waitForSearch()
        assertEquals(emptyList<String>(), vm.names())

        vm.onAction(ProductListAction.ClearFilters)

        assertEquals("", vm.state.value.searchQuery)
        assertEquals(CatalogRules.ALL_CATEGORIES, vm.state.value.selectedCategory)
        assertEquals(3, vm.state.value.products.size)
    }

    @Test
    fun `filters reset when the shop empties`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.CategorySelected("Groceries"))
        vm.onAction(ProductListAction.SearchChanged("oil"))
        waitForSearch()

        rows.value = emptyList()

        assertEquals("", vm.state.value.searchQuery)
        assertEquals(CatalogRules.ALL_CATEGORIES, vm.state.value.selectedCategory)
        assertFalse(vm.state.value.isFiltered)
    }

    @Test
    fun `the list's category filter follows a rename and drops a deleted category`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.CategorySelected("Snacks"))

        vm.onAction(ProductListAction.CategoryRenamed(" snacks ", " Treats "))
        assertEquals("Treats", vm.state.value.selectedCategory)

        vm.onAction(ProductListAction.CategoryRenamed("Drinks", "Beverages")) // another category: the filter stays
        assertEquals("Treats", vm.state.value.selectedCategory)

        vm.onAction(ProductListAction.CategoryDeleted("Drinks"))
        assertEquals("Treats", vm.state.value.selectedCategory)
        vm.onAction(ProductListAction.CategoryDeleted("TREATS"))
        assertEquals(CatalogRules.ALL_CATEGORIES, vm.state.value.selectedCategory)
    }

    @Test
    fun `showing a product from Categories filters to its category and searches its code`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onAction(ProductListAction.ShowOnList(category = "Groceries", code = "102"))
        waitForSearch()

        assertEquals("Groceries", vm.state.value.selectedCategory)
        assertEquals("102", vm.state.value.searchQuery)
        assertEquals(listOf("Soybean Oil 1L"), vm.names())
    }

    @Test
    fun `showing a category from Categories filters to it`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onAction(ProductListAction.ShowOnList(category = "Electronics", code = null))

        assertEquals("Electronics", vm.state.value.selectedCategory)
        assertEquals(listOf("LED Bulb 15W"), vm.names())
    }

    // Process death

    @Test
    fun `the filter and the search survive the process being recreated`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.CategorySelected("Groceries"))
        vm.onAction(ProductListAction.SearchChanged("oil"))

        val recreated = viewModel(savedState.afterProcessDeath())
        waitForSearch()

        assertEquals("Groceries", recreated.state.value.selectedCategory)
        assertEquals("oil", recreated.state.value.searchQuery)
        assertEquals(listOf("Soybean Oil 1L"), recreated.names())
    }

    @Test
    fun `an open edit form survives the process being recreated`() = runTest(dispatcher) {
        viewModel().onAction(ProductListAction.EditClicked(bulb))

        val recreated = viewModel(savedState.afterProcessDeath())

        assertEquals(ProductFormState(product = bulb), recreated.state.value.form)
    }

    @Test
    fun `an open add form survives the process being recreated`() = runTest(dispatcher) {
        viewModel().onAction(ProductListAction.AddClicked)

        val recreated = viewModel(savedState.afterProcessDeath())

        assertEquals(ProductFormState(product = null), recreated.state.value.form)
    }

    @Test
    fun `a pending delete survives the process being recreated and can be confirmed`() = runTest(dispatcher) {
        viewModel().onAction(ProductListAction.DeleteClicked(rice))

        val recreated = viewModel(savedState.afterProcessDeath())
        assertEquals(rice, recreated.state.value.pendingDelete)

        recreated.onAction(ProductListAction.DeleteConfirmed)
        coVerify(exactly = 1) { repository.deleteProduct(rice) }
    }

    @Test
    fun `a product deleted elsewhere while its dialogs are open closes them`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.EditClicked(oil))
        vm.onAction(ProductListAction.DeleteClicked(oil))

        rows.value = listOf(rice, bulb)

        assertNull(vm.state.value.form)
        assertNull(vm.state.value.pendingDelete)
        vm.onAction(ProductListAction.DeleteConfirmed)
        coVerify(exactly = 0) { repository.deleteProduct(any()) }
    }
}
