package com.shopkeeper.ui.viewmodel

import android.content.Context
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.shopkeeper.R
import com.shopkeeper.data.auth.AccountReauthenticator
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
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
    private lateinit var context: Context
    private lateinit var session: UserSessionRepository
    private lateinit var repository: ProductRepository
    private lateinit var auth: FirebaseAuth
    private lateinit var user: FirebaseUser
    private lateinit var reauthenticator: AccountReauthenticator
    private var isOwner = true

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()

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
        coEvery { repository.getStaffList() } returns Result.success(emptyList())

        user = mockk()
        every { user.email } returns "owner@example.com"
        auth = mockk()
        every { auth.currentUser } returns user

        reauthenticator = mockk()
        coEvery { reauthenticator.reauthenticate(any(), any()) } just Runs
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = SettingsViewModel(session, repository, auth, reauthenticator)

    /** Runs a deletion and returns (onSuccess called, emitted message resource ids). */
    private fun TestScope.delete(vm: SettingsViewModel): Pair<Boolean, List<Int>> {
        val messages = mutableListOf<Int>()
        val job = launch(dispatcher) {
            vm.message.collect { messages += (it.text as UiText.StringResource).resId }
        }
        var succeeded = false
        vm.deleteAccountAndData(context) { succeeded = true }
        advanceUntilIdle()
        job.cancel()
        return succeeded to messages
    }

    @Test
    fun `everything deleted reports success and clears the device`() = runTest(dispatcher) {
        coEvery { repository.deleteShopInCloud("SHOP_A") } returns Result.success(Unit)
        every { user.delete() } returns Tasks.forResult(null)

        val (succeeded, messages) = delete(viewModel())

        assertTrue(succeeded)
        assertEquals(emptyList<Int>(), messages)
        coVerify { repository.clearLocalData() }
        coVerify { session.clearSession() }
    }

    @Test
    fun `account that cannot be deleted is reported, not treated as success`() = runTest(dispatcher) {
        coEvery { repository.deleteShopInCloud("SHOP_A") } returns Result.success(Unit)
        every { user.delete() } returns Tasks.forException(IllegalStateException("recent login required"))

        val (succeeded, messages) = delete(viewModel())

        assertFalse(succeeded)
        assertEquals(listOf(R.string.account_delete_auth_failed), messages)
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
        coEvery { reauthenticator.reauthenticate(any(), any()) } throws GetCredentialCancellationException()

        val (succeeded, messages) = delete(viewModel())

        assertFalse(succeeded)
        assertEquals(listOf(R.string.account_delete_reauth_cancelled), messages)
        coVerify(exactly = 0) { repository.deleteShopInCloud(any()) }
        io.mockk.verify(exactly = 0) { user.delete() }
    }

    @Test
    fun `Google refusing the app is not reported as a missing account`() = runTest(dispatcher) {
        coEvery { reauthenticator.reauthenticate(any(), any()) } throws NoCredentialException(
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
}
