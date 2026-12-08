package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.testing.invoke
import app.cash.turbine.test
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.repository.ProductCodeTakenException
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.navigation.Destination
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// The shop the tests share: three products in Room.

private val rice = Product(
    id = "1",
    code = "101",
    name = "Miniket Rice 5kg",
    category = "Groceries",
    purchasePriceMinor = 36_000L,
    salesPriceMinor = 42_050L,
    quantity = 2,
    unit = "kg",
    lowStockThreshold = 5
)

/** [rice] as the form shows it: prices as the user would type them. */
private val riceDraft = ProductDraft(
    name = "Miniket Rice 5kg",
    code = "101",
    category = "Groceries",
    buyingPriceText = "360",
    sellingPriceText = "420.50",
    quantityText = "2",
    unit = "kg",
    isLowStockAlertOn = true,
    lowStockThreshold = 5
)

/** No Buying Price, no low-stock alert, and oversold (sales merged from several phones). */
private val oil = Product(
    id = "2",
    code = "102",
    name = "Soybean Oil 1L",
    category = "Groceries",
    salesPriceMinor = 19_500L,
    quantity = -3,
    unit = "L"
)
private val bulb = Product(id = "3", code = "#1007", name = "LED Bulb 15W", category = "Electronics", quantity = 4)

/** The product a complete new-product form saves: the next code after #1007 is #1008. */
private val sugar = Product(
    code = "#1008",
    name = "Sugar 1kg",
    category = "Baking",
    purchasePriceMinor = 9_000L,
    salesPriceMinor = 11_000L,
    quantity = 10,
    unit = "kg",
    lowStockThreshold = 2
)

/**
 * Every action and effect of the product form (ADR-0007 part 10), with the repositories mocked.
 * Robolectric because `toRoute` reads the product id through an Android `Bundle`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProductFormViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val rows = MutableStateFlow(listOf(rice, oil, bulb))
    private val custom = MutableStateFlow(setOf("Snacks"))
    private lateinit var repository: ProductRepository
    private lateinit var session: UserSessionRepository
    private val created = mutableListOf<ProductFormViewModel>()
    private val comingSoon = ProductFormEffect.ShowMessage(
        UserMessage(UiText.StringResource(R.string.barcode_scanner_coming_soon), UserMessage.Kind.Info)
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk(relaxed = true)
        every { repository.allProducts } returns rows
        coEvery { repository.addProduct(any()) } answers { Result.success(firstArg()) }
        coEvery { repository.updateProduct(any()) } answers { Result.success(firstArg()) }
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

    /** The form's arguments when adding, as navigation passes them. */
    private fun addHandle() = SavedStateHandle(route = Destination.ProductForm())

    /** The form's arguments when editing product [id]. */
    private fun editHandle(id: String) = SavedStateHandle(route = Destination.ProductForm(productId = id))

    /** What process death keeps: a new handle with the saved values only. */
    private fun SavedStateHandle.afterProcessDeath() = SavedStateHandle(keys().associateWith { get<Any?>(it) })

    /** Room answers only when the returned deferred completes. */
    private fun roomAnswersLater(): CompletableDeferred<Unit> {
        val answer = CompletableDeferred<Unit>()
        every { repository.allProducts } returns flow {
            answer.await()
            emitAll(rows)
        }
        return answer
    }

    /** A ViewModel whose state is being watched, as the screen does. */
    private fun TestScope.viewModel(handle: SavedStateHandle = addHandle()): ProductFormViewModel {
        val vm = ProductFormViewModel(repository, session, handle)
        created += vm
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    private fun ProductFormViewModel.fill(name: String = "Sugar 1kg", buying: String = "90", selling: String = "110") {
        onAction(ProductFormAction.NameChanged(name))
        onAction(ProductFormAction.BuyingPriceChanged(buying))
        onAction(ProductFormAction.SellingPriceChanged(selling))
    }

    private fun text(id: Int, vararg args: Any) = UiText.StringResource(id, *args)

    // Opening the form

    @Test
    fun `adding starts with an empty form and the next code`() = runTest(dispatcher) {
        val state = viewModel().state.value

        assertFalse(state.isEditing)
        assertFalse(state.isLoading)
        assertEquals(ProductDraft(), state.draft)
        assertEquals("1008", state.nextCode)
        assertEquals(emptyMap<ProductField, UiText>(), state.fieldErrors)
        assertNull(state.formError)
        assertFalse(state.isSaving)
    }

    @Test
    fun `editing fills the form with the product, prices as typed`() = runTest(dispatcher) {
        val state = viewModel(editHandle("1")).state.value

        assertTrue(state.isEditing)
        assertFalse(state.isLoading)
        assertEquals(riceDraft, state.draft)
    }

    @Test
    fun `no Buying Price or alert shows an empty Buying Price and the alert off`() = runTest(dispatcher) {
        val draft = viewModel(editHandle("2")).state.value.draft

        assertEquals("", draft.buyingPriceText)
        assertEquals("195", draft.sellingPriceText)
        assertEquals("-3", draft.quantityText)
        assertFalse(draft.isLowStockAlertOn)
        assertEquals(ProductDraft.DEFAULT_LOW_STOCK_THRESHOLD, draft.lowStockThreshold)
    }

    @Test
    fun `editing shows progress until the product is read, and save does nothing meanwhile`() = runTest(dispatcher) {
        val roomAnswers = roomAnswersLater()
        val vm = viewModel(editHandle("1"))

        assertTrue(vm.state.value.isLoading)
        assertEquals(ProductDraft(), vm.state.value.draft)
        vm.onAction(ProductFormAction.SaveClicked)

        roomAnswers.complete(Unit)
        assertFalse(vm.state.value.isLoading)
        assertEquals(riceDraft, vm.state.value.draft)
        assertFalse(vm.state.value.isSaving)
        coVerify(exactly = 0) { repository.updateProduct(any()) }
    }

    @Test
    fun `editing a product that is gone closes the form`() = runTest(dispatcher) {
        val vm = viewModel(editHandle("99"))

        vm.effects.test { assertEquals(ProductFormEffect.ProductGone, awaitItem()) }
    }

    // Typing

    @Test
    fun `typing updates the draft and writes it to the saved state`() = runTest(dispatcher) {
        val handle = addHandle()
        val vm = viewModel(handle)

        vm.onAction(ProductFormAction.NameChanged("Sugar"))
        vm.onAction(ProductFormAction.CodeChanged("SUG-1"))
        vm.onAction(ProductFormAction.CategorySelected("Groceries"))
        vm.onAction(ProductFormAction.BuyingPriceChanged("90"))
        vm.onAction(ProductFormAction.SellingPriceChanged("110"))
        vm.onAction(ProductFormAction.QuantityChanged("12"))
        vm.onAction(ProductFormAction.UnitSelected("kg"))
        vm.onAction(ProductFormAction.LowStockAlertSwitched(true))
        vm.onAction(ProductFormAction.LowStockThresholdChanged(3))

        val expected = ProductDraft(
            name = "Sugar",
            code = "SUG-1",
            category = "Groceries",
            buyingPriceText = "90",
            sellingPriceText = "110",
            quantityText = "12",
            unit = "kg",
            isLowStockAlertOn = true,
            lowStockThreshold = 3
        )
        assertEquals(expected, vm.state.value.draft)
        assertEquals(expected, ProductDraft.restoreFrom(handle))
    }

    @Test
    fun `a half-filled new product survives the process being recreated`() = runTest(dispatcher) {
        val handle = addHandle()
        viewModel(handle).apply {
            onAction(ProductFormAction.NameChanged("Sugar"))
            onAction(ProductFormAction.BuyingPriceChanged("90"))
            onAction(ProductFormAction.LowStockAlertSwitched(true))
        }

        val state = viewModel(handle.afterProcessDeath()).state.value
        assertEquals(ProductDraft(name = "Sugar", buyingPriceText = "90", isLowStockAlertOn = true), state.draft)
        assertFalse(state.isEditing)
    }

    @Test
    fun `a half-filled edit survives the process being recreated and is not reloaded over`() = runTest(dispatcher) {
        val handle = editHandle("1")
        viewModel(handle).apply {
            onAction(ProductFormAction.NameChanged("Rice 10"))
            onAction(ProductFormAction.SellingPriceChanged(""))
            onAction(ProductFormAction.UnitSelected("bag"))
        }

        val recreated = viewModel(handle.afterProcessDeath())
        val state = recreated.state.value
        assertTrue(state.isEditing)
        assertFalse(state.isLoading)
        assertEquals(riceDraft.copy(name = "Rice 10", sellingPriceText = "", unit = "bag"), state.draft)

        recreated.onAction(ProductFormAction.SellingPriceChanged("450"))
        recreated.onAction(ProductFormAction.SaveClicked)
        coVerify { repository.updateProduct(rice.copy(name = "Rice 10", salesPriceMinor = 45_000L, unit = "bag")) }
    }

    // Saving

    @Test
    fun `a refused save shows each field's error and writes nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductFormAction.CodeChanged("101"))

        vm.effects.test {
            vm.onAction(ProductFormAction.SaveClicked)
            expectNoEvents()
        }

        val state = vm.state.value
        assertEquals(
            mapOf(
                ProductField.Name to text(R.string.name_required_error),
                ProductField.SellingPrice to text(R.string.selling_price_required_error),
                ProductField.Code to text(R.string.error_product_code_taken, "101")
            ),
            state.fieldErrors
        )
        assertEquals(text(R.string.form_fix_errors_message), state.formError)
        assertFalse(state.isSaving)
        coVerify(exactly = 0) { repository.addProduct(any()) }
        coVerify(exactly = 0) { session.saveCustomCategory(any()) }
    }

    @Test
    fun `editing a field clears its error and the message above the fields`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductFormAction.SaveClicked)

        vm.onAction(ProductFormAction.NameChanged("Tea"))

        val sellingPriceOnly = mapOf(ProductField.SellingPrice to text(R.string.selling_price_required_error))
        assertEquals(sellingPriceOnly, vm.state.value.fieldErrors)
        assertNull(vm.state.value.formError)
    }

    @Test
    fun `a change to a field without an error keeps the other errors`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductFormAction.SaveClicked)
        val errors = vm.state.value.fieldErrors

        vm.onAction(ProductFormAction.UnitSelected("kg"))
        assertEquals(errors, vm.state.value.fieldErrors)
        assertNull(vm.state.value.formError)

        vm.onAction(ProductFormAction.QuantityChanged("4"))
        assertEquals(errors, vm.state.value.fieldErrors)
    }

    @Test
    fun `a valid new product is added, its category kept, and the form closes`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fill(name = " Sugar 1kg ")
        vm.onAction(ProductFormAction.CategorySelected("Baking"))
        vm.onAction(ProductFormAction.QuantityChanged("10"))
        vm.onAction(ProductFormAction.UnitSelected("kg"))
        vm.onAction(ProductFormAction.LowStockAlertSwitched(true))
        vm.onAction(ProductFormAction.LowStockThresholdChanged(2))

        vm.effects.test {
            vm.onAction(ProductFormAction.SaveClicked)
            assertEquals(ProductFormEffect.Saved(isNew = true), awaitItem())
        }
        coVerify(exactly = 1) { repository.addProduct(sugar) }
        coVerify { session.saveCustomCategory("Baking") }
        coVerify(exactly = 0) { repository.updateProduct(any()) }
    }

    @Test
    fun `a valid edit updates the product and the form closes`() = runTest(dispatcher) {
        val vm = viewModel(editHandle("1"))
        vm.onAction(ProductFormAction.NameChanged("Miniket Rice 10kg"))

        vm.effects.test {
            vm.onAction(ProductFormAction.SaveClicked)
            assertEquals(ProductFormEffect.Saved(isNew = false), awaitItem())
        }
        coVerify(exactly = 1) { repository.updateProduct(rice.copy(name = "Miniket Rice 10kg")) }
        coVerify(exactly = 0) { repository.addProduct(any()) }
    }

    @Test
    fun `an oversold product can be saved with its stock as it is`() = runTest(dispatcher) {
        val vm = viewModel(editHandle("2"))
        vm.onAction(ProductFormAction.NameChanged("Soybean Oil 2L"))

        vm.onAction(ProductFormAction.SaveClicked)

        coVerify(exactly = 1) { repository.updateProduct(oil.copy(name = "Soybean Oil 2L")) }
    }

    @Test
    fun `a product deleted while it is edited closes the form on save, writing nothing`() = runTest(dispatcher) {
        val vm = viewModel(editHandle("2"))
        rows.value = listOf(rice, bulb)

        vm.effects.test {
            vm.onAction(ProductFormAction.SaveClicked)
            assertEquals(ProductFormEffect.ProductGone, awaitItem())
        }
        coVerify(exactly = 0) { repository.updateProduct(any()) }
        coVerify(exactly = 0) { repository.addProduct(any()) }
    }

    @Test
    fun `a save made before Room answers waits for the list, then uses its next code`() = runTest(dispatcher) {
        val roomAnswers = roomAnswersLater()
        val vm = viewModel()
        vm.fill()

        vm.onAction(ProductFormAction.SaveClicked)
        coVerify(exactly = 0) { repository.addProduct(any()) }

        vm.effects.test {
            roomAnswers.complete(Unit)
            assertEquals(ProductFormEffect.Saved(isNew = true), awaitItem())
        }
        coVerify(exactly = 1) { repository.addProduct(match { it.code == "#1008" && it.name == "Sugar 1kg" }) }
    }

    @Test
    fun `a code another phone took first is shown on the code field and above the fields`() = runTest(dispatcher) {
        coEvery { repository.addProduct(any()) } returns Result.failure(ProductCodeTakenException("555"))
        val vm = viewModel()
        vm.fill()
        vm.onAction(ProductFormAction.CodeChanged("555"))

        vm.effects.test {
            vm.onAction(ProductFormAction.SaveClicked)
            expectNoEvents()
        }

        val taken = text(R.string.error_product_code_taken, "555")
        assertEquals(mapOf(ProductField.Code to taken), vm.state.value.fieldErrors)
        assertEquals(taken, vm.state.value.formError)
        assertFalse(vm.state.value.isSaving)
        coVerify(exactly = 0) { session.saveCustomCategory(any()) }
    }

    @Test
    fun `any other failed save says why above the fields`() = runTest(dispatcher) {
        coEvery { repository.addProduct(any()) } returns Result.failure(IllegalStateException("disk full"))
        val vm = viewModel()
        vm.fill()

        vm.effects.test {
            vm.onAction(ProductFormAction.SaveClicked)
            expectNoEvents()
        }

        assertEquals(text(R.string.product_toast_save_failed, "disk full"), vm.state.value.formError)
        assertEquals(emptyMap<ProductField, UiText>(), vm.state.value.fieldErrors)
        assertFalse(vm.state.value.isSaving)
        coVerify(exactly = 0) { session.saveCustomCategory(any()) }
    }

    @Test
    fun `a failure without a message still says the save failed`() = runTest(dispatcher) {
        coEvery { repository.updateProduct(any()) } returns Result.failure(IllegalStateException())
        val vm = viewModel(editHandle("1"))

        vm.onAction(ProductFormAction.SaveClicked)

        assertEquals(text(R.string.product_toast_save_failed, ""), vm.state.value.formError)
    }

    @Test
    fun `a second tap on save while saving writes nothing more`() = runTest(dispatcher) {
        val saving = CompletableDeferred<Result<Product>>()
        coEvery { repository.addProduct(any()) } coAnswers { saving.await() }
        val vm = viewModel()
        vm.fill()

        vm.effects.test {
            vm.onAction(ProductFormAction.SaveClicked)
            assertTrue(vm.state.value.isSaving)
            assertNull(vm.state.value.formError)
            vm.onAction(ProductFormAction.SaveClicked)

            saving.complete(Result.success(rice))
            assertEquals(ProductFormEffect.Saved(isNew = true), awaitItem())
            expectNoEvents()
        }
        coVerify(exactly = 1) { repository.addProduct(any()) }
    }

    @Test
    fun `a failed save can be tried again`() = runTest(dispatcher) {
        coEvery { repository.addProduct(any()) } returns Result.failure(IllegalStateException("offline"))
        val vm = viewModel()
        vm.fill()
        vm.onAction(ProductFormAction.SaveClicked)

        coEvery { repository.addProduct(any()) } answers { Result.success(firstArg()) }
        vm.effects.test {
            vm.onAction(ProductFormAction.SaveClicked)
            assertEquals(ProductFormEffect.Saved(isNew = true), awaitItem())
        }
        coVerify(exactly = 2) { repository.addProduct(any()) }
    }

    // Other actions

    @Test
    fun `a category made in the picker is selected and kept`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onAction(ProductFormAction.CategoryCreated("Baking"))

        assertEquals("Baking", vm.state.value.draft.category)
        coVerify(exactly = 1) { session.saveCustomCategory("Baking") }
    }

    @Test
    fun `the barcode scanner says it is coming soon`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ProductFormAction.ScanBarcodeClicked)
            assertEquals(comingSoon, awaitItem())
        }
    }

    @Test
    fun `a message sent while nothing is watching waits for the screen`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductFormAction.ScanBarcodeClicked) // no collector yet, as during a rotation

        vm.effects.test { assertEquals(comingSoon, awaitItem()) }
    }

    @Test
    fun `prices are read with the app language's decimal separator`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fill(buying = "", selling = "1.500")
        assertEquals(150L, vm.state.value.profit.profitMinor)

        vm.onAction(ProductFormAction.DecimalSeparatorKnown(','))
        assertEquals(150_000L, vm.state.value.profit.profitMinor)

        vm.onAction(ProductFormAction.SaveClicked)
        coVerify { repository.addProduct(match { it.salesPriceMinor == 150_000L }) }
    }

    @Test
    fun `an edit saved unchanged in Spanish keeps the prices it was opened with`() = runTest(dispatcher) {
        val vm = viewModel(editHandle("1"))
        vm.onAction(ProductFormAction.DecimalSeparatorKnown(','))

        vm.onAction(ProductFormAction.SaveClicked)

        coVerify(exactly = 1) { repository.updateProduct(rice) }
    }

    // What the form shows

    @Test
    fun `the profit line follows the prices typed, and only selling below buying is a loss`() = runTest(dispatcher) {
        val vm = viewModel()
        val cases = listOf(
            Triple("", "", ProfitPreview()) to false,
            Triple("200", "150", ProfitPreview(profitMinor = -5_000L, markupPercent = -25.0)) to true,
            Triple("200", "200", ProfitPreview(profitMinor = 0L, markupPercent = 0.0, isBreakEven = true)) to false,
            Triple("200", "250", ProfitPreview(profitMinor = 5_000L, markupPercent = 25.0)) to false,
            Triple("", "250", ProfitPreview(profitMinor = 25_000L, markupPercent = 100.0)) to false,
            Triple("100", "abc", ProfitPreview(profitMinor = -10_000L, markupPercent = -100.0)) to true
        )
        cases.forEach { (prices, isLoss) ->
            val (buying, selling, expected) = prices
            vm.fill(buying = buying, selling = selling)
            assertEquals("buying '$buying', selling '$selling'", expected, vm.state.value.profit)
            assertEquals("loss: buying '$buying', selling '$selling'", isLoss, vm.state.value.profit.isLoss)
        }
    }

    @Test
    fun `the form shows the currency, the categories with their counts, and the next code`() = runTest(dispatcher) {
        val state = viewModel().state.value

        assertEquals("৳", state.currencySymbol)
        assertEquals(listOf("All", "Electronics", "Groceries", "Snacks"), state.categories)
        assertEquals(mapOf("Groceries" to 2, "Electronics" to 1), state.categoryCounts)
        assertEquals("1008", state.nextCode)
    }

    @Test
    fun `the categories and next code follow the shop`() = runTest(dispatcher) {
        val vm = viewModel()

        custom.value = setOf("Snacks", "Baking")
        rows.value = rows.value + Product(id = "4", code = "2000", name = "Tea", category = "Drinks")

        val state = vm.state.value
        assertEquals(listOf("All", "Baking", "Drinks", "Electronics", "Groceries", "Snacks"), state.categories)
        assertEquals(1, state.categoryCounts["Drinks"])
        assertEquals("2001", state.nextCode)
    }
}
