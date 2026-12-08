package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.UiText
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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

/**
 * Every action of the shop setup screen (ADR-0007 part 10). A signed-in account without a shop is
 * routed by the result of the shop lookup, and a failed lookup is never treated as "no shops"
 * (which would offer to create a duplicate shop). Robolectric only because the ViewModel logs
 * through `android.util.Log`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ShopSetupViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var session: UserSessionRepository
    private lateinit var repository: ProductRepository
    private val savedState = SavedStateHandle()
    private val created = mutableListOf<ShopSetupViewModel>()

    private val ownShop = ShopInfo(shopId = "A", shopName = "Corner Shop", ownerEmail = "owner@shop.test")
    private val otherShop = ShopInfo(
        shopId = "B",
        shopName = "Market Stall",
        ownerEmail = "boss@shop.test",
        isOwner = false
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        session = mockk(relaxed = true)
        coEvery { session.getEmail() } returns "owner@shop.test"
        coEvery { session.getUid() } returns "UID_1"
        repository = mockk(relaxed = true)
        coEvery { repository.findUserShops(any(), any()) } returns Result.success(emptyList())
        coEvery { repository.createShop(any(), any(), any(), any()) } answers {
            Result.success(ShopInfo(shopId = "NEW", shopName = firstArg(), currencySymbol = secondArg()))
        }
    }

    @After
    fun tearDown() {
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    /** A ViewModel whose state is being watched, as the screen does. */
    private fun TestScope.viewModel(state: SavedStateHandle = savedState): ShopSetupViewModel {
        val vm = ShopSetupViewModel(session, repository, state)
        created += vm
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    private fun TestScope.creatingViewModel(): ShopSetupViewModel = viewModel().also {
        assertEquals(SetupStep.CreateShop, it.state.value.step)
    }

    private fun message(resId: Int, vararg args: Any) = UiText.StringResource(resId, *args)

    @Test
    fun `the lookup is for the signed-in account`() = runTest(dispatcher) {
        viewModel()

        coVerify(exactly = 1) { repository.findUserShops("owner@shop.test", "UID_1") }
    }

    @Test
    fun `a failed lookup shows an error and a retry, never shop creation`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns
            Result.failure(IllegalStateException("PERMISSION_DENIED"))

        val state = viewModel().state.value

        assertEquals(SetupStep.LookupFailed, state.step)
        assertEquals(message(R.string.auth_error_shop_lookup_failed, "PERMISSION_DENIED"), state.error)
        coVerify(exactly = 0) { session.saveShopInfo(any()) }
        coVerify(exactly = 0) { repository.createShop(any(), any(), any(), any()) }
    }

    @Test
    fun `while looking up, setup shows loading`() = runTest(dispatcher) {
        val lookup = CompletableDeferred<Result<List<ShopInfo>>>()
        coEvery { repository.findUserShops(any(), any()) } coAnswers { lookup.await() }

        val vm = viewModel()

        assertEquals(SetupStep.Loading, vm.state.value.step)
        lookup.complete(Result.success(emptyList()))
        assertEquals(SetupStep.CreateShop, vm.state.value.step)
    }

    @Test
    fun `an account with no shops is offered to create one`() = runTest(dispatcher) {
        val state = viewModel().state.value

        assertEquals(SetupStep.CreateShop, state.step)
        assertNull(state.error)
        coVerify(exactly = 0) { session.saveShopInfo(any()) }
    }

    @Test
    fun `an account with one shop opens it at once`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns Result.success(listOf(ownShop))

        val vm = viewModel()

        coVerify(exactly = 1) { session.saveShopInfo(ownShop) }
        assertEquals(SetupStep.Loading, vm.state.value.step)
    }

    @Test
    fun `several shops are offered for selection, and none is opened yet`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns Result.success(listOf(ownShop, otherShop))

        val state = viewModel().state.value

        assertEquals(SetupStep.ChooseShop, state.step)
        assertEquals(listOf(ownShop, otherShop), state.shops)
        coVerify(exactly = 0) { session.saveShopInfo(any()) }
    }

    @Test
    fun `retrying a failed lookup looks up again and goes on from the new result`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns Result.failure(IllegalStateException("offline"))
        val vm = viewModel()
        assertEquals(SetupStep.LookupFailed, vm.state.value.step)

        coEvery { repository.findUserShops(any(), any()) } returns Result.success(listOf(ownShop, otherShop))
        vm.onAction(ShopSetupAction.RetryClicked)

        coVerify(exactly = 2) { repository.findUserShops(any(), any()) }
        assertEquals(SetupStep.ChooseShop, vm.state.value.step)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `a retry that fails again still never offers to create a shop`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns Result.failure(IllegalStateException("offline"))
        val vm = viewModel()

        vm.onAction(ShopSetupAction.RetryClicked)

        assertEquals(SetupStep.LookupFailed, vm.state.value.step)
        assertEquals(message(R.string.auth_error_shop_lookup_failed, "offline"), vm.state.value.error)
    }

    @Test
    fun `choosing a shop saves it and shows loading`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns Result.success(listOf(ownShop, otherShop))
        val vm = viewModel()

        vm.onAction(ShopSetupAction.ShopChosen(otherShop))

        coVerify(exactly = 1) { session.saveShopInfo(otherShop) }
        assertEquals(SetupStep.Loading, vm.state.value.step)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `creating instead of choosing shows the create form`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns Result.success(listOf(ownShop, otherShop))
        val vm = viewModel()

        vm.onAction(ShopSetupAction.CreateInsteadClicked)

        assertEquals(SetupStep.CreateShop, vm.state.value.step)
        coVerify(exactly = 0) { session.saveShopInfo(any()) }
    }

    @Test
    fun `the form starts empty, in dollars`() = runTest(dispatcher) {
        val state = creatingViewModel().state.value

        assertEquals("", state.shopName)
        assertEquals("$", state.currency)
        assertNull(state.shopNameError)
        assertFalse(state.isCreating)
    }

    @Test
    fun `typing a name and picking a currency show in the form`() = runTest(dispatcher) {
        val vm = creatingViewModel()

        vm.onAction(ShopSetupAction.ShopNameChanged("Corner Shop"))
        vm.onAction(ShopSetupAction.CurrencyChanged("৳"))

        assertEquals("Corner Shop", vm.state.value.shopName)
        assertEquals("৳", vm.state.value.currency)
    }

    @Test
    fun `creating without a name asks for one and creates nothing`() = runTest(dispatcher) {
        val vm = creatingViewModel()
        vm.onAction(ShopSetupAction.ShopNameChanged("   "))

        vm.onAction(ShopSetupAction.CreateClicked)

        assertEquals(message(R.string.setup_shop_name_required_error), vm.state.value.shopNameError)
        assertFalse(vm.state.value.isCreating)
        coVerify(exactly = 0) { repository.createShop(any(), any(), any(), any()) }
    }

    @Test
    fun `typing after the name error clears it`() = runTest(dispatcher) {
        val vm = creatingViewModel()
        vm.onAction(ShopSetupAction.CreateClicked)

        vm.onAction(ShopSetupAction.ShopNameChanged("C"))

        assertNull(vm.state.value.shopNameError)
    }

    @Test
    fun `creating makes the shop for this account and saves it`() = runTest(dispatcher) {
        val vm = creatingViewModel()
        vm.onAction(ShopSetupAction.ShopNameChanged("  Corner Shop "))
        vm.onAction(ShopSetupAction.CurrencyChanged("৳"))

        vm.onAction(ShopSetupAction.CreateClicked)

        coVerify(exactly = 1) {
            repository.createShop(
                shopName = "Corner Shop",
                currency = "৳",
                ownerEmail = "owner@shop.test",
                ownerUid = "UID_1"
            )
        }
        coVerify(exactly = 1) {
            session.saveShopInfo(ShopInfo(shopId = "NEW", shopName = "Corner Shop", currencySymbol = "৳"))
        }
        assertNull(vm.state.value.error)
    }

    @Test
    fun `a blank currency falls back to dollars`() = runTest(dispatcher) {
        val vm = creatingViewModel()
        vm.onAction(ShopSetupAction.ShopNameChanged("Corner Shop"))
        vm.onAction(ShopSetupAction.CurrencyChanged(" "))

        vm.onAction(ShopSetupAction.CreateClicked)

        coVerify {
            repository.createShop(shopName = "Corner Shop", currency = "$", ownerEmail = any(), ownerUid = any())
        }
    }

    @Test
    fun `while creating, the button is busy and a second tap creates nothing more`() = runTest(dispatcher) {
        val creation = CompletableDeferred<Result<ShopInfo>>()
        coEvery { repository.createShop(any(), any(), any(), any()) } coAnswers { creation.await() }
        val vm = creatingViewModel()
        vm.onAction(ShopSetupAction.ShopNameChanged("Corner Shop"))

        vm.onAction(ShopSetupAction.CreateClicked)
        assertTrue(vm.state.value.isCreating)
        vm.onAction(ShopSetupAction.CreateClicked)
        creation.complete(Result.success(ownShop))

        coVerify(exactly = 1) { repository.createShop(any(), any(), any(), any()) }
        coVerify(exactly = 1) { session.saveShopInfo(ownShop) }
    }

    @Test
    fun `a failed creation says why, saves nothing and lets the user try again`() = runTest(dispatcher) {
        val denied = IllegalStateException("denied")
        coEvery { repository.createShop(any(), any(), any(), any()) } returns Result.failure(denied)
        val vm = creatingViewModel()
        vm.onAction(ShopSetupAction.ShopNameChanged("Corner Shop"))

        vm.onAction(ShopSetupAction.CreateClicked)

        assertEquals(message(R.string.auth_error_shop_creation_failed, "denied"), vm.state.value.error)
        assertFalse(vm.state.value.isCreating)
        assertEquals(SetupStep.CreateShop, vm.state.value.step)
        coVerify(exactly = 0) { session.saveShopInfo(any()) }

        val retry = CompletableDeferred<Result<ShopInfo>>()
        coEvery { repository.createShop(any(), any(), any(), any()) } coAnswers { retry.await() }
        vm.onAction(ShopSetupAction.CreateClicked)
        assertTrue("Trying again shows progress", vm.state.value.isCreating)
        assertNull("Trying again hides the old error", vm.state.value.error)
        retry.complete(Result.success(ownShop))
        coVerify(exactly = 1) { session.saveShopInfo(ownShop) }
    }

    @Test
    fun `the form survives the process being recreated`() = runTest(dispatcher) {
        val vm = creatingViewModel()
        vm.onAction(ShopSetupAction.ShopNameChanged("Corner Shop"))
        vm.onAction(ShopSetupAction.CurrencyChanged("€"))

        val recreated = viewModel()

        assertEquals("Corner Shop", recreated.state.value.shopName)
        assertEquals("€", recreated.state.value.currency)
    }

    // Each action only from the step that offers it

    @Test
    fun `after a failed lookup, creating a shop is refused whatever the screen sends`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns Result.failure(IllegalStateException("offline"))
        val vm = viewModel()

        vm.onAction(ShopSetupAction.CreateInsteadClicked)
        vm.onAction(ShopSetupAction.ShopNameChanged("Corner Shop"))
        vm.onAction(ShopSetupAction.CreateClicked)

        assertEquals(SetupStep.LookupFailed, vm.state.value.step)
        coVerify(exactly = 0) { repository.createShop(any(), any(), any(), any()) }
        coVerify(exactly = 0) { session.saveShopInfo(any()) }
    }

    @Test
    fun `after a failed lookup, choosing a shop is refused`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns Result.failure(IllegalStateException("offline"))
        val vm = viewModel()

        vm.onAction(ShopSetupAction.ShopChosen(ownShop))

        assertEquals(SetupStep.LookupFailed, vm.state.value.step)
        coVerify(exactly = 0) { session.saveShopInfo(any()) }
    }

    @Test
    fun `while still looking up, nothing can be retried, chosen or created`() = runTest(dispatcher) {
        val lookup = CompletableDeferred<Result<List<ShopInfo>>>()
        coEvery { repository.findUserShops(any(), any()) } coAnswers { lookup.await() }
        val vm = viewModel()

        vm.onAction(ShopSetupAction.RetryClicked)
        vm.onAction(ShopSetupAction.ShopChosen(ownShop))
        vm.onAction(ShopSetupAction.CreateInsteadClicked)
        vm.onAction(ShopSetupAction.ShopNameChanged("Corner Shop"))
        vm.onAction(ShopSetupAction.CreateClicked)

        assertEquals(SetupStep.Loading, vm.state.value.step)
        coVerify(exactly = 1) { repository.findUserShops(any(), any()) }
        coVerify(exactly = 0) { session.saveShopInfo(any()) }
        coVerify(exactly = 0) { repository.createShop(any(), any(), any(), any()) }
    }

    @Test
    fun `on the create form, retry and choosing a shop are ignored`() = runTest(dispatcher) {
        val vm = creatingViewModel()

        vm.onAction(ShopSetupAction.RetryClicked)
        vm.onAction(ShopSetupAction.ShopChosen(ownShop))

        assertEquals(SetupStep.CreateShop, vm.state.value.step)
        coVerify(exactly = 1) { repository.findUserShops(any(), any()) }
        coVerify(exactly = 0) { session.saveShopInfo(any()) }
    }

    @Test
    fun `on the shop list, retry and create are ignored until create instead is tapped`() = runTest(dispatcher) {
        coEvery { repository.findUserShops(any(), any()) } returns Result.success(listOf(ownShop, otherShop))
        val vm = viewModel()
        vm.onAction(ShopSetupAction.ShopNameChanged("Corner Shop"))

        vm.onAction(ShopSetupAction.RetryClicked)
        vm.onAction(ShopSetupAction.CreateClicked)

        assertEquals(SetupStep.ChooseShop, vm.state.value.step)
        coVerify(exactly = 1) { repository.findUserShops(any(), any()) }
        coVerify(exactly = 0) { repository.createShop(any(), any(), any(), any()) }

        vm.onAction(ShopSetupAction.CreateInsteadClicked)
        vm.onAction(ShopSetupAction.CreateClicked)
        coVerify(exactly = 1) { repository.createShop(any(), any(), any(), any()) }
    }
}
