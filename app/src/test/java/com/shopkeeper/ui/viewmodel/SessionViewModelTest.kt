package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.shopkeeper.data.auth.FirebaseSignIn
import com.shopkeeper.data.auth.SignedInUser
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.SavedSignIn
import com.shopkeeper.data.repository.UserSessionRepository
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The session is derived from what is saved on the device (ADR-0007 part 6): who is signed in,
 * which shop is open, and whether a logout is running. The saved sign-in is faked with one
 * [MutableStateFlow] of [SavedSignIn] that the mocked [UserSessionRepository] reads and writes, as
 * DataStore's single preferences snapshot would.
 * Robolectric only because the ViewModel logs through `android.util.Log`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SessionViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val saved = MutableStateFlow(SavedSignIn(shopId = "", uid = ""))
    private var firebaseUser: SignedInUser? = null
    private lateinit var session: UserSessionRepository
    private lateinit var repository: ProductRepository
    private lateinit var firebaseSignIn: FirebaseSignIn
    private val created = mutableListOf<SessionViewModel>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        session = mockk(relaxed = true)
        every { session.savedSignInFlow } returns saved
        coEvery { session.getShopId() } answers { saved.value.shopId }
        coEvery { session.getUid() } answers { saved.value.uid }
        coEvery { session.saveUser(any(), any(), any()) } answers { saved.update { it.copy(uid = thirdArg()) } }
        coEvery { session.saveShopInfo(any()) } answers {
            saved.update { it.copy(shopId = firstArg<ShopInfo>().shopId) }
        }
        coEvery { session.saveUserAndShop(any(), any(), any(), any()) } answers {
            saved.value = SavedSignIn(shopId = arg<ShopInfo>(3).shopId, uid = thirdArg())
        }
        coEvery { session.clearSession() } answers { saved.value = SavedSignIn(shopId = "", uid = "") }

        repository = mockk(relaxed = true)
        coEvery { repository.prepareForLogout(any()) } returns 0

        firebaseSignIn = mockk()
        every { firebaseSignIn.currentUser() } answers { firebaseUser }
        every { firebaseSignIn.signOut() } just Runs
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

    /** Every state the session shows from now on, the current one first. */
    private fun TestScope.statesOf(vm: SessionViewModel): List<SessionState> {
        val states = mutableListOf<SessionState>()
        backgroundScope.launch { vm.state.toList(states) }
        return states
    }

    private fun signedIntoFirebase(email: String, name: String?, uid: String) {
        firebaseUser = SignedInUser(uid = uid, email = email, displayName = name)
    }

    private fun savedSession(uid: String = "", shopId: String = "") {
        saved.value = SavedSignIn(shopId = shopId, uid = uid)
    }

    /** What AuthViewModel saves when someone signs in. */
    private fun signIn(uid: String) = saved.update { it.copy(uid = uid) }

    /** What ShopSetupViewModel saves when a shop is chosen or created. */
    private fun chooseShop(shopId: String) = saved.update { it.copy(shopId = shopId) }

    // The derivation table

    @Test
    fun `nothing saved is signed out`() {
        assertEquals(SessionState.SignedOut, viewModel().state.value)
    }

    @Test
    fun `a signed-in user without a shop needs one`() {
        signedIntoFirebase("owner@shop.test", "Owner", "UID_1")
        savedSession(uid = "UID_1")

        assertEquals(SessionState.NeedsShop, viewModel().state.value)
    }

    @Test
    fun `a saved shop is the shop`() {
        signedIntoFirebase("owner@shop.test", "Owner", "UID_1")
        savedSession(uid = "UID_1", shopId = "SHOP_A")

        assertEquals(SessionState.InShop("SHOP_A"), viewModel().state.value)
    }

    @Test
    fun `the session is checking until the device has been read`() {
        val reading = CompletableDeferred<Unit>()
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        coEvery { session.getShopId() } coAnswers {
            reading.await()
            saved.value.shopId
        }

        val vm = viewModel()
        assertEquals(SessionState.Checking, vm.state.value)

        reading.complete(Unit)
        assertEquals(SessionState.InShop("SHOP_A"), vm.state.value)
    }

    // Reconciling with Firebase before the first read

    @Test
    fun `a Firebase user never saved here is saved, and goes to shop setup`() {
        signedIntoFirebase("owner@shop.test", "Owner", "UID_1")

        val vm = viewModel()

        coVerify(exactly = 1) { session.saveUser("owner@shop.test", "Owner", "UID_1") }
        assertEquals(SessionState.NeedsShop, vm.state.value)
    }

    @Test
    fun `an adopted Firebase user without a name is named after their email`() {
        signedIntoFirebase("rahim@shop.test", null, "UID_2")

        viewModel()

        coVerify(exactly = 1) { session.saveUser("rahim@shop.test", "rahim", "UID_2") }
    }

    @Test
    fun `a saved user Firebase no longer knows is signed out`() {
        savedSession(uid = "UID_1")

        val vm = viewModel()

        coVerify(exactly = 1) { session.clearSession() }
        coVerify(exactly = 0) { session.saveUser(any(), any(), any()) }
        assertEquals(SessionState.SignedOut, vm.state.value)
    }

    @Test
    fun `a saved shop opens even with no Firebase user`() {
        savedSession(uid = "UID_1", shopId = "SHOP_A")

        val vm = viewModel()

        assertEquals(SessionState.InShop("SHOP_A"), vm.state.value)
        coVerify(exactly = 0) { session.clearSession() }
        coVerify(exactly = 0) { session.saveUser(any(), any(), any()) }
    }

    @Test
    fun `a saved shop is left as it is when Firebase has a user`() {
        signedIntoFirebase("other@shop.test", "Other", "UID_9")
        savedSession(shopId = "SHOP_A")

        val vm = viewModel()

        assertEquals(SessionState.InShop("SHOP_A"), vm.state.value)
        coVerify(exactly = 0) { session.saveUser(any(), any(), any()) }
        coVerify(exactly = 0) { session.clearSession() }
    }

    @Test
    fun `a user saved here and in Firebase is left as they are`() {
        signedIntoFirebase("owner@shop.test", "Owner", "UID_1")
        savedSession(uid = "UID_1")

        viewModel()

        coVerify(exactly = 0) { session.saveUser(any(), any(), any()) }
        coVerify(exactly = 0) { session.clearSession() }
    }

    // Opening a shop

    @Test
    fun `the shop saved at startup only starts listening`() {
        savedSession(uid = "UID_1", shopId = "SHOP_A")

        viewModel()

        verify(exactly = 1) { repository.startRealtimeSync("SHOP_A") }
        coVerify(exactly = 0) { repository.seedDemoProductsIfEmpty() }
        coVerify(exactly = 0) { repository.syncFromRemote() }
    }

    @Test
    fun `the shop saved at startup starts listening once the device has been read`() {
        val reading = CompletableDeferred<Unit>()
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        coEvery { session.getShopId() } coAnswers {
            reading.await()
            saved.value.shopId
        }
        viewModel()
        verify(exactly = 0) { repository.startRealtimeSync(any()) }

        reading.complete(Unit)

        verify(exactly = 1) { repository.startRealtimeSync("SHOP_A") }
        coVerify(exactly = 0) { repository.syncFromRemote() }
    }

    @Test
    fun `a shop chosen in setup is seeded if a demo, downloaded, then listened to`() {
        signedIntoFirebase("owner@shop.test", "Owner", "UID_1")
        savedSession(uid = "UID_1")
        val vm = viewModel()

        chooseShop("SHOP_A")

        assertEquals(SessionState.InShop("SHOP_A"), vm.state.value)
        coVerifyOrder {
            repository.seedDemoProductsIfEmpty()
            repository.syncFromRemote()
            repository.startRealtimeSync("SHOP_A")
        }
        verify(exactly = 1) { repository.startRealtimeSync(any()) }
    }

    @Test
    fun `Demo Mode from sign-in opens the demo shop and seeds it`() = runTest(dispatcher) {
        val vm = viewModel()

        val states = statesOf(vm)

        // AuthViewModel saves the demo user and shop in one write.
        saved.value = SavedSignIn(shopId = "DEMO_SHOP_LOCAL", uid = "DEMO_USER")

        assertEquals(
            "Never shop setup on the way",
            listOf(SessionState.SignedOut, SessionState.InShop("DEMO_SHOP_LOCAL")),
            states
        )
        coVerifyOrder {
            repository.seedDemoProductsIfEmpty()
            repository.syncFromRemote()
            repository.startRealtimeSync("DEMO_SHOP_LOCAL")
        }
    }

    @Test
    fun `an open shop is opened once, whatever else the session saves`() {
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        viewModel()

        signIn("UID_1_REFRESHED")

        verify(exactly = 1) { repository.startRealtimeSync("SHOP_A") }
        coVerify(exactly = 0) { repository.syncFromRemote() }
    }

    @Test
    fun `moving straight to another shop opens it as a new one`() {
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        viewModel()

        // The steps in between (signing out, setup) can be conflated away.
        chooseShop("SHOP_B")

        coVerifyOrder {
            repository.startRealtimeSync("SHOP_A")
            repository.seedDemoProductsIfEmpty()
            repository.syncFromRemote()
            repository.startRealtimeSync("SHOP_B")
        }
    }

    @Test
    fun `logging out while a new shop downloads stops its work for good`() = runTest(dispatcher) {
        val download = CompletableDeferred<Result<Int>>()
        coEvery { repository.syncFromRemote() } coAnswers { download.await() }
        signedIntoFirebase("owner@shop.test", "Owner", "UID_1")
        savedSession(uid = "UID_1")
        val vm = viewModel()
        chooseShop("SHOP_A")
        coVerify(exactly = 1) { repository.syncFromRemote() }

        vm.logout()
        download.complete(Result.success(0))

        assertEquals(SessionState.SignedOut, vm.state.value)
        verify(exactly = 0) { repository.startRealtimeSync(any()) }
    }

    // Logging out

    @Test
    fun `logging out uploads first, then signs out of Firebase, then clears the session`() {
        signedIntoFirebase("owner@shop.test", "Owner", "UID_1")
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()

        vm.logout()

        coVerifyOrder {
            repository.prepareForLogout(any())
            firebaseSignIn.signOut()
            session.clearSession()
        }
        assertEquals(SessionState.SignedOut, vm.state.value)
    }

    @Test
    fun `logging out shows signing out, then signed out, and never the shop again`() = runTest(dispatcher) {
        val upload = CompletableDeferred<Int>()
        coEvery { repository.prepareForLogout(any()) } coAnswers { upload.await() }
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()
        val states = statesOf(vm)

        vm.logout()
        assertEquals(listOf(SessionState.InShop("SHOP_A"), SessionState.SigningOut), states)

        upload.complete(2)
        assertEquals(listOf(SessionState.InShop("SHOP_A"), SessionState.SigningOut, SessionState.SignedOut), states)
    }

    @Test
    fun `logging out from shop setup goes the same way`() = runTest(dispatcher) {
        signedIntoFirebase("owner@shop.test", "Owner", "UID_1")
        savedSession(uid = "UID_1")
        val vm = viewModel()
        val states = statesOf(vm)

        vm.logout()

        assertEquals(listOf(SessionState.NeedsShop, SessionState.SigningOut, SessionState.SignedOut), states)
    }

    @Test
    fun `a second logout while the first is uploading does nothing`() {
        val upload = CompletableDeferred<Int>()
        coEvery { repository.prepareForLogout(any()) } coAnswers { upload.await() }
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()

        vm.logout()
        vm.logout()
        upload.complete(0)

        coVerify(exactly = 1) { repository.prepareForLogout(any()) }
        verify(exactly = 1) { firebaseSignIn.signOut() }
        coVerify(exactly = 1) { session.clearSession() }
    }

    @Test
    fun `a failure preparing local data still signs out and clears the session`() {
        coEvery { repository.prepareForLogout(any()) } throws IllegalStateException("disk full")
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()

        vm.logout()

        verify(exactly = 1) { firebaseSignIn.signOut() }
        coVerify(exactly = 1) { session.clearSession() }
        assertEquals(SessionState.SignedOut, vm.state.value)
    }

    @Test
    fun `a failing Firebase sign-out still clears the session`() {
        every { firebaseSignIn.signOut() } throws IllegalStateException("no network")
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()

        vm.logout()

        coVerify(exactly = 1) { session.clearSession() }
        assertEquals(SessionState.SignedOut, vm.state.value)
    }

    @Test
    fun `a session that cannot be cleared returns to the shop instead of signing out forever`() = runTest(dispatcher) {
        coEvery { session.clearSession() } throws IllegalStateException("disk full")
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()
        val states = statesOf(vm)

        vm.logout()

        assertEquals(
            listOf(SessionState.InShop("SHOP_A"), SessionState.SigningOut, SessionState.InShop("SHOP_A")),
            states
        )
        // The logout stopped listening, so the shop opens again as a newly opened one.
        coVerifyOrder {
            repository.prepareForLogout(any())
            repository.syncFromRemote()
            repository.startRealtimeSync("SHOP_A")
        }

        vm.logout()
        coVerify(exactly = 2) { repository.prepareForLogout(any()) }
    }

    @Test
    fun `a sign-in that never clears ends signing out after two seconds`() = runTest(dispatcher) {
        // A write racing the clear puts the shop straight back.
        coEvery { session.clearSession() } answers { saved.value = SavedSignIn(shopId = "SHOP_A", uid = "UID_1") }
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()

        vm.logout()
        advanceTimeBy(1_999)
        runCurrent()
        assertEquals(SessionState.SigningOut, vm.state.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(SessionState.InShop("SHOP_A"), vm.state.value)
    }

    @Test
    fun `after logging out, the next sign-in goes to shop setup, not signing out`() {
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()
        vm.logout()

        signIn("UID_2")

        assertEquals(SessionState.NeedsShop, vm.state.value)
    }

    @Test
    fun `a shop opened after logging out gets its first download, then a listener`() {
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()
        vm.logout()

        signIn("UID_2")
        chooseShop("SHOP_B")

        assertEquals(SessionState.InShop("SHOP_B"), vm.state.value)
        coVerifyOrder {
            repository.syncFromRemote()
            repository.startRealtimeSync("SHOP_B")
        }
        coVerify(exactly = 1) { repository.syncFromRemote() }
    }

    @Test
    fun `logging out twice in a row works both times`() {
        savedSession(uid = "UID_1", shopId = "SHOP_A")
        val vm = viewModel()
        vm.logout()
        savedSession(uid = "UID_2", shopId = "SHOP_B")

        vm.logout()

        coVerify(exactly = 2) { session.clearSession() }
        assertEquals(SessionState.SignedOut, vm.state.value)
    }
}
