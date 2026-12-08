package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.shopkeeper.R
import com.shopkeeper.data.auth.AccountReauthenticator
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.GoogleSignInResult
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.util.NetworkMonitor
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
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
 * Account deletion must never report success unless the cloud data and the Firebase account
 * were both deleted, and must not delete anything before the user's identity is confirmed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AccountDeletionTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var session: UserSessionRepository
    private lateinit var repository: ProductRepository
    private lateinit var auth: FirebaseAuth
    private lateinit var user: FirebaseUser
    private lateinit var reauthenticator: AccountReauthenticator
    private var isOwner = true

    /** What the account picker returns when the screen shows it for re-authentication. */
    private lateinit var reauthResult: GoogleSignInResult

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)

        session = mockk(relaxed = true)
        every { session.shopNameFlow } returns flowOf("Shop")
        every { session.currencySymbolFlow } returns flowOf("$")
        every { session.userEmailFlow } returns flowOf("owner@example.com")
        every { session.isOwnerFlow } answers { flowOf(isOwner) }
        every { session.shopIdFlow } returns flowOf("SHOP_A")
        every { session.lastSyncTimeFlow } returns flowOf(0L)
        coEvery { session.getShopId() } returns "SHOP_A"
        coEvery { session.getEmail() } returns "owner@example.com"

        val network = mockk<NetworkMonitor>()
        every { network.isCurrentlyOnline() } returns true
        repository = mockk(relaxed = true)
        every { repository.networkMonitor } returns network
        every { repository.syncStatus } returns MutableStateFlow(SyncStatus.Idle)
        every { repository.pendingCount } returns flowOf(0)

        user = mockk()
        every { user.email } returns "owner@example.com"
        auth = mockk()
        every { auth.currentUser } returns user

        reauthenticator = mockk()
        coEvery { reauthenticator.reauthenticate(any(), any()) } just Runs
        reauthResult = GoogleSignInResult.Success(idToken = "token", displayName = null, email = "owner@example.com")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = SettingsViewModel(
        session,
        repository,
        auth,
        reauthenticator,
        exporter = mockk(relaxed = true),
        savedState = SavedStateHandle()
    )

    /** What the screen sees: (account deleted, message resource ids). */
    private class Outcome {
        var deleted = 0
        val messages = mutableListOf<Int>()
    }

    /** Collects the effects as the screen does, counting deletions and messages. */
    private fun TestScope.watch(vm: SettingsViewModel, outcome: Outcome) = launch(dispatcher) {
        vm.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.ShowMessage -> {
                    val text = effect.message.text as UiText.StringResource
                    outcome.messages += text.resId
                }

                SettingsEffect.AccountDeleted -> outcome.deleted++

                else -> Unit
            }
        }
    }

    /** Runs a deletion and returns (the account was deleted, message resource ids). */
    private fun TestScope.delete(vm: SettingsViewModel): Pair<Boolean, List<Int>> {
        val outcome = Outcome()
        val effects = watch(vm, outcome)
        // Plays the screen's part: show the picker when asked and pass its result back.
        val picker = launch(dispatcher) {
            vm.state.collect { state ->
                if (state.isReauthenticationRequested) vm.onAction(SettingsAction.AccountPicked(reauthResult))
            }
        }
        vm.onAction(SettingsAction.DeleteAccountClicked)
        vm.onAction(SettingsAction.DeleteAccountConfirmed)
        advanceUntilIdle()
        effects.cancel()
        picker.cancel()
        return (outcome.deleted == 1) to outcome.messages
    }

    @Test
    fun `everything deleted reports success and clears the device`() = runTest(dispatcher) {
        coEvery { repository.deleteShopInCloud("SHOP_A") } returns Result.success(Unit)
        every { user.delete() } returns Tasks.forResult(null)
        val vm = viewModel()

        val (succeeded, messages) = delete(vm)

        assertTrue(succeeded)
        assertEquals(emptyList<Int>(), messages)
        assertNull("The dialog closes once everything is deleted", vm.state.value.dialog)
        coVerify { reauthenticator.reauthenticate(user, "token") }
        coVerify { repository.clearLocalData() }
        coVerify { session.clearSession() }
    }

    @Test
    fun `account that cannot be deleted is reported, not treated as success`() = runTest(dispatcher) {
        coEvery { repository.deleteShopInCloud("SHOP_A") } returns Result.success(Unit)
        every { user.delete() } returns Tasks.forException(IllegalStateException("recent login required"))
        val vm = viewModel()

        val (succeeded, messages) = delete(vm)

        assertFalse(succeeded)
        assertEquals(listOf(R.string.account_delete_auth_failed), messages)
        assertEquals("The dialog stays open for a retry", SettingsDialog.DeleteAccount, vm.state.value.dialog)
        assertFalse(vm.state.value.isDeletingAccount)
        coVerify(exactly = 0) { repository.clearLocalData() }
        coVerify(exactly = 0) { session.clearSession() }
    }

    @Test
    fun `retry after a failed account deletion does not delete the shop again`() = runTest(dispatcher) {
        coEvery { repository.deleteShopInCloud("SHOP_A") } returns Result.success(Unit)
        every { user.delete() } returns Tasks.forException(IllegalStateException("network")) andThen Tasks.forResult(null)
        val vm = viewModel()

        delete(vm)
        val (succeeded, _) = delete(vm)

        assertTrue(succeeded)
        coVerify(exactly = 1) { repository.deleteShopInCloud("SHOP_A") }
    }

    @Test
    fun `nothing is deleted when the user does not confirm their account`() = runTest(dispatcher) {
        reauthResult = GoogleSignInResult.Cancelled

        val (succeeded, messages) = delete(viewModel())

        assertFalse(succeeded)
        assertEquals(listOf(R.string.account_delete_reauth_cancelled), messages)
        coVerify(exactly = 0) { repository.deleteShopInCloud(any()) }
        io.mockk.verify(exactly = 0) { user.delete() }
    }

    @Test
    fun `Google refusing the app is not reported as a missing account`() = runTest(dispatcher) {
        reauthResult = GoogleSignInResult.NoCredential(
            "During begin sign in, failure response from one tap: 10: [28444] Developer console is not set up correctly."
        )

        val (succeeded, messages) = delete(viewModel())

        assertFalse(succeeded)
        assertEquals(listOf(R.string.auth_error_google_rejected_app), messages)
        coVerify(exactly = 0) { repository.deleteShopInCloud(any()) }
    }

    @Test
    fun `failed cloud deletion stops before the account is deleted`() = runTest(dispatcher) {
        coEvery { repository.deleteShopInCloud("SHOP_A") } returns Result.failure(IllegalStateException("denied"))

        val (succeeded, messages) = delete(viewModel())

        assertFalse(succeeded)
        assertEquals(listOf(R.string.account_delete_cloud_failed), messages)
        io.mockk.verify(exactly = 0) { user.delete() }
    }

    @Test
    fun `staff member leaves the shop and a failure to leave is reported`() = runTest(dispatcher) {
        isOwner = false
        coEvery { repository.leaveShop("SHOP_A", "owner@example.com") } returns Result.failure(IllegalStateException("denied"))

        val (succeeded, messages) = delete(viewModel())

        assertFalse(succeeded)
        assertEquals(listOf(R.string.account_delete_leave_shop_failed), messages)
        coVerify(exactly = 0) { repository.deleteShopInCloud(any()) }
        io.mockk.verify(exactly = 0) { user.delete() }
    }

    @Test
    fun `a token Firebase rejects stops before anything is deleted`() = runTest(dispatcher) {
        // What Firebase throws when the picked Google account is not the signed-in user.
        coEvery { reauthenticator.reauthenticate(any(), any()) } throws
            FirebaseAuthInvalidUserException("ERROR_USER_MISMATCH", "different account")

        val (succeeded, messages) = delete(viewModel())

        assertFalse(succeeded)
        assertEquals(listOf(R.string.account_delete_reauth_failed), messages)
        coVerify(exactly = 0) { repository.deleteShopInCloud(any()) }
        io.mockk.verify(exactly = 0) { user.delete() }
    }

    @Test
    fun `a demo shop is deleted without asking for the Google account`() = runTest(dispatcher) {
        coEvery { session.getShopId() } returns "DEMO_123"
        val vm = viewModel()
        val requested = mutableListOf<Boolean>()
        val watcher = launch(dispatcher) { vm.state.collect { requested += it.isReauthenticationRequested } }

        val (succeeded, _) = delete(vm)
        watcher.cancel()

        assertTrue(succeeded)
        assertEquals("The picker is never asked for", setOf(false), requested.toSet())
        coVerify(exactly = 0) { reauthenticator.reauthenticate(any(), any()) }
    }

    @Test
    fun `a second tap on Delete while the account picker is open is ignored`() = runTest(dispatcher) {
        coEvery { repository.deleteShopInCloud("SHOP_A") } returns Result.success(Unit)
        every { user.delete() } returns Tasks.forResult(null)
        val vm = viewModel()
        val outcome = Outcome()
        val effects = watch(vm, outcome)
        val state = launch(dispatcher) { vm.state.collect {} }

        vm.onAction(SettingsAction.DeleteAccountClicked)
        vm.onAction(SettingsAction.DeleteAccountConfirmed)
        vm.onAction(SettingsAction.DeleteAccountConfirmed)
        advanceUntilIdle()
        assertTrue("Still waiting for the picker", vm.state.value.isDeletingAccount)
        vm.onAction(SettingsAction.DialogDismissed)
        assertEquals("The dialog cannot be dismissed half-way", SettingsDialog.DeleteAccount, vm.state.value.dialog)

        vm.onAction(SettingsAction.AccountPicked(reauthResult))
        advanceUntilIdle()
        effects.cancel()
        state.cancel()

        assertEquals(1, outcome.deleted)
        assertEquals(emptyList<Int>(), outcome.messages)
        assertFalse(vm.state.value.isDeletingAccount)
        coVerify(exactly = 1) { repository.deleteShopInCloud("SHOP_A") }
    }
}
