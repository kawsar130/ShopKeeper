package com.shopkeeper.ui.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.shopkeeper.R
import kotlin.coroutines.cancellation.CancellationException

/** What the Google account picker returned. ViewModels take this instead of a `Context`. */
sealed interface GoogleSignInResult {
    data class Success(val idToken: String, val displayName: String?, val email: String?) : GoogleSignInResult

    /** The user closed the picker, or the screen went away while it was open. */
    data object Cancelled : GoogleSignInResult

    /** No usable account. [message] tells "no Google account" apart from "app not registered". */
    data class NoCredential(val message: String?) : GoogleSignInResult

    /** `default_web_client_id` is empty: google-services.json has no web client. */
    data object ClientIdMissing : GoogleSignInResult

    /** A custom credential of a type other than a Google ID token. */
    data class UnexpectedCredential(val type: String) : GoogleSignInResult

    /** A credential that is not a custom credential at all (for example a password). */
    data object UnsupportedCredential : GoogleSignInResult

    data class Failed(val message: String) : GoogleSignInResult
}

/**
 * Shows the Google account picker through Credential Manager. It needs the Activity, which is why
 * it lives in the UI: create it with [rememberGoogleSignInLauncher] and pass the result to the
 * ViewModel.
 */
class GoogleSignInLauncher(private val context: Context) {

    /**
     * @param authorizedAccountsOnly true to offer only accounts that already signed in to this
     *   app, as re-authentication does; false to offer every account on the device.
     */
    @Suppress("SwallowedException") // Closing the picker is an answer (Cancelled), not an error.
    suspend fun signIn(authorizedAccountsOnly: Boolean): GoogleSignInResult {
        // Referenced directly (generated from google-services.json), so the release resource
        // shrinker keeps it; a lookup by name was stripped from release builds.
        val serverClientId = context.getString(R.string.default_web_client_id)
        if (serverClientId.isBlank()) return GoogleSignInResult.ClientIdMissing

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(authorizedAccountsOnly)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val credential = CredentialManager.create(context).getCredential(context, request).credential
            when {
                credential !is CustomCredential -> GoogleSignInResult.UnsupportedCredential

                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ->
                    GoogleSignInResult.UnexpectedCredential(credential.type)

                else -> GoogleIdTokenCredential.createFrom(credential.data).let {
                    GoogleSignInResult.Success(idToken = it.idToken, displayName = it.displayName, email = it.email)
                }
            }
        } catch (e: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            // Thrown both when the device has no Google account and when Google refuses this app
            // (package name or SHA-1 not registered): only the message tells them apart.
            GoogleSignInResult.NoCredential(e.message)
        } catch (e: GetCredentialException) {
            GoogleSignInResult.Failed(e.localizedMessage ?: e.message ?: "")
        } catch (e: GoogleIdTokenParsingException) {
            GoogleSignInResult.Failed(e.localizedMessage ?: e.message ?: "")
        }
    }
}

/**
 * Runs the picker and hands the result to [onResult]. If the screen leaves composition while the
 * picker is open, [onResult] gets [GoogleSignInResult.Cancelled], so the ViewModel never waits forever.
 */
suspend fun GoogleSignInLauncher.signInAndReport(
    authorizedAccountsOnly: Boolean,
    onResult: (GoogleSignInResult) -> Unit
) {
    val result = try {
        signIn(authorizedAccountsOnly)
    } catch (e: CancellationException) {
        onResult(GoogleSignInResult.Cancelled)
        throw e
    }
    onResult(result)
}

@Composable
fun rememberGoogleSignInLauncher(): GoogleSignInLauncher {
    val context = LocalContext.current
    return remember(context) { GoogleSignInLauncher(context) }
}
