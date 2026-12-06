package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.shopkeeper.R
import com.shopkeeper.data.auth.AccountReauthenticator
import com.shopkeeper.data.model.StaffMember
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.DemoModeException
import com.shopkeeper.data.repository.NotShopOwnerException
import com.shopkeeper.data.repository.NothingToExportException
import com.shopkeeper.data.repository.OfflineException
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.GoogleSignInErrors
import com.shopkeeper.ui.util.GoogleSignInResult
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userSession: UserSessionRepository,
    private val productRepository: ProductRepository,
    private val auth: FirebaseAuth,
    private val reauthenticator: AccountReauthenticator
) : ViewModel() {

    val shopName: StateFlow<String> = userSession.shopNameFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "My Shop")

    val currencySymbol: StateFlow<String> = userSession.currencySymbolFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "$")

    val userEmail: StateFlow<String> = userSession.userEmailFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val isOwner: StateFlow<Boolean> = userSession.isOwnerFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val shopId: StateFlow<String> = userSession.shopIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val lastSyncTime: StateFlow<Long> = userSession.lastSyncTimeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val syncStatus: StateFlow<SyncStatus> = productRepository.syncStatus

    /** Unsynced changes of the signed-in shop; the logout dialog warns about them. */
    val pendingCount: StateFlow<Int> = productRepository.pendingCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _showSyncSuccess = MutableStateFlow(false)
    val showSyncSuccess: StateFlow<Boolean> = _showSyncSuccess.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    /**
     * Account deletion asks the user to confirm their Google account here. The screen shows the
     * account picker while [PendingRequest.isRequested] is true and passes back what it returned.
     */
    val reauthentication = PendingRequest<GoogleSignInResult>()

    private val _staffMembers = MutableStateFlow<List<StaffMember>>(emptyList())
    val staffMembers: StateFlow<List<StaffMember>> = _staffMembers.asStateFlow()

    private val _message = MutableSharedFlow<UserMessage>()
    val message: SharedFlow<UserMessage> = _message.asSharedFlow()

    init {
        loadStaff()
    }

    /** Changes the shop currency in the cloud first; only the owner can, and only online. */
    fun updateCurrencySymbol(newCurrency: String) {
        viewModelScope.launch {
            val result = productRepository.updateShopCurrency(newCurrency)
            val message = result.fold(
                onSuccess = { UserMessage.success(UiText.StringResource(R.string.settings_currency_updated, newCurrency)) },
                onFailure = { error ->
                    UserMessage.error(
                        when (error) {
                            is NotShopOwnerException -> UiText.StringResource(R.string.settings_currency_owner_only)
                            is OfflineException -> UiText.StringResource(R.string.settings_currency_offline)
                            else -> UiText.StringResource(R.string.settings_currency_failed, error.message ?: "")
                        }
                    )
                }
            )
            _message.emit(message)
        }
    }

    fun triggerManualSync() {
        if (!productRepository.networkMonitor.isCurrentlyOnline()) {
            viewModelScope.launch { _message.emit(UserMessage.error(UiText.StringResource(R.string.settings_sync_offline_error))) }
            return
        }

        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val currentShopId = userSession.getShopId()
                if (currentShopId.isNotEmpty()) {
                    productRepository.pushPendingChanges(currentShopId)
                }
                val syncResult = productRepository.syncFromRemote()
                if (syncResult.isSuccess) {
                    _showSyncSuccess.value = true
                    userSession.updateLastSyncTime(System.currentTimeMillis())
                    _message.emit(UserMessage.success(UiText.StringResource(R.string.settings_sync_success)))
                } else {
                    val err = syncResult.exceptionOrNull()?.message ?: "Unknown sync error"
                    _message.emit(UserMessage.error(UiText.StringResource(R.string.settings_sync_failed, err)))
                }
            } catch (e: Exception) {
                _message.emit(UserMessage.error(UiText.StringResource(R.string.settings_sync_failed, e.message ?: "")))
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun syncNow() {
        triggerManualSync()
    }

    fun exportInventory(cacheDir: File, onFileReady: ((File) -> Unit)? = null) {
        viewModelScope.launch {
            val result = productRepository.exportInventoryToCsv(cacheDir)
            if (result.isSuccess) {
                val file = result.getOrThrow()
                _message.emit(UserMessage.success(UiText.StringResource(R.string.settings_export_success)))
                onFileReady?.invoke(file)
            } else {
                val error = result.exceptionOrNull()
                _message.emit(
                    if (error is NothingToExportException) {
                        UserMessage.info(UiText.StringResource(R.string.settings_export_empty))
                    } else {
                        UserMessage.error(UiText.StringResource(R.string.settings_export_error, error?.message ?: ""))
                    }
                )
            }
        }
    }

    fun loadStaff() {
        if (!productRepository.networkMonitor.isCurrentlyOnline()) return
        viewModelScope.launch {
            val result = productRepository.getStaffList()
            if (result.isSuccess) {
                _staffMembers.value = result.getOrNull() ?: emptyList()
            }
        }
    }

    fun addStaff(email: String) {
        if (!isOwner.value) {
            viewModelScope.launch { _message.emit(UserMessage.error(UiText.StringResource(R.string.staff_owner_only_error))) }
            return
        }

        if (!productRepository.networkMonitor.isCurrentlyOnline()) {
            viewModelScope.launch { _message.emit(UserMessage.error(UiText.StringResource(R.string.staff_add_offline_error))) }
            return
        }

        val trimmed = email.trim().lowercase()
        if (trimmed.isEmpty() || !trimmed.contains("@")) {
            viewModelScope.launch { _message.emit(UserMessage.error(UiText.StringResource(R.string.staff_error_invalid_email))) }
            return
        }

        viewModelScope.launch {
            val result = productRepository.addStaffMember(trimmed)
            if (result.isSuccess) {
                _message.emit(UserMessage.success(UiText.StringResource(R.string.staff_added_success, trimmed)))
                loadStaff()
            } else {
                _message.emit(UserMessage.error(staffErrorText(result.exceptionOrNull(), R.string.staff_add_failed)))
            }
        }
    }

    fun removeStaff(email: String) {
        if (!isOwner.value) {
            viewModelScope.launch { _message.emit(UserMessage.error(UiText.StringResource(R.string.staff_owner_only_error))) }
            return
        }

        if (!productRepository.networkMonitor.isCurrentlyOnline()) {
            viewModelScope.launch { _message.emit(UserMessage.error(UiText.StringResource(R.string.staff_remove_offline_error))) }
            return
        }

        viewModelScope.launch {
            val result = productRepository.removeStaffMember(email.trim().lowercase())
            if (result.isSuccess) {
                _message.emit(UserMessage.success(UiText.StringResource(R.string.staff_removed_success)))
                loadStaff()
            } else {
                _message.emit(UserMessage.error(staffErrorText(result.exceptionOrNull(), R.string.staff_remove_failed)))
            }
        }
    }

    /** Set once the shop's cloud data is gone, so a retry only has to remove the account. */
    private var cloudDataDeleted = false

    /**
     * Permanently deletes the user's account and cloud data (Google Play account-deletion policy).
     *
     * Order matters: the user confirms their Google account first, because Firebase refuses to
     * delete an account without a recent sign-in. Cloud data is deleted next (Firestore needs the
     * signed-in user for that), then the account. Every failure is reported and [onSuccess] runs
     * only when everything was deleted.
     */
    fun deleteAccountAndData(onSuccess: () -> Unit) {
        // A second tap on Delete before the dialog redraws: the deletion already running wins.
        if (_isDeletingAccount.value) return
        if (!productRepository.networkMonitor.isCurrentlyOnline()) {
            viewModelScope.launch {
                _message.emit(UserMessage.error(UiText.StringResource(R.string.error_delete_account_offline)))
            }
            return
        }

        viewModelScope.launch {
            _isDeletingAccount.value = true
            try {
                val currentShopId = userSession.getShopId()
                val isDemoShop = currentShopId.isEmpty() || currentShopId.startsWith("DEMO", ignoreCase = true)

                if (!isDemoShop) {
                    val user = auth.currentUser
                    if (user == null) {
                        _message.emit(UserMessage.error(UiText.StringResource(R.string.account_delete_signed_out)))
                        return@launch
                    }

                    // 1. Confirm identity so the account deletion in step 3 cannot be refused.
                    val reauthFailure = reauthenticator.confirm(user, reauthentication.request())
                    if (reauthFailure != null) {
                        _message.emit(reauthFailure)
                        return@launch
                    }

                    // 2. Owner: delete the shop and its products. Staff: leave the shop.
                    if (!cloudDataDeleted) {
                        val cloudFailure = deleteCloudData(user, currentShopId)
                        if (cloudFailure != null) {
                            _message.emit(cloudFailure)
                            return@launch
                        }
                        cloudDataDeleted = true
                    }

                    // 3. Delete the Firebase Auth account.
                    try {
                        user.delete().await()
                    } catch (e: Exception) {
                        _message.emit(UserMessage.error(UiText.StringResource(R.string.account_delete_auth_failed, e.message ?: "")))
                        return@launch
                    }
                }

                // 4. Purge everything on this device.
                productRepository.stopRealtimeSync()
                productRepository.clearLocalData()
                userSession.clearSession()
                cloudDataDeleted = false
                onSuccess()
            } catch (e: CancellationException) {
                // The ViewModel was cleared or a newer request replaced this one: not a failure to report.
                throw e
            } catch (e: Exception) {
                _message.emit(UserMessage.error(UiText.StringResource(R.string.settings_account_deletion_failed, e.message ?: "")))
            } finally {
                _isDeletingAccount.value = false
            }
        }
    }

    /** Owner: deletes the shop and its products. Staff: leaves the shop. Returns the failure to show. */
    private suspend fun deleteCloudData(user: FirebaseUser, shopId: String): UserMessage? {
        val email = user.email?.takeIf { it.isNotBlank() } ?: userSession.getEmail()
        // Read the session directly: isOwner is a WhileSubscribed StateFlow that reports its
        // initial `true` when nothing is collecting it.
        val isShopOwner = userSession.isOwnerFlow.first()
        val result = if (isShopOwner) {
            productRepository.deleteShopInCloud(shopId)
        } else {
            productRepository.leaveShop(shopId, email)
        }
        val error = result.exceptionOrNull() ?: return null
        val msg = if (isShopOwner) R.string.account_delete_cloud_failed else R.string.account_delete_leave_shop_failed
        return UserMessage.error(UiText.StringResource(msg, error.message ?: ""))
    }

    private fun staffErrorText(error: Throwable?, failedMessage: Int): UiText = if (error is DemoModeException) {
        UiText.StringResource(R.string.staff_demo_mode_error)
    } else {
        UiText.StringResource(failedMessage, error?.message ?: "")
    }
}

/**
 * Re-authenticates [user] with the account picked for account deletion. Returns the message to
 * show if that did not happen, or null when the user is confirmed.
 */
private suspend fun AccountReauthenticator.confirm(
    user: FirebaseUser,
    picked: GoogleSignInResult
): UserMessage? = when (picked) {
    is GoogleSignInResult.Success -> try {
        reauthenticate(user, picked.idToken)
        null
    } catch (e: FirebaseException) {
        UserMessage.error(UiText.StringResource(R.string.account_delete_reauth_failed, e.message ?: ""))
    }

    GoogleSignInResult.Cancelled -> UserMessage.info(UiText.StringResource(R.string.account_delete_reauth_cancelled))

    is GoogleSignInResult.NoCredential -> UserMessage.error(GoogleSignInErrors.noCredentialMessage(picked.message))

    GoogleSignInResult.ClientIdMissing ->
        UserMessage.error(UiText.StringResource(R.string.auth_error_google_client_id_missing))

    is GoogleSignInResult.UnexpectedCredential ->
        UserMessage.error(UiText.StringResource(R.string.auth_error_unexpected_credential, picked.type))

    GoogleSignInResult.UnsupportedCredential ->
        UserMessage.error(UiText.StringResource(R.string.auth_error_unsupported_credential))

    is GoogleSignInResult.Failed ->
        UserMessage.error(UiText.StringResource(R.string.account_delete_reauth_failed, picked.message))
}
