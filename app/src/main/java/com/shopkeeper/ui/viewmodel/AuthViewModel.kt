package com.shopkeeper.ui.viewmodel

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.GoogleNoCredentialCause
import com.shopkeeper.ui.util.GoogleSignInErrors
import com.shopkeeper.ui.util.GoogleSignInResult
import com.shopkeeper.ui.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Everything the sign-in screen shows (ADR-0007 part 2). */
@Immutable
data class AuthUiState(
    /** Signing in or opening Demo Mode; the buttons are disabled and show progress. */
    val isWorking: Boolean = false,
    val error: UiText? = null,
    /**
     * Google refused this app, found no account it could use without saying why (Android 14+
     * answers both the same way), or the build has no Google client ID. Trying again will not
     * help, so the error adds that Demo Mode works without Google sign-in.
     */
    val suggestDemoMode: Boolean = false
)

/** Every interaction on the sign-in screen (ADR-0007 part 3). */
sealed interface AuthAction {
    data object GoogleSignInClicked : AuthAction

    /** The Google account picker the route ran (ADR-0007 part 7) has finished. */
    data class GoogleSignInFinished(val result: GoogleSignInResult) : AuthAction

    data object DemoModeClicked : AuthAction
}

/** One-time things the sign-in screen does (ADR-0007 part 4). */
sealed interface AuthEffect {
    /** Run the account picker (it needs the Activity); the result comes back as [AuthAction.GoogleSignInFinished]. */
    data object LaunchGoogleSignIn : AuthEffect
}

/**
 * Sign-in: Google through Firebase, or Demo Mode. It only saves who signed in (and, for Demo Mode,
 * its shop); the session then moves the user on to shop setup or the shop (ADR-0007 part 9).
 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val userSession: UserSessionRepository,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    private val effectChannel = Channel<AuthEffect>(Channel.BUFFERED)
    val effects: Flow<AuthEffect> = effectChannel.receiveAsFlow()

    fun onAction(action: AuthAction) {
        when (action) {
            AuthAction.GoogleSignInClicked -> {
                if (_state.value.isWorking) return
                _state.value = AuthUiState(isWorking = true)
                effectChannel.trySend(AuthEffect.LaunchGoogleSignIn)
            }

            is AuthAction.GoogleSignInFinished -> onGoogleSignInResult(action.result)

            AuthAction.DemoModeClicked -> {
                if (_state.value.isWorking) return
                _state.value = AuthUiState(isWorking = true)
                viewModelScope.launch { openDemoShop() }
            }
        }
    }

    private fun onGoogleSignInResult(result: GoogleSignInResult) {
        when (result) {
            is GoogleSignInResult.Success -> viewModelScope.launch {
                signInToFirebase(result.idToken, result.displayName, result.email)
            }

            GoogleSignInResult.Cancelled -> _state.value = AuthUiState()

            is GoogleSignInResult.NoCredential -> {
                Log.w(TAG, "Google sign-in returned no credential: ${result.message}")
                showError(
                    GoogleSignInErrors.noCredentialMessage(result.message),
                    suggestDemoMode = GoogleSignInErrors.noCredentialCause(result.message) !=
                        GoogleNoCredentialCause.NO_ACCOUNT
                )
            }

            GoogleSignInResult.ClientIdMissing ->
                showError(UiText.StringResource(R.string.auth_error_google_client_id_missing), suggestDemoMode = true)

            is GoogleSignInResult.UnexpectedCredential ->
                showError(UiText.StringResource(R.string.auth_error_unexpected_credential, result.type))

            GoogleSignInResult.UnsupportedCredential ->
                showError(UiText.StringResource(R.string.auth_error_unsupported_credential))

            is GoogleSignInResult.Failed ->
                showError(
                    UiText.StringResource(R.string.auth_error_sign_in_failed, result.message),
                    suggestDemoMode = GoogleSignInErrors.isAppRejected(result.message)
                )
        }
    }

    private suspend fun signInToFirebase(idToken: String, displayName: String?, email: String?) {
        runCatching {
            val user = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await().user
            if (user == null) {
                showError(UiText.StringResource(R.string.auth_error_user_not_found))
                return
            }
            val effectiveEmail = user.email ?: email ?: ""
            val effectiveName = user.displayName ?: displayName ?: effectiveEmail.substringBefore("@")
            // The session now shows shop setup, which looks up this account's shops.
            userSession.saveUser(effectiveEmail, effectiveName, user.uid)
        }.onFailure { e ->
            // Leaving the screen cancels sign-in; that is not an error to show.
            if (e is CancellationException) throw e
            showError(UiText.StringResource(R.string.auth_error_generic, e.localizedMessage ?: e.message ?: ""))
        }
    }

    private suspend fun openDemoShop() {
        userSession.saveUserAndShop(
            email = DEMO_EMAIL,
            name = "Demo Shopkeeper",
            uid = "DEMO_USER",
            shopInfo = ShopInfo(
                shopId = "DEMO_SHOP_LOCAL",
                shopName = "Demo Local Shop",
                currencySymbol = "$",
                ownerEmail = DEMO_EMAIL,
                isOwner = true
            )
        )
        // The session opens the shop and seeds its demo products.
    }

    private fun showError(message: UiText, suggestDemoMode: Boolean = false) {
        _state.update { AuthUiState(error = message, suggestDemoMode = suggestDemoMode) }
    }

    private companion object {
        const val TAG = "AuthViewModel"
        const val DEMO_EMAIL = "demo@shopkeeper.local"
    }
}
