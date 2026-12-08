package com.shopkeeper.ui.viewmodel

import androidx.navigation.testing.invoke
import app.cash.turbine.test
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.repository.ProductCodeTakenException
import com.shopkeeper.ui.util.UiText
import io.mockk.coEvery
import io.mockk.coVerify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Saving the product form (ADR-0007 part 10): the checks, the writes and what a failure shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProductFormSaveTest : ProductFormViewModelFixture() {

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
    fun `a product deleted while edited closes the form at once, and a save writes nothing`() = runTest(dispatcher) {
        val vm = viewModel(editHandle("2"))
        vm.onAction(ProductFormAction.NameChanged("Soybean Oil 2L"))

        vm.effects.test {
            rows.value = listOf(rice, bulb)
            assertEquals(ProductFormEffect.ProductGone, awaitItem())

            vm.onAction(ProductFormAction.SaveClicked)
            rows.value = listOf(rice)
            expectNoEvents()
        }
        assertFalse(vm.state.value.isSaving)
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
}
