package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Every action of the Categories screen (ADR-0007 part 10), with the repositories faked. */
@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var repository: ProductRepository
    private lateinit var session: UserSessionRepository
    private val products = MutableStateFlow(
        listOf(
            product("1", "Snacks", buying = 100, selling = 150, quantity = 2),
            product("2", " snacks ", buying = 50, selling = 80, quantity = 1),
            product("3", "", buying = 10, selling = 20, quantity = 1)
        )
    )
    private val custom = MutableStateFlow(setOf("Drinks"))
    private val savedState = SavedStateHandle()

    private fun product(id: String, category: String, buying: Long, selling: Long, quantity: Int) = Product(
        id = id,
        code = "10$id",
        name = "Item $id",
        category = category,
        purchasePriceMinor = buying,
        salesPriceMinor = selling,
        quantity = quantity
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk(relaxed = true)
        every { repository.allProducts } returns products
        coEvery { repository.reassignCategory(any(), any()) } returns Result.success(2)
        session = mockk(relaxed = true)
        every { session.customCategoriesFlow } returns custom
        every { session.currencySymbolFlow } returns MutableStateFlow("৳")
    }

    /** Every ViewModel a test made; their scopes are cancelled before the main dispatcher is reset. */
    private val created = mutableListOf<CategoriesViewModel>()

    @After
    fun tearDown() {
        // Their flows outlive the test otherwise, and fail a later one when the main dispatcher is reset.
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    /** A ViewModel whose state is being watched, as the screen does, once it shows the current data. */
    private suspend fun TestScope.viewModel(): CategoriesViewModel {
        val vm = CategoriesViewModel(repository, session, savedState, dispatcher)
        created += vm
        backgroundScope.launch { vm.state.collect {} }
        vm.awaitCatalog()
        return vm
    }

    /** Waits until the state shows the current data. */
    private suspend fun CategoriesViewModel.awaitCatalog() {
        val expected = CategoryGroups.build(products.value, custom.value)
        state.first { it.isLoaded && it.groups == expected }
    }

    private fun CategoriesViewModel.dialog() = state.value.dialog

    private fun CategoriesViewModel.error(): UiText? = when (val dialog = dialog()) {
        is CategoryDialog.Add -> dialog.error
        is CategoryDialog.Rename -> dialog.error
        else -> null
    }

    private fun text(resId: Int) = UiText.StringResource(resId)

    private fun success(resId: Int, vararg args: Any): CategoriesEffect {
        val text = UiText.StringResource(resId, *args)
        return CategoriesEffect.ShowMessage(UserMessage.success(text))
    }

    private fun renamed(count: Int): CategoriesEffect {
        val text = UiText.PluralsResource(R.plurals.category_renamed_success, count, count)
        return CategoriesEffect.ShowMessage(UserMessage.success(text))
    }

    @Test
    fun `categories list General first, merge case variants and total each one`() = runTest(dispatcher) {
        val state = viewModel().state.value

        assertEquals(listOf("General", "Drinks", "Snacks"), state.groups.map { it.name })
        val snacks = state.groups.single { it.name == "Snacks" }
        assertEquals(2, snacks.products.size)
        assertEquals(250L, snacks.buyingTotalMinor)
        assertEquals(380L, snacks.sellingTotalMinor)
        assertEquals("A blank category counts as General", 1, state.groups.first().products.size)
        assertEquals(3, state.productCount)
        assertEquals("৳", state.currencySymbol)
    }

    @Test
    fun `choosing a category or a product shows it on the product list`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(CategoriesAction.CategoryChosen("Snacks"))
            assertEquals(CategoriesEffect.ShowOnProductList("Snacks"), awaitItem())

            vm.onAction(CategoriesAction.ProductChosen(products.value.first()))
            assertEquals(CategoriesEffect.ShowOnProductList("Snacks", "101"), awaitItem())
        }
    }

    @Test
    fun `adding checks the name and saves a new category`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.AddClicked)
        assertEquals(CategoryDialog.Add(input = "", error = null), vm.dialog())

        vm.onAction(CategoriesAction.InputChanged(" drinks "))
        vm.onAction(CategoriesAction.DialogConfirmed)
        assertEquals(text(R.string.category_name_exists_error), vm.error())

        vm.onAction(CategoriesAction.InputChanged(" Bakery "))
        assertNull("Typing clears the error", vm.error())
        vm.onAction(CategoriesAction.DialogConfirmed)

        assertNull(vm.dialog())
        coVerify { session.saveCustomCategory("Bakery") }
    }

    @Test
    fun `General and All cannot be added again under their names in another language`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.AddClicked)

        vm.onAction(CategoriesAction.InputChanged(" সাধারণ "))
        vm.onAction(CategoriesAction.DialogConfirmed)
        assertEquals(text(R.string.category_name_exists_error), vm.error())

        listOf("সব", "todos").forEach { all ->
            vm.onAction(CategoriesAction.InputChanged(all))
            vm.onAction(CategoriesAction.DialogConfirmed)
            assertEquals(all, text(R.string.category_name_reserved), vm.error())
        }
        coVerify(exactly = 0) { session.saveCustomCategory(any()) }
    }

    @Test
    fun `renaming to General in Bangla merges into General`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.RenameClicked("Snacks"))
        vm.onAction(CategoriesAction.InputChanged("সাধারণ"))
        assertTrue((vm.dialog() as CategoryDialog.Rename).mergesInto)

        vm.onAction(CategoriesAction.DialogConfirmed)

        coVerify { repository.reassignCategory("Snacks", "General") }
        coVerify { session.renameCustomCategory("Snacks", "General") }
    }

    @Test
    fun `a category already stored under a reserved name can be left unchanged`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.RenameClicked("সব"))

        vm.onAction(CategoriesAction.DialogConfirmed)

        assertNull("Closed, without an error", vm.dialog())
        coVerify(exactly = 0) { repository.reassignCategory(any(), any()) }
    }

    @Test
    fun `General cannot be renamed, not even from a dialog an older version saved`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.RenameClicked("General"))
        assertNull(vm.dialog())

        vm.onAction(CategoriesAction.RenameClicked("Snacks"))
        vm.onAction(CategoriesAction.InputChanged("Treats"))
        savedState["categories_dialog_subject"] = "General"
        vm.onAction(CategoriesAction.DialogConfirmed)

        assertNull(vm.dialog())
        coVerify(exactly = 0) { repository.reassignCategory(any(), any()) }
    }

    @Test
    fun `renaming moves the products, keeps the filter in step and says how many moved`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.RenameClicked("Snacks"))
        assertEquals(CategoryDialog.Rename("Snacks", "Snacks", error = null, mergesInto = false), vm.dialog())

        vm.onAction(CategoriesAction.InputChanged("Drinks"))
        val merging = vm.dialog() as CategoryDialog.Rename
        assertTrue("Renaming onto another category warns that it merges", merging.mergesInto)

        vm.effects.test {
            vm.onAction(CategoriesAction.InputChanged(" Treats "))
            vm.onAction(CategoriesAction.DialogConfirmed)
            assertEquals(CategoriesEffect.CategoryRenamed("Snacks", "Treats"), awaitItem())
            assertEquals(renamed(2), awaitItem())
        }
        coVerify { repository.reassignCategory("Snacks", "Treats") }
        coVerify { session.renameCustomCategory("Snacks", "Treats") }
        assertNull(vm.dialog())
    }

    @Test
    fun `a rename to nothing, to All or to the same name changes nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.RenameClicked("Snacks"))

        vm.onAction(CategoriesAction.InputChanged("  "))
        vm.onAction(CategoriesAction.DialogConfirmed)
        assertEquals(text(R.string.category_name_empty_error), vm.error())

        vm.onAction(CategoriesAction.InputChanged("all"))
        vm.onAction(CategoriesAction.DialogConfirmed)
        assertEquals(text(R.string.category_name_reserved), vm.error())

        vm.onAction(CategoriesAction.InputChanged("Snacks"))
        vm.onAction(CategoriesAction.DialogConfirmed)
        assertNull(vm.dialog())
        coVerify(exactly = 0) { repository.reassignCategory(any(), any()) }
    }

    @Test
    fun `deleting moves the products to the chosen category and clears the filter`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.DeleteClicked("Snacks"))
        val dialog = vm.dialog() as CategoryDialog.Delete
        assertEquals(2, dialog.productCount)
        assertEquals(listOf("General", "Drinks"), dialog.targets)
        assertEquals("General", dialog.target)

        vm.onAction(CategoriesAction.DeleteTargetChosen("Drinks"))
        vm.effects.test {
            vm.onAction(CategoriesAction.DialogConfirmed)
            assertEquals(CategoriesEffect.CategoryDeleted("Snacks"), awaitItem())
            assertEquals(
                CategoriesEffect.ShowMessage(
                    UserMessage.success(UiText.PluralsResource(R.plurals.category_deleted_reassigned, 2, 2, "Drinks"))
                ),
                awaitItem()
            )
        }
        coVerify { repository.reassignCategory("Snacks", "Drinks") }
        coVerify { session.deleteCustomCategory("Snacks") }
    }

    @Test
    fun `deleting into General names General in the app language`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.DeleteClicked("Snacks"))
        vm.effects.test {
            vm.onAction(CategoriesAction.DialogConfirmed)
            assertEquals(CategoriesEffect.CategoryDeleted("Snacks"), awaitItem())
            val general = UiText.StringResource(R.string.category_default_general)
            assertEquals(
                CategoriesEffect.ShowMessage(
                    UserMessage.success(UiText.PluralsResource(R.plurals.category_deleted_reassigned, 2, 2, general))
                ),
                awaitItem()
            )
        }
        coVerify { repository.reassignCategory("Snacks", "General") }
    }

    @Test
    fun `deleting an empty category says it was deleted`() = runTest(dispatcher) {
        coEvery { repository.reassignCategory(any(), any()) } returns Result.success(0)
        val vm = viewModel()
        vm.onAction(CategoriesAction.DeleteClicked("Drinks"))
        assertEquals(0, (vm.dialog() as CategoryDialog.Delete).productCount)

        vm.effects.test {
            vm.onAction(CategoriesAction.DialogConfirmed)
            assertEquals(CategoriesEffect.CategoryDeleted("Drinks"), awaitItem())
            assertEquals(success(R.string.category_deleted_success), awaitItem())
        }
    }

    @Test
    fun `the General category cannot be deleted`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(CategoriesAction.DeleteClicked(" general "))
            vm.onAction(CategoriesAction.DialogConfirmed)
            val message = (awaitItem() as CategoriesEffect.ShowMessage).message
            assertEquals(UserMessage.Kind.Error, message.kind)
            assertEquals(R.string.category_cannot_delete_general, (message.text as UiText.StringResource).resId)
        }
        coVerify(exactly = 0) { repository.reassignCategory(any(), any()) }
    }

    @Test
    fun `dismissing a dialog changes nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(CategoriesAction.DeleteClicked("Snacks"))
        vm.onAction(CategoriesAction.DialogDismissed)
        vm.onAction(CategoriesAction.DialogConfirmed)

        assertNull(vm.dialog())
        coVerify(exactly = 0) { repository.reassignCategory(any(), any()) }
    }

    @Test
    fun `an open dialog and its text survive the process being recreated`() = runTest(dispatcher) {
        viewModel().apply {
            onAction(CategoriesAction.RenameClicked("Snacks"))
            onAction(CategoriesAction.InputChanged("Treats"))
        }

        // What Android restores: a new handle built from the saved values.
        val restored = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any?>(it) })
        val recreated = CategoriesViewModel(repository, session, restored, dispatcher).also { created += it }
        backgroundScope.launch { recreated.state.collect {} }
        recreated.awaitCatalog()

        assertEquals(CategoryDialog.Rename("Snacks", "Treats", error = null, mergesInto = false), recreated.dialog())
    }

    @Test
    fun `before the data loads, nothing is drawn, no dialog shows and confirming does nothing`() = runTest(dispatcher) {
        every { repository.allProducts } returns flow { awaitCancellation() }
        val vm = CategoriesViewModel(repository, session, savedState, dispatcher).also { created += it }
        backgroundScope.launch { vm.state.collect {} }

        vm.onAction(CategoriesAction.DeleteClicked("Snacks"))
        assertFalse(vm.state.value.isLoaded)
        assertNull("A delete dialog would show 0 products", vm.dialog())

        vm.onAction(CategoriesAction.DialogConfirmed)
        coVerify(exactly = 0) { repository.reassignCategory(any(), any()) }
    }

    @Test
    fun `confirming a merge moves the products into the existing category`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(CategoriesAction.RenameClicked("Snacks"))
            vm.onAction(CategoriesAction.InputChanged("drinks"))
            vm.onAction(CategoriesAction.DialogConfirmed)
            assertEquals(CategoriesEffect.CategoryRenamed("Snacks", "drinks"), awaitItem())
            assertEquals(renamed(2), awaitItem())
        }
        coVerify { repository.reassignCategory("Snacks", "drinks") }
    }

    @Test
    fun `the list follows the data`() = runTest(dispatcher) {
        val vm = viewModel()
        custom.value = setOf("Drinks", "Bakery")
        products.value = emptyList()
        vm.awaitCatalog()

        assertEquals(listOf("General", "Bakery", "Drinks"), vm.state.value.groups.map { it.name })
        assertEquals(0, vm.state.value.productCount)
    }
}
