package com.shopkeeper.data.auth

import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/**
 * Confirms the signed-in user's identity again. Firebase only deletes an account whose last
 * sign-in is recent, so account deletion calls this first; without it `FirebaseUser.delete()`
 * fails with FirebaseAuthRecentLoginRequiredException for anyone signed in for a while.
 *
 * The Google ID token comes from the account picker, which the UI shows (it needs the Activity).
 */
interface AccountReauthenticator {
    /** Throws if the token is rejected, for example because a different account was picked. */
    suspend fun reauthenticate(user: FirebaseUser, googleIdToken: String)
}

/** Re-authenticates the Firebase user with a Google ID token. */
class GoogleAccountReauthenticator : AccountReauthenticator {

    override suspend fun reauthenticate(user: FirebaseUser, googleIdToken: String) {
        // Fails with FirebaseAuthInvalidUserException if a different Google account was picked.
        user.reauthenticate(GoogleAuthProvider.getCredential(googleIdToken, null)).await()
    }
}
