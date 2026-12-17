package com.shopkeeper.ui.util

import com.shopkeeper.R

/** Why Credential Manager answered a Google sign-in request with `NoCredentialException`. */
enum class GoogleNoCredentialCause {
    /** Google reported that no Google account on the device can be used. */
    NO_ACCOUNT,

    /** Google refused the app itself, e.g. an unregistered package name or SHA-1 fingerprint. */
    APP_REJECTED,

    /** The reason was not reported, which is how Android 14+ answers in both cases above. */
    UNKNOWN
}

/**
 * Turns a Credential Manager `NoCredentialException` from a Google sign-in request into a
 * message that says what actually went wrong.
 *
 * Credential Manager throws `NoCredentialException` both when the device has no Google account
 * and when Google refuses the app (an OAuth client that does not match the package name and
 * signing certificate). Only the exception message tells them apart:
 * - Up to Android 13 the Play services library passes Google's status on, e.g.
 *   "During begin sign in, failure response from one tap: 16: [28433] Cannot find a matching
 *   credential." (no account) or "... 10: [28444] Developer console is not set up correctly."
 *   (app refused).
 * - From Android 14 the platform answers "No credentials available" in both cases.
 *
 * AccountManager cannot settle the unknown case: since Android 8 it does not list Google accounts
 * to other apps, even with GET_ACCOUNTS, so an empty list does not mean there is no account.
 */
object GoogleSignInErrors {

    private val noAccountMarkers = listOf("[28433]", "cannot find a matching credential")

    private val appRejectedMarkers = listOf(
        "[28444]",
        "developer console is not set up correctly",
        "not registered to use oauth",
        "developer_error",
        "one tap: 10:"
    )

    fun noCredentialCause(exceptionMessage: String?): GoogleNoCredentialCause {
        val message = exceptionMessage?.lowercase().orEmpty()
        return when {
            appRejectedMarkers.any { it in message } -> GoogleNoCredentialCause.APP_REJECTED
            noAccountMarkers.any { it in message } -> GoogleNoCredentialCause.NO_ACCOUNT
            else -> GoogleNoCredentialCause.UNKNOWN
        }
    }

    /**
     * Whether an error message says Google refused the app itself (an unregistered package name
     * or SHA-1, `DEVELOPER_ERROR`, status 10). Read from the exception's own text, never from the
     * translated message the screen shows.
     */
    fun isAppRejected(exceptionMessage: String?): Boolean {
        val cause = noCredentialCause(exceptionMessage)
        return cause == GoogleNoCredentialCause.APP_REJECTED
    }

    fun noCredentialMessage(exceptionMessage: String?): UiText = UiText.StringResource(
        when (noCredentialCause(exceptionMessage)) {
            GoogleNoCredentialCause.NO_ACCOUNT -> R.string.auth_error_no_google_account
            GoogleNoCredentialCause.APP_REJECTED -> R.string.auth_error_google_rejected_app
            GoogleNoCredentialCause.UNKNOWN -> R.string.auth_error_google_no_usable_account
        }
    )
}
