package com.shopkeeper.ui.viewmodel

import app.cash.turbine.test
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.repository.ProductCodeTakenException
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import io.mockk.coEvery
import io.mockk.coVerify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The product list's form and delete actions (ADR-0007 part 10), with the repository mocked. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProductListFormTest : ProductListViewModelFixture() {

    // The form

    @Test
    fun `adding opens an empty form`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onAction(ProductListAction.AddClicked)

        assertEquals(ProductFormState(product = null), vm.state.value.form)
    }

    @Test
    fun `editing opens the form on that product`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onAction(ProductListAction.EditClicked(oil))

        assertEquals(ProductFormState(product = oil), vm.state.value.form)
    }

    @Test
    fun `dismissing the form closes it and saves nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.EditClicked(oil))

        vm.onAction(ProductListAction.FormDismissed)

        assertNull(vm.state.value.form)
        coVerify(exactly = 0) { repository.updateProduct(any()) }
    }

    @Test
    fun `a successful save is a success message, closes the form and keeps the category`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.AddClicked)

        vm.effects.test {
            vm.onAction(ProductListAction.SaveClicked(input(name = " Sugar 1kg ", category = "Baking")))
            assertEquals(message(UserMessage.Kind.Success, R.string.product_toast_added), awaitItem())
        }
        coVerify { repository.addProduct(match { it.name == "Sugar 1kg" && it.code == "#1008" }) }
        coVerify { session.saveCustomCategory("Baking") }
        assertNull(vm.state.value.form)
    }

    @Test
    fun `saving an edited product updates it and says so`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.EditClicked(oil))

        vm.effects.test {
            vm.onAction(ProductListAction.SaveClicked(input(id = "2", code = "102", name = "Soybean Oil 2L")))
            assertEquals(message(UserMessage.Kind.Success, R.string.product_toast_updated), awaitItem())
        }
        coVerify(exactly = 1) { repository.updateProduct(match { it.id == "2" && it.name == "Soybean Oil 2L" }) }
        coVerify(exactly = 0) { repository.addProduct(any()) }
        assertNull(vm.state.value.form)
    }

    @Test
    fun `a taken product code is shown as a translated message in the form`() = runTest(dispatcher) {
        coEvery { repository.addProduct(any()) } returns Result.failure(ProductCodeTakenException("101"))
        val vm = viewModel()
        vm.onAction(ProductListAction.AddClicked)

        vm.onAction(ProductListAction.SaveClicked(input(code = "101")))

        val form = vm.state.value.form
        assertEquals(UiText.StringResource(R.string.error_product_code_taken, "101"), form?.error)
        assertEquals(false, form?.isSaving)
    }

    @Test
    fun `any other failed save is shown in the form, whatever its wording`() = runTest(dispatcher) {
        coEvery { repository.addProduct(any()) } returns Result.failure(IllegalStateException("disk full"))
        val vm = viewModel()
        vm.onAction(ProductListAction.AddClicked)

        vm.effects.test {
            vm.onAction(ProductListAction.SaveClicked(input()))
            expectNoEvents()
        }

        assertEquals(UiText.StringResource(R.string.product_toast_save_failed, "disk full"), vm.state.value.form?.error)
        coVerify(exactly = 0) { session.saveCustomCategory(any()) }
    }

    @Test
    fun `an input the rules refuse is shown in the form and never written`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.AddClicked)

        vm.onAction(ProductListAction.SaveClicked(input(name = "  ")))

        assertEquals(UiText.StringResource(R.string.error_product_name_empty), vm.state.value.form?.error)
        coVerify(exactly = 0) { repository.addProduct(any()) }
    }

    @Test
    fun `a second tap on save while saving writes nothing more`() = runTest(dispatcher) {
        val saving = CompletableDeferred<Result<Product>>()
        coEvery { repository.addProduct(any()) } coAnswers { saving.await() }
        val vm = viewModel()
        vm.onAction(ProductListAction.AddClicked)

        vm.onAction(ProductListAction.SaveClicked(input()))
        assertEquals(true, vm.state.value.form?.isSaving)
        assertNull(vm.state.value.form?.error)
        vm.onAction(ProductListAction.SaveClicked(input()))
        saving.complete(Result.success(rice))

        coVerify(exactly = 1) { repository.addProduct(any()) }
        assertNull(vm.state.value.form)
    }

    @Test
    fun `opening the form again clears the last save error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.AddClicked)
        vm.onAction(ProductListAction.SaveClicked(input(name = "")))

        vm.onAction(ProductListAction.FormDismissed)
        vm.onAction(ProductListAction.AddClicked)

        assertEquals(ProductFormState(product = null), vm.state.value.form)
    }

    @Test
    fun `editing the name or code after a failed save hides its error`() = runTest(dispatcher) {
        coEvery { repository.addProduct(any()) } returns Result.failure(ProductCodeTakenException("101"))
        val vm = viewModel()
        vm.onAction(ProductListAction.AddClicked)
        vm.onAction(ProductListAction.SaveClicked(input(code = "101")))
        assertEquals(UiText.StringResource(R.string.error_product_code_taken, "101"), vm.state.value.form?.error)

        vm.onAction(ProductListAction.FormEdited)

        assertEquals(ProductFormState(product = null), vm.state.value.form)
    }

    @Test
    fun `a category made in the form is saved`() = runTest(dispatcher) {
        viewModel().onAction(ProductListAction.CategoryCreated("Baking"))
        coVerify(exactly = 1) { session.saveCustomCategory("Baking") }
    }

    @Test
    fun `the barcode scanner says it is coming soon`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ProductListAction.ScanBarcodeClicked)
            assertEquals(message(UserMessage.Kind.Info, R.string.barcode_scanner_coming_soon), awaitItem())
        }
    }

    // Deleting

    @Test
    fun `deleting asks first, then deletes and says so`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onAction(ProductListAction.DeleteClicked(oil))
        assertEquals(oil, vm.state.value.pendingDelete)
        coVerify(exactly = 0) { repository.deleteProduct(any()) }

        vm.effects.test {
            vm.onAction(ProductListAction.DeleteConfirmed)
            assertEquals(message(UserMessage.Kind.Success, R.string.product_toast_deleted, oil.name), awaitItem())
        }
        coVerify(exactly = 1) { repository.deleteProduct(oil) }
        assertNull(vm.state.value.pendingDelete)
    }

    @Test
    fun `dismissing the delete dialog deletes nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.DeleteClicked(oil))

        vm.onAction(ProductListAction.DeleteDismissed)
        vm.onAction(ProductListAction.DeleteConfirmed)

        assertNull(vm.state.value.pendingDelete)
        coVerify(exactly = 0) { repository.deleteProduct(any()) }
    }

    @Test
    fun `a failed delete says why`() = runTest(dispatcher) {
        coEvery { repository.deleteProduct(any()) } returns Result.failure(IllegalStateException("locked"))
        val vm = viewModel()
        vm.onAction(ProductListAction.DeleteClicked(oil))

        vm.effects.test {
            vm.onAction(ProductListAction.DeleteConfirmed)
            assertEquals(message(UserMessage.Kind.Error, R.string.product_toast_delete_failed, "locked"), awaitItem())
        }
    }

    @Test
    fun `a message sent while nothing is watching waits for the screen`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(ProductListAction.ScanBarcodeClicked) // no collector yet, as during a rotation

        vm.effects.test {
            assertEquals(message(UserMessage.Kind.Info, R.string.barcode_scanner_coming_soon), awaitItem())
        }
    }
}
