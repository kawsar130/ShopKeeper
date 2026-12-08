package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.shopkeeper.data.auth.FirebaseSignIn
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.SavedSignIn
import com.shopkeeper.data.repository.UserSessionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What [SessionViewModel] tells the app shell: when the splash can go ([SessionViewModel.isStartupDone]),
 * the sync status, and the sync button. The session itself is in [SessionViewModelTest]; the saved
 * sign-in is faked the same way. Robolectric only because the ViewModel logs through `android.util.Log`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SessionStartupTest {

    private val saved = MutableStateFlow(SavedSignIn(shopId = "", uid = ""))
    private val room = MutableSharedFlow<List<Product>>(replay = 1)
    private lateinit var session: UserSessionRepository
    private lateinit var repository: ProductRepository
    private lateinit var firebaseSignIn: FirebaseSignIn
    private val created = mutableListOf<SessionViewModel>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        session = mockk(relaxed = true)
        every { session.savedSignInFlow } returns saved
        coEvery { session.getShopId() } answers { saved.value.shopId }
        coEvery { session.getUid() } answers { saved.value.uid }
        repository = mockk(relaxed = true)
        every { repository.allProducts } returns room
        firebaseSignIn = mockk(relaxed = true)
        every { firebaseSignIn.currentUser() } returns null
    }

    @After
    fun tearDown() {
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    private fun viewModel(): SessionViewModel {
        val vm = SessionViewModel(session, repository, firebaseSignIn)
        created += vm
        return vm
    }

    @Test
    fun `startup is not done while the session is still being read`() {
        val reading = CompletableDeferred<Unit>()
        coEvery { session.getShopId() } coAnswers {
            reading.await()
            saved.value.shopId
        }

        val vm = viewModel()

        assertEquals(SessionState.Checking, vm.state.value)
        assertFalse(vm.isStartupDone.value)
    }

    @Test
    fun `startup is done at once for sign-in`() {
        assertTrue(viewModel().isStartupDone.value)
    }

    @Test
    fun `startup is done at once for shop setup`() {
        every { firebaseSignIn.currentUser() } returns mockk(relaxed = true)
        saved.value = SavedSignIn(shopId = "", uid = "UID_1")

        val vm = viewModel()

        assertEquals(SessionState.NeedsShop, vm.state.value)
        assertTrue(vm.isStartupDone.value)
    }

    @Test
    fun `an open shop finishes startup once its first screen shows its content`() {
        saved.value = SavedSignIn(shopId = "SHOP_A", uid = "UID_1")
        val vm = viewModel()
        assertEquals(SessionState.InShop("SHOP_A"), vm.state.value)
        assertFalse(vm.isStartupDone.value)

        // Room answering is not enough: the product list still has to read and show it.
        room.tryEmit(emptyList())
        assertFalse(vm.isStartupDone.value)

        vm.onShopScreenShown()

        assertTrue(vm.isStartupDone.value)
    }

    @Test
    fun `startup stays done when a later shop is still loading`() {
        val vm = viewModel()
        assertTrue(vm.isStartupDone.value)

        // Signing in and opening a shop whose products Room has not read yet.
        saved.value = SavedSignIn(shopId = "SHOP_A", uid = "UID_1")

        assertEquals(SessionState.InShop("SHOP_A"), vm.state.value)
        assertTrue(vm.isStartupDone.value)
    }

    @Test
    fun `the sync status is the repository's`() {
        val status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
        every { repository.syncStatus } returns status
        val vm = viewModel()

        status.value = SyncStatus.Offline(pendingChangesCount = 2)

        assertSame(status, vm.syncStatus)
        assertEquals(SyncStatus.Offline(pendingChangesCount = 2), vm.syncStatus.value)
    }

    @Test
    fun `the sync button downloads the shop's products`() {
        saved.value = SavedSignIn(shopId = "SHOP_A", uid = "UID_1")
        val vm = viewModel()
        coVerify(exactly = 0) { repository.syncFromRemote() }

        vm.refreshSync()

        coVerify(exactly = 1) { repository.syncFromRemote() }
    }
}
