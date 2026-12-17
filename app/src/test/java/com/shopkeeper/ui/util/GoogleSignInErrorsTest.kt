package com.shopkeeper.ui.util

import com.shopkeeper.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSignInErrorsTest {

    private fun messageFor(exceptionMessage: String?): Int = (GoogleSignInErrors.noCredentialMessage(exceptionMessage) as UiText.StringResource).resId

    @Test
    fun `no matching credential from one tap means there is no Google account`() {
        val message = "During begin sign in, failure response from one tap: 16: [28433] Cannot find a matching credential."

        assertEquals(GoogleNoCredentialCause.NO_ACCOUNT, GoogleSignInErrors.noCredentialCause(message))
        assertEquals(R.string.auth_error_no_google_account, messageFor(message))
    }

    @Test
    fun `developer error from one tap means Google refused the app`() {
        val message = "During begin sign in, failure response from one tap: 10: [28444] Developer console is not set up correctly."

        assertEquals(GoogleNoCredentialCause.APP_REJECTED, GoogleSignInErrors.noCredentialCause(message))
        assertEquals(R.string.auth_error_google_rejected_app, messageFor(message))
        assertTrue(GoogleSignInErrors.isAppRejected(message))
    }

    @Test
    fun `only Google refusing the app counts as rejected`() {
        assertTrue(GoogleSignInErrors.isAppRejected("Sign-in failed: DEVELOPER_ERROR"))
        assertFalse(GoogleSignInErrors.isAppRejected("No credentials available"))
        assertFalse(GoogleSignInErrors.isAppRejected(null))
    }

    @Test
    fun `unregistered package or SHA-1 means Google refused the app`() {
        val message = "This android application is not registered to use OAuth2.0, please confirm the package " +
            "name and SHA-1 certificate fingerprint match what you registered in Google Developer Console."

        assertEquals(R.string.auth_error_google_rejected_app, messageFor(message))
    }

    @Test
    fun `developer status code without a known reason still means Google refused the app`() {
        assertEquals(
            R.string.auth_error_google_rejected_app,
            messageFor("During begin sign in, failure response from one tap: 10: Unknown error.")
        )
    }

    @Test
    fun `the Android 14 platform answer does not claim the device has no account`() {
        // Android 14+ says this both with no account and when Google refuses the app.
        assertEquals(GoogleNoCredentialCause.UNKNOWN, GoogleSignInErrors.noCredentialCause("No credentials available"))
        assertEquals(R.string.auth_error_google_no_usable_account, messageFor("No credentials available"))
    }

    @Test
    fun `missing or other messages fall back to the message that covers both causes`() {
        assertEquals(R.string.auth_error_google_no_usable_account, messageFor(null))
        assertEquals(R.string.auth_error_google_no_usable_account, messageFor(""))
        assertEquals(
            R.string.auth_error_google_no_usable_account,
            messageFor("During begin sign in, failure response from one tap: 16: [28436] Caller has been temporarily blocked due to too many canceled sign-in prompts.")
        )
    }

    @Test
    fun `matching ignores case`() {
        assertEquals(
            GoogleNoCredentialCause.NO_ACCOUNT,
            GoogleSignInErrors.noCredentialCause("16: CANNOT FIND A MATCHING CREDENTIAL.")
        )
    }
}
