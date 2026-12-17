package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.GoogleSignInResult
import com.shopkeeper.ui.util.UiText
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
 * Every action of the sign-in screen (ADR-0007 part 10). The screen runs the Google account picker
 * and hands its result back; each outcome that is not an account ends in a clear state, never a
 * stuck spinner. Robolectric only because the ViewModel logs through `android.util.Log`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AuthViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var session: UserSessionRepository
    private lateinit var auth: FirebaseAuth
    private val created = mutableListOf<AuthViewModel>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        session = mockk(relaxed = true)
        auth = mockk()
        every { auth.currentUser } returns null
    }

    @After
    fun tearDown() {
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    private fun viewModel(): AuthViewModel = AuthViewModel(session, auth).also { created += it }

    /** A ViewModel whose account picker is open, as after a tap on the Google button. */
    private fun pickerOpen(): AuthViewModel = viewModel().apply { onAction(AuthAction.GoogleSignInClicked) }

    private fun AuthViewModel.finish(result: GoogleSignInResult) = onAction(AuthAction.GoogleSignInFinished(result))

    /** Asserts that [result] ends sign-in, not busy, showing [resId] with [args], and returns the state. */
    private fun assertErrorAfter(result: GoogleSignInResult, resId: Int, vararg args: Any): AuthUiState {
        val state = pickerOpen().apply { finish(result) }.state.value
        assertFalse("An error never leaves the buttons busy", state.isWorking)
        assertEquals(message(resId, *args), state.error)
        return state
    }

    private val pickerAccount = GoogleSignInResult.Success(
        idToken = "token",
        displayName = "Picker Name",
        email = "picker@shop.test"
    )

    private fun message(resId: Int, vararg args: Any) = UiText.StringResource(resId, *args)

    /** Firebase answers the credential with [user]. */
    private fun firebaseSignsIn(user: FirebaseUser?) {
        val result = mockk<AuthResult>()
        every { result.user } returns user
        every { auth.signInWithCredential(any()) } returns Tasks.forResult(result)
    }

    private fun firebaseUser(email: String?, name: String?, uid: String = "UID_1"): FirebaseUser = mockk {
        every { this@mockk.email } returns email
        every { displayName } returns name
        every { this@mockk.uid } returns uid
    }

    @Test
    fun `the screen starts ready, with no error`() {
        assertEquals(AuthUiState(), viewModel().state.value)
    }

    @Test
    fun `tapping Google sign-in shows progress and asks the screen to open the picker`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(AuthAction.GoogleSignInClicked)
            assertEquals(AuthEffect.LaunchGoogleSignIn, awaitItem())
        }
        assertEquals(AuthUiState(isWorking = true), vm.state.value)
    }

    @Test
    fun `a second tap while signing in opens no second picker`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(AuthAction.GoogleSignInClicked)
            vm.onAction(AuthAction.GoogleSignInClicked)
            vm.onAction(AuthAction.DemoModeClicked)
            assertEquals(AuthEffect.LaunchGoogleSignIn, awaitItem())
            expectNoEvents()
        }
        coVerify(exactly = 0) { session.saveUserAndShop(any(), any(), any(), any()) }
    }

    @Test
    fun `the picker request sent while nothing is watching waits for the screen`() = runTest(dispatcher) {
        val vm = pickerOpen() // no collector yet, as during a rotation

        vm.effects.test {
            assertEquals(AuthEffect.LaunchGoogleSignIn, awaitItem())
        }
    }

    @Test
    fun `tapping Google sign-in again clears the last error`() {
        val vm = pickerOpen()
        vm.finish(GoogleSignInResult.UnsupportedCredential)

        vm.onAction(AuthAction.GoogleSignInClicked)

        assertEquals(AuthUiState(isWorking = true), vm.state.value)
    }

    @Test
    fun `closing the picker goes back to ready`() {
        val vm = pickerOpen()

        vm.finish(GoogleSignInResult.Cancelled)

        assertEquals(AuthUiState(), vm.state.value)
    }

    @Test
    fun `Google refusing the app is reported as such`() {
        val message = "During begin sign in, failure response from one tap: 10: [28444] " +
            "Developer console is not set up correctly."

        val state = assertErrorAfter(GoogleSignInResult.NoCredential(message), R.string.auth_error_google_rejected_app)
        assertTrue("Retrying will not help, so Demo Mode is suggested", state.suggestDemoMode)
    }

    @Test
    fun `a picker failure that is Google's developer error suggests Demo Mode`() {
        val failed = GoogleSignInResult.Failed("10: DEVELOPER_ERROR")
        assertTrue(assertErrorAfter(failed, R.string.auth_error_sign_in_failed, "10: DEVELOPER_ERROR").suggestDemoMode)
    }

    @Test
    fun `no usable account for an unknown reason suggests Demo Mode`() {
        val android14 = GoogleSignInResult.NoCredential("No credentials available")
        assertTrue(assertErrorAfter(android14, R.string.auth_error_google_no_usable_account).suggestDemoMode)
    }

    @Test
    fun `errors that a retry or a new account can fix do not suggest Demo Mode`() {
        val noAccount = GoogleSignInResult.NoCredential("one tap: 16: [28433] Cannot find a matching credential.")
        assertFalse(assertErrorAfter(noAccount, R.string.auth_error_no_google_account).suggestDemoMode)
        val failed = GoogleSignInResult.Failed("boom")
        assertFalse(assertErrorAfter(failed, R.string.auth_error_sign_in_failed, "boom").suggestDemoMode)
    }

    @Test
    fun `no Google account on the device is reported as such`() {
        val message = "During begin sign in, failure response from one tap: 16: [28433] " +
            "Cannot find a matching credential."

        assertErrorAfter(GoogleSignInResult.NoCredential(message), R.string.auth_error_no_google_account)
    }

    @Test
    fun `no credential for an unknown reason says both causes`() {
        val android14 = GoogleSignInResult.NoCredential("No credentials available")
        assertErrorAfter(android14, R.string.auth_error_google_no_usable_account)
        assertErrorAfter(GoogleSignInResult.NoCredential(null), R.string.auth_error_google_no_usable_account)
    }

    @Test
    fun `missing web client id is reported`() {
        val state = assertErrorAfter(GoogleSignInResult.ClientIdMissing, R.string.auth_error_google_client_id_missing)
        assertTrue("This build cannot use Google at all", state.suggestDemoMode)
    }

    @Test
    fun `an unexpected credential type is reported with the type`() {
        val password = GoogleSignInResult.UnexpectedCredential("password")
        assertErrorAfter(password, R.string.auth_error_unexpected_credential, "password")
    }

    @Test
    fun `an unsupported credential is reported`() {
        assertErrorAfter(GoogleSignInResult.UnsupportedCredential, R.string.auth_error_unsupported_credential)
    }

    @Test
    fun `other picker failures are reported with their message`() {
        assertErrorAfter(GoogleSignInResult.Failed("boom"), R.string.auth_error_sign_in_failed, "boom")
    }

    @Test
    fun `a Google account signs in to Firebase and saves the Firebase user`() {
        firebaseSignsIn(firebaseUser(email = "owner@shop.test", name = "Owner", uid = "UID_1"))
        val vm = pickerOpen()

        vm.finish(pickerAccount)

        coVerify(exactly = 1) { auth.signInWithCredential(any()) }
        coVerify(exactly = 1) { session.saveUser("owner@shop.test", "Owner", "UID_1") }
        // The session moves on to shop setup; the button stays busy until the screen leaves.
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.isWorking)
    }

    @Test
    fun `a Firebase user without email or name takes them from the picker`() {
        firebaseSignsIn(firebaseUser(email = null, name = null, uid = "UID_2"))

        pickerOpen().finish(pickerAccount)

        coVerify { session.saveUser("picker@shop.test", "Picker Name", "UID_2") }
    }

    @Test
    fun `with no name anywhere, the name is the start of the email`() {
        firebaseSignsIn(firebaseUser(email = "rahim@shop.test", name = null, uid = "UID_3"))

        pickerOpen().finish(GoogleSignInResult.Success(idToken = "token", displayName = null, email = null))

        coVerify { session.saveUser("rahim@shop.test", "rahim", "UID_3") }
    }

    @Test
    fun `a token Firebase rejects shows why and saves nobody`() {
        every { auth.signInWithCredential(any()) } returns
            Tasks.forException(FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "bad token"))
        val vm = pickerOpen()

        vm.finish(GoogleSignInResult.Success(idToken = "token", displayName = null, email = null))

        assertEquals(AuthUiState(error = message(R.string.auth_error_generic, "bad token")), vm.state.value)
        coVerify(exactly = 0) { session.saveUser(any(), any(), any()) }
    }

    @Test
    fun `Firebase signing in without a user shows why and saves nobody`() {
        firebaseSignsIn(null)
        val vm = pickerOpen()

        vm.finish(GoogleSignInResult.Success(idToken = "token", displayName = null, email = null))

        assertEquals(AuthUiState(error = message(R.string.auth_error_user_not_found)), vm.state.value)
        coVerify(exactly = 0) { session.saveUser(any(), any(), any()) }
    }

    @Test
    fun `a sign-in that cannot be saved shows why instead of staying busy`() {
        firebaseSignsIn(firebaseUser(email = "owner@shop.test", name = "Owner"))
        coEvery { session.saveUser(any(), any(), any()) } throws IllegalStateException("disk full")
        val vm = pickerOpen()

        vm.finish(pickerAccount)

        assertEquals(AuthUiState(error = message(R.string.auth_error_generic, "disk full")), vm.state.value)
    }

    @Test
    fun `a sign-in cancelled by leaving the screen shows no error`() {
        firebaseSignsIn(firebaseUser(email = "owner@shop.test", name = "Owner"))
        coEvery { session.saveUser(any(), any(), any()) } throws CancellationException("screen left")
        val vm = pickerOpen()

        vm.finish(pickerAccount)

        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.isWorking)
    }

    @Test
    fun `Demo Mode saves the demo user and its local shop in one write`() {
        val vm = viewModel()

        vm.onAction(AuthAction.DemoModeClicked)

        coVerify(exactly = 1) {
            session.saveUserAndShop(
                email = "demo@shopkeeper.local",
                name = any(),
                uid = "DEMO_USER",
                shopInfo = match<ShopInfo> { it.shopId == "DEMO_SHOP_LOCAL" && it.isOwner }
            )
        }
        coVerify(exactly = 0) { session.saveUser(any(), any(), any()) }
        assertTrue(vm.state.value.isWorking)
    }

    @Test
    fun `a second Demo Mode tap while it opens does nothing`() {
        val saving = CompletableDeferred<Unit>()
        coEvery { session.saveUserAndShop(any(), any(), any(), any()) } coAnswers { saving.await() }
        val vm = viewModel()

        vm.onAction(AuthAction.DemoModeClicked)
        vm.onAction(AuthAction.DemoModeClicked)
        vm.onAction(AuthAction.GoogleSignInClicked)
        saving.complete(Unit)

        coVerify(exactly = 1) { session.saveUserAndShop(any(), any(), any(), any()) }
    }
}
