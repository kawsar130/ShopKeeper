package com.shopkeeper.ui.viewmodel

import androidx.navigation.testing.invoke
import app.cash.turbine.test
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.util.UiText
import io.mockk.coVerify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Opening the product form, typing, and what it shows (ADR-0007 part 10); saving is in [ProductFormSaveTest]. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProductFormViewModelTest : ProductFormViewModelFixture() {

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
