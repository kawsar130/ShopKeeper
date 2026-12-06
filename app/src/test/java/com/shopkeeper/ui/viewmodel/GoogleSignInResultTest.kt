package com.shopkeeper.ui.viewmodel

import com.google.firebase.auth.FirebaseAuth
import com.shopkeeper.R
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.GoogleSignInResult
import com.shopkeeper.ui.util.UiText
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The screen runs the Google account picker and hands its result to AuthViewModel, which needs no
 * Context. Each outcome that is not an account ends in a clear state, never a stuck spinner.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class GoogleSignInResultTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun signedOutViewModel(): AuthViewModel {
        val session = mockk<UserSessionRepository>(relaxed = true)
        coEvery { session.getShopId() } returns ""
        val auth = mockk<FirebaseAuth>()
        every { auth.currentUser } returns null
        return AuthViewModel(session, mockk<ProductRepository>(relaxed = true), auth).apply { onGoogleSignInStarted() }
    }

    private fun errorFor(result: GoogleSignInResult): Int {
        val vm = signedOutViewModel()
        vm.onGoogleSignInResult(result)
        val state = vm.authState.value
        assertTrue("Expected an error, got $state", state is AuthState.Error)
        return ((state as AuthState.Error).message as UiText.StringResource).resId
    }

    @Test
    fun `starting sign-in shows loading`() {
        assertEquals(AuthState.Loading, signedOutViewModel().authState.value)
    }

    @Test
    fun `closing the picker goes back to idle`() {
        val vm = signedOutViewModel()

        vm.onGoogleSignInResult(GoogleSignInResult.Cancelled)

        assertEquals(AuthState.Idle, vm.authState.value)
    }

    @Test
    fun `Google refusing the app is reported as such`() {
        val message = "During begin sign in, failure response from one tap: 10: [28444] " +
            "Developer console is not set up correctly."

        assertEquals(R.string.auth_error_google_rejected_app, errorFor(GoogleSignInResult.NoCredential(message)))
    }

    @Test
    fun `missing web client id is reported`() {
        assertEquals(R.string.auth_error_google_client_id_missing, errorFor(GoogleSignInResult.ClientIdMissing))
    }

    @Test
    fun `wrong credential types are reported`() {
        assertEquals(
            R.string.auth_error_unexpected_credential,
            errorFor(GoogleSignInResult.UnexpectedCredential("password"))
        )
        assertEquals(R.string.auth_error_unsupported_credential, errorFor(GoogleSignInResult.UnsupportedCredential))
    }

    @Test
    fun `other picker failures are reported`() {
        assertEquals(R.string.auth_error_sign_in_failed, errorFor(GoogleSignInResult.Failed("boom")))
    }
}
