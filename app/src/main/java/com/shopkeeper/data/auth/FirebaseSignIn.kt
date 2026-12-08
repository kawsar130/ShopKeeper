package com.shopkeeper.data.auth

import com.google.firebase.auth.FirebaseAuth
import javax.inject.Inject

/** Who Firebase says is signed in on this device. */
data class SignedInUser(val uid: String, val email: String, val displayName: String?)

/**
 * The Firebase sign-in, as the session needs it: who is signed in, and signing out. Keeps
 * `FirebaseAuth` in the data layer (AGENTS.md rule 6); P3-05 grows this into an `AuthRepository`.
 */
class FirebaseSignIn @Inject constructor(private val auth: FirebaseAuth) {

    fun currentUser(): SignedInUser? = auth.currentUser?.let { user ->
        SignedInUser(uid = user.uid, email = user.email.orEmpty(), displayName = user.displayName)
    }

    fun signOut() {
        auth.signOut()
    }
}
