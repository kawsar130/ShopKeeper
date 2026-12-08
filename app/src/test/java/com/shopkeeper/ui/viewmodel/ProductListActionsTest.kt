package com.shopkeeper.ui.viewmodel

import app.cash.turbine.test
import com.shopkeeper.R
import com.shopkeeper.ui.util.UserMessage
import io.mockk.coEvery
import io.mockk.coVerify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The product list's delete actions and the product form's saved result (ADR-0007 part 10), with
 * the repository mocked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProductListActionsTest : ProductListViewModelFixture() {

    // The product form, its own destination, hands its save back as a navigation result

    @Test
    fun `a saved product is a success message, added or updated`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.effects.test {
            vm.onAction(ProductListAction.ProductSaved(isNew = true))
            assertEquals(message(UserMessage.Kind.Success, R.string.product_toast_added), awaitItem())
            vm.onAction(ProductListAction.ProductSaved(isNew = false))
            assertEquals(message(UserMessage.Kind.Success, R.string.product_toast_updated), awaitItem())
        }
    }

    @Test
    fun `a form closed because its product was deleted says so`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.effects.test {
            vm.onAction(ProductListAction.EditedProductGone)
            assertEquals(message(UserMessage.Kind.Info, R.string.product_form_closed_product_deleted), awaitItem())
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
        vm.onAction(ProductListAction.ProductSaved(isNew = true)) // no collector yet, as during a rotation

        vm.effects.test {
            assertEquals(message(UserMessage.Kind.Success, R.string.product_toast_added), awaitItem())
        }
    }
}
