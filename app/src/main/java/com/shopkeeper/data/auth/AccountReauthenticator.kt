package com.shopkeeper.data.auth

import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/**
 * Confirms the signed-in user's identity again. Firebase only deletes an account whose last
 * sign-in is recent, so account deletion calls this first; without it `FirebaseUser.delete()`
 * fails with FirebaseAuthRecentLoginRequiredException for anyone signed in for a while.
 */
interface AccountReauthenticator {
    /** Throws if the user cancels, picks a different account, or the request fails. */
    suspend fun reauthenticate(context: Context, user: FirebaseUser)
}

/** Re-authenticates with the user's Google account through Credential Manager. */
class GoogleAccountReauthenticator : AccountReauthenticator {

    // Looked up by name like AuthViewModel does: the resource is generated from
    // google-services.json, which builds without Firebase config (CI) do not have.
    @SuppressLint("DiscouragedApi")
    override suspend fun reauthenticate(context: Context, user: FirebaseUser) {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        val serverClientId = if (resId != 0) context.getString(resId) else null
        check(!serverClientId.isNullOrBlank()) { "default_web_client_id is not configured" }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credential = CredentialManager.create(context).getCredential(context, request).credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Unexpected credential type: ${credential.type}"
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        // Fails with FirebaseAuthInvalidUserException if a different Google account was picked.
        user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
    }
}
