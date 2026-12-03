package com.shopkeeper.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.GoogleSignInErrors
import com.shopkeeper.ui.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

sealed class AuthState {
    object CheckingLogin : AuthState()
    object Idle : AuthState()
    object Loading : AuthState()
    data class NeedsShopSetup(val email: String, val displayName: String) : AuthState()
    data class SelectExistingShop(val email: String, val availableShops: List<ShopInfo>) : AuthState()
    data class Authenticated(val email: String, val shopName: String, val shopId: String) : AuthState()
    data class Error(val message: UiText) : AuthState()
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val userSession: UserSessionRepository,
    private val productRepository: ProductRepository,
    private val auth: FirebaseAuth
) : ViewModel() {

    private companion object {
        const val TAG = "AuthViewModel"
    }

    private val _authState = MutableStateFlow<AuthState>(AuthState.CheckingLogin)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        checkCurrentLogin()
    }

    fun checkCurrentLogin() {
        viewModelScope.launch {
            val currentUser = auth.currentUser
            val savedShopId = userSession.getShopId()

            if (currentUser != null && savedShopId.isNotEmpty()) {
                val email = currentUser.email ?: ""
                val shopName = userSession.shopNameFlow.first()
                _authState.value = AuthState.Authenticated(email, shopName, savedShopId)
                productRepository.startRealtimeSync(savedShopId)
                return@launch
            }

            if (savedShopId.isNotEmpty()) {
                val email = userSession.userEmailFlow.first()
                val shopName = userSession.shopNameFlow.first()
                _authState.value = AuthState.Authenticated(email, shopName, savedShopId)
                productRepository.startRealtimeSync(savedShopId)
                return@launch
            }

            if (currentUser != null) {
                val email = currentUser.email ?: ""
                val name = currentUser.displayName ?: email.substringBefore("@")
                userSession.saveUser(email, name, currentUser.uid)
                resolveUserShops(email, currentUser.uid, name)
                return@launch
            }

            _authState.value = AuthState.Idle
        }
    }

    /**
     * Modern Google Authentication via Jetpack Credential Manager.
     */
    fun signInWithCredentialManager(context: Context) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                val credentialManager = CredentialManager.create(context)
                // Referenced directly (generated from google-services.json), so the release
                // resource shrinker keeps it; a lookup by name was stripped from release builds.
                val serverClientId = context.getString(R.string.default_web_client_id)

                if (serverClientId.isBlank()) {
                    _authState.value = AuthState.Error(UiText.StringResource(R.string.auth_error_google_client_id_missing))
                    return@launch
                }

                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(serverClientId)
                    .setAutoSelectEnabled(false)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(
                    request = request,
                    context = context
                )

                handleCredential(result.credential)
            } catch (e: GetCredentialCancellationException) {
                _authState.value = AuthState.Idle
            } catch (e: NoCredentialException) {
                // Thrown both when the device has no Google account and when Google refuses
                // this app (package name / SHA-1 not registered): only the message tells them apart.
                Log.w(TAG, "Google sign-in returned no credential: ${e.message}")
                _authState.value = AuthState.Error(GoogleSignInErrors.noCredentialMessage(e.message))
            } catch (e: Exception) {
                _authState.value = AuthState.Error(
                    UiText.StringResource(R.string.auth_error_sign_in_failed, e.localizedMessage ?: e.message ?: "")
                )
            }
        }
    }

    private suspend fun handleCredential(credential: Credential) {
        when (credential) {
            is CustomCredential -> {
                if (credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
                    authenticateWithFirebaseToken(
                        idToken = googleIdToken.idToken,
                        displayName = googleIdToken.displayName,
                        email = googleIdToken.email
                    )
                } else {
                    _authState.value = AuthState.Error(
                        UiText.StringResource(R.string.auth_error_unexpected_credential, credential.type)
                    )
                }
            }
            else -> {
                _authState.value = AuthState.Error(UiText.StringResource(R.string.auth_error_unsupported_credential))
            }
        }
    }

    private suspend fun authenticateWithFirebaseToken(idToken: String, displayName: String?, email: String?) {
        try {
            val cred = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = auth.signInWithCredential(cred).await()
            val user = authResult.user
            if (user != null) {
                val effectiveEmail = user.email ?: email ?: ""
                val effectiveName = user.displayName ?: displayName ?: effectiveEmail.substringBefore("@")
                userSession.saveUser(effectiveEmail, effectiveName, user.uid)
                resolveUserShops(effectiveEmail, user.uid, effectiveName)
            } else {
                _authState.value = AuthState.Error(UiText.StringResource(R.string.auth_error_user_not_found))
            }
        } catch (e: Exception) {
            _authState.value = AuthState.Error(
                UiText.StringResource(R.string.auth_error_generic, e.localizedMessage ?: e.message ?: "")
            )
        }
    }

    private suspend fun resolveUserShops(email: String, uid: String, name: String) {
        val foundShopsResult = productRepository.findUserShops(email, uid)
        if (foundShopsResult.isFailure) {
            // Never treat a failed lookup as "no shops": that sends an existing owner or staff
            // member to shop setup, where they could create a duplicate, empty shop.
            val err = foundShopsResult.exceptionOrNull()
            Log.e(TAG, "resolveUserShops: shop lookup failed: ${err?.message}", err)
            _authState.value = AuthState.Error(
                UiText.StringResource(R.string.auth_error_shop_lookup_failed, err?.localizedMessage ?: err?.message ?: "")
            )
            return
        }
        val existingShops = foundShopsResult.getOrThrow()

        if (existingShops.size == 1) {
            selectExistingShop(existingShops.first())
        } else if (existingShops.size > 1) {
            _authState.value = AuthState.SelectExistingShop(email, existingShops)
        } else {
            _authState.value = AuthState.NeedsShopSetup(email, name)
        }
    }

    fun createNewShop(shopName: String, currency: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val trimmedName = shopName.trim().ifEmpty { "My Shop" }
            val trimmedCurrency = currency.trim().ifEmpty { "$" }
            val ownerEmail = userSession.getEmail()
            val uid = auth.currentUser?.uid ?: ""

            val createResult = productRepository.createShop(
                shopName = trimmedName,
                currency = trimmedCurrency,
                ownerEmail = ownerEmail,
                ownerUid = uid
            )

            if (createResult.isSuccess) {
                val createdShop = createResult.getOrThrow()
                userSession.saveShopInfo(createdShop)
                productRepository.startRealtimeSync(createdShop.shopId)
                _authState.value = AuthState.Authenticated(ownerEmail, createdShop.shopName, createdShop.shopId)
            } else {
                val err = createResult.exceptionOrNull()?.message ?: ""
                _authState.value = AuthState.Error(UiText.StringResource(R.string.auth_error_shop_creation_failed, err))
            }
        }
    }

    fun selectExistingShop(shop: ShopInfo) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            userSession.saveShopInfo(shop)
            productRepository.syncFromRemote()
            productRepository.startRealtimeSync(shop.shopId)
            _authState.value = AuthState.Authenticated(
                email = userSession.getEmail(),
                shopName = shop.shopName,
                shopId = shop.shopId
            )
        }
    }

    fun resetToShopSetup() {
        viewModelScope.launch {
            val email = userSession.getEmail()
            val name = userSession.userNameFlow.first()
            _authState.value = AuthState.NeedsShopSetup(email, name)
        }
    }

    fun continueInDemoMode() {
        viewModelScope.launch {
            val demoShopId = "DEMO_SHOP_LOCAL"
            val demoShopName = "Demo Local Shop"
            userSession.saveUser(
                email = "demo@shopkeeper.local",
                name = "Demo Shopkeeper",
                uid = "DEMO_USER"
            )
            userSession.saveShopInfo(
                ShopInfo(
                    shopId = demoShopId,
                    shopName = demoShopName,
                    currencySymbol = "$",
                    ownerEmail = "demo@shopkeeper.local",
                    isOwner = true
                )
            )
            productRepository.seedDemoProductsIfEmpty()
            _authState.value = AuthState.Authenticated("demo@shopkeeper.local", demoShopName, demoShopId)
        }
    }

    fun showError(msg: UiText) {
        _authState.value = AuthState.Error(msg)
    }


    /**
     * Signs out without losing data. Unsynced changes are uploaded first while the user is
     * still signed in; any that cannot be uploaded stay on the device for their shop and
     * upload the next time anyone signs in to it.
     */
    fun logout() {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                val kept = productRepository.prepareForLogout()
                if (kept > 0) Log.i(TAG, "Logout kept $kept unsynced change(s) on this device")
            } catch (e: Exception) {
                Log.e(TAG, "Logout: could not prepare local data: ${e.message}", e)
            }
            try {
                auth.signOut()
            } catch (e: Exception) {
                Log.w(TAG, "Logout: signOut failed: ${e.message}")
            }
            userSession.clearSession()
            _authState.value = AuthState.Idle
        }
    }

    fun signOut() {
        logout()
    }
}
