package com.shopkeeper.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.GoogleSignInErrors
import com.shopkeeper.ui.util.GoogleSignInResult
import com.shopkeeper.ui.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed class AuthState {
    object CheckingLogin : AuthState()
    object Idle : AuthState()
    object Loading : AuthState()

    /**
     * Logging out: the user is already back on sign-in (it shows this as loading) while pending
     * changes upload, which can take a few seconds.
     */
    object SigningOut : AuthState()
    data class NeedsShopSetup(val email: String, val displayName: String) : AuthState()
    data class SelectExistingShop(val email: String, val availableShops: List<ShopInfo>) : AuthState()
    data class Authenticated(val email: String, val shopName: String, val shopId: String) : AuthState()
    data class Error(val message: UiText) : AuthState()

    /** Work is in progress: sign-in, shop setup or logout. Buttons that start new work are disabled. */
    val isBusy: Boolean get() = this is Loading || this is SigningOut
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

    /** The Google account picker is opening; the screen runs it with GoogleSignInLauncher. */
    fun onGoogleSignInStarted() {
        _authState.value = AuthState.Loading
    }

    /** Signs in to Firebase with the account the user picked, or shows why there is none. */
    fun onGoogleSignInResult(result: GoogleSignInResult) {
        when (result) {
            is GoogleSignInResult.Success -> viewModelScope.launch {
                _authState.value = AuthState.Loading
                authenticateWithFirebaseToken(result.idToken, result.displayName, result.email)
            }

            GoogleSignInResult.Cancelled -> _authState.value = AuthState.Idle

            is GoogleSignInResult.NoCredential -> {
                Log.w(TAG, "Google sign-in returned no credential: ${result.message}")
                _authState.value = AuthState.Error(GoogleSignInErrors.noCredentialMessage(result.message))
            }

            GoogleSignInResult.ClientIdMissing ->
                _authState.value =
                    AuthState.Error(UiText.StringResource(R.string.auth_error_google_client_id_missing))

            is GoogleSignInResult.UnexpectedCredential ->
                _authState.value =
                    AuthState.Error(UiText.StringResource(R.string.auth_error_unexpected_credential, result.type))

            GoogleSignInResult.UnsupportedCredential ->
                _authState.value =
                    AuthState.Error(UiText.StringResource(R.string.auth_error_unsupported_credential))

            is GoogleSignInResult.Failed ->
                _authState.value =
                    AuthState.Error(UiText.StringResource(R.string.auth_error_sign_in_failed, result.message))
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
        // A second tap while the first logout is still uploading changes does nothing.
        if (_authState.value is AuthState.SigningOut) return
        _authState.value = AuthState.SigningOut
        viewModelScope.launch {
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
