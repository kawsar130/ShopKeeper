package com.shopkeeper.ui.viewmodel

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.shopkeeper.R
import com.shopkeeper.data.auth.AccountReauthenticator
import com.shopkeeper.data.export.InventoryExporter
import com.shopkeeper.data.repository.NotShopOwnerException
import com.shopkeeper.data.repository.NothingToExportException
import com.shopkeeper.data.repository.OfflineException
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.AppLanguage
import com.shopkeeper.ui.util.GoogleSignInErrors
import com.shopkeeper.ui.util.GoogleSignInResult
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** The dialog open on the Settings screen, if any. */
enum class SettingsDialog { Logout, DeleteAccount, Language }

/** Everything the Settings screen shows (ADR-0007 part 2). */
@Immutable
data class SettingsUiState(
    val shopName: String = "",
    val currencySymbol: String = "$",
    val email: String = "",
    /** Only the owner deletes the shop with the account; staff leave it. */
    val isOwner: Boolean = true,
    /** Epoch millis of the last manual sync, or 0 for never. */
    val lastSyncTime: Long = 0L,
    val isSyncing: Boolean = false,
    /** Set after a manual sync succeeds, until the screen is left. */
    val showSyncSuccess: Boolean = false,
    /** Unsynced changes; the logout dialog warns about them. */
    val pendingCount: Int = 0,
    val isDeletingAccount: Boolean = false,
    /** The screen shows the Google account picker while this is set (account deletion). */
    val isReauthenticationRequested: Boolean = false,
    val dialog: SettingsDialog? = null,
    /** The app language. The route fills it in, because changing it restarts the activity. */
    val language: AppLanguage = AppLanguage.SYSTEM
)

/** Every interaction on the Settings screen (ADR-0007 part 3). */
sealed interface SettingsAction {
    data object StaffClicked : SettingsAction
    data object SyncClicked : SettingsAction
    data object ExportClicked : SettingsAction
    data class CurrencyChosen(val symbol: String) : SettingsAction
    data object LogoutClicked : SettingsAction
    data object LogoutConfirmed : SettingsAction
    data object LanguageClicked : SettingsAction
    data class LanguageChosen(val language: AppLanguage) : SettingsAction
    data object DeleteAccountClicked : SettingsAction
    data object DeleteAccountConfirmed : SettingsAction
    data object DialogDismissed : SettingsAction

    /** What the Google account picker returned, when the screen showed it for account deletion. */
    data class AccountPicked(val result: GoogleSignInResult) : SettingsAction
}

/** One-time things the Settings screen does (ADR-0007 part 4). */
sealed interface SettingsEffect {
    data class ShowMessage(val message: UserMessage) : SettingsEffect

    /** Open the share sheet for the inventory export, written at [exportedAt] (epoch millis). */
    data class ShareExport(val uri: Uri, val shopName: String, val exportedAt: Long) : SettingsEffect

    /** Open the Staff screen. */
    data object OpenStaff : SettingsEffect

    /** Switch the app language; the route applies it, because that restarts the activity. */
    data class ApplyLanguage(val language: AppLanguage) : SettingsEffect

    /** The user confirmed logging out; the session does it (ADR-0007 part 6). */
    data object LogOut : SettingsEffect

    /** The account and its data are gone; the session returns to sign-in. */
    data object AccountDeleted : SettingsEffect
}

/**
 * The Settings screen: the shop and account, manual sync, the CSV export, the currency, the
 * language, logout and account deletion. Logging out and the end of account deletion go to the
 * session through effects; the ViewModel only does the shop's and the account's part.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userSession: UserSessionRepository,
    private val productRepository: ProductRepository,
    private val auth: FirebaseAuth,
    private val reauthenticator: AccountReauthenticator,
    private val exporter: InventoryExporter,
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val showSyncSuccess = MutableStateFlow(false)
    private val isDeletingAccount = MutableStateFlow(false)

    /**
     * Account deletion asks the user to confirm their Google account here. The screen shows the
     * account picker while it is requested and answers with [SettingsAction.AccountPicked].
     */
    private val reauthentication = PendingRequest<GoogleSignInResult>()

    private val effectChannel = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = effectChannel.receiveAsFlow()

    private val session = combine(
        userSession.shopNameFlow,
        userSession.currencySymbolFlow,
        userSession.userEmailFlow,
        userSession.isOwnerFlow,
        userSession.lastSyncTimeFlow
    ) { shopName, currency, email, isOwner, lastSync -> Session(shopName, currency, email, isOwner, lastSync) }

    private val work = combine(
        isSyncing,
        showSyncSuccess,
        isDeletingAccount,
        reauthentication.isRequested,
        productRepository.pendingCount
    ) { syncing, synced, deleting, reauth, pending -> Work(syncing, synced, deleting, reauth, pending) }

    val state: StateFlow<SettingsUiState> = combine(
        session,
        work,
        savedState.getStateFlow<String?>(KEY_DIALOG, null)
    ) { session, work, dialog ->
        SettingsUiState(
            shopName = session.shopName,
            currencySymbol = session.currency,
            email = session.email,
            isOwner = session.isOwner,
            lastSyncTime = session.lastSync,
            isSyncing = work.syncing,
            showSyncSuccess = work.synced,
            pendingCount = work.pending,
            isDeletingAccount = work.deleting,
            isReauthenticationRequested = work.reauth,
            // A saved name that no longer matches (an entry renamed in an update) opens nothing.
            dialog = SettingsDialog.entries.firstOrNull { it.name == dialog }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState())

    fun onAction(action: SettingsAction) {
        when (action) {
            SettingsAction.StaffClicked -> send(SettingsEffect.OpenStaff)

            SettingsAction.SyncClicked -> syncNow()

            SettingsAction.ExportClicked -> exportInventory()

            is SettingsAction.CurrencyChosen -> updateCurrency(action.symbol)

            SettingsAction.LogoutClicked -> openDialog(SettingsDialog.Logout)

            SettingsAction.LogoutConfirmed -> {
                closeDialog()
                send(SettingsEffect.LogOut)
            }

            SettingsAction.LanguageClicked -> openDialog(SettingsDialog.Language)

            is SettingsAction.LanguageChosen -> {
                closeDialog()
                send(SettingsEffect.ApplyLanguage(action.language))
            }

            SettingsAction.DeleteAccountClicked -> openDialog(SettingsDialog.DeleteAccount)

            SettingsAction.DeleteAccountConfirmed -> deleteAccountAndData()

            // The deletion dialog stays while the deletion runs; it cannot be dismissed half-way.
            SettingsAction.DialogDismissed -> if (!isDeletingAccount.value) closeDialog()

            is SettingsAction.AccountPicked -> reauthentication.answer(action.result)
        }
    }

    private fun openDialog(dialog: SettingsDialog) {
        savedState[KEY_DIALOG] = dialog.name
    }

    private fun closeDialog() {
        savedState[KEY_DIALOG] = null
    }

    /** Changes the shop currency in the cloud first; only the owner can, and only online. */
    private fun updateCurrency(newCurrency: String) {
        viewModelScope.launch {
            val result = productRepository.updateShopCurrency(newCurrency)
            show(
                result.fold(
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
            )
        }
    }

    private fun syncNow() {
        if (isSyncing.value) return
        if (!productRepository.networkMonitor.isCurrentlyOnline()) {
            show(UserMessage.error(UiText.StringResource(R.string.settings_sync_offline_error)))
            return
        }

        isSyncing.value = true
        viewModelScope.launch {
            try {
                val currentShopId = userSession.getShopId()
                if (currentShopId.isNotEmpty()) {
                    productRepository.pushPendingChanges(currentShopId)
                }
                val syncResult = productRepository.syncFromRemote()
                if (syncResult.isSuccess) {
                    showSyncSuccess.value = true
                    userSession.updateLastSyncTime(System.currentTimeMillis())
                    show(UserMessage.success(UiText.StringResource(R.string.settings_sync_success)))
                } else {
                    val err = syncResult.exceptionOrNull()?.message ?: "Unknown sync error"
                    show(UserMessage.error(UiText.StringResource(R.string.settings_sync_failed, err)))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                show(UserMessage.error(UiText.StringResource(R.string.settings_sync_failed, e.message ?: "")))
            } finally {
                isSyncing.value = false
            }
        }
    }

    private fun exportInventory() {
        viewModelScope.launch {
            exporter.export()
                .onSuccess { export ->
                    show(UserMessage.success(UiText.StringResource(R.string.settings_export_success)))
                    send(SettingsEffect.ShareExport(export.uri, userSession.shopNameFlow.first(), export.exportedAt))
                }
                .onFailure { error ->
                    show(
                        if (error is NothingToExportException) {
                            UserMessage.info(UiText.StringResource(R.string.settings_export_empty))
                        } else {
                            failure(R.string.settings_export_error, error)
                        }
                    )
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
     * signed-in user for that), then the account. Every failure is reported, and
     * [SettingsEffect.AccountDeleted] is sent only when everything was deleted.
     */
    private fun deleteAccountAndData() {
        // A second tap on Delete before the dialog redraws: the deletion already running wins.
        if (isDeletingAccount.value) return
        if (!productRepository.networkMonitor.isCurrentlyOnline()) {
            show(UserMessage.error(UiText.StringResource(R.string.error_delete_account_offline)))
            return
        }

        isDeletingAccount.value = true
        viewModelScope.launch {
            try {
                val currentShopId = userSession.getShopId()
                val isDemoShop = currentShopId.isEmpty() || currentShopId.startsWith("DEMO", ignoreCase = true)

                if (!isDemoShop) {
                    val user = auth.currentUser
                    if (user == null) {
                        show(UserMessage.error(UiText.StringResource(R.string.account_delete_signed_out)))
                        return@launch
                    }

                    // 1. Confirm identity so the account deletion in step 3 cannot be refused.
                    val reauthFailure = reauthenticator.confirm(user, reauthentication.request())
                    if (reauthFailure != null) {
                        show(reauthFailure)
                        return@launch
                    }

                    // 2. Owner: delete the shop and its products. Staff: leave the shop.
                    if (!cloudDataDeleted) {
                        val cloudFailure = deleteCloudData(user, currentShopId)
                        if (cloudFailure != null) {
                            show(cloudFailure)
                            return@launch
                        }
                        cloudDataDeleted = true
                    }

                    // 3. Delete the Firebase Auth account.
                    try {
                        user.delete().await()
                    } catch (e: Exception) {
                        show(failure(R.string.account_delete_auth_failed, e))
                        return@launch
                    }
                }

                // 4. Purge everything on this device.
                productRepository.stopRealtimeSync()
                productRepository.clearLocalData()
                userSession.clearSession()
                cloudDataDeleted = false
                closeDialog()
                send(SettingsEffect.AccountDeleted)
            } catch (e: CancellationException) {
                // The ViewModel was cleared or a newer request replaced this one: not a failure to report.
                throw e
            } catch (e: Exception) {
                show(failure(R.string.settings_account_deletion_failed, e))
            } finally {
                isDeletingAccount.value = false
            }
        }
    }

    /** Owner: deletes the shop and its products. Staff: leaves the shop. Returns the failure to show. */
    private suspend fun deleteCloudData(user: FirebaseUser, shopId: String): UserMessage? {
        val email = user.email?.takeIf { it.isNotBlank() } ?: userSession.getEmail()
        // Read the session directly, not state.value.isOwner: the UiState defaults to `true` and
        // only follows the session while the screen collects it.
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

    private fun show(message: UserMessage) = send(SettingsEffect.ShowMessage(message))

    private fun send(effect: SettingsEffect) {
        effectChannel.trySend(effect)
    }

    private data class Session(
        val shopName: String,
        val currency: String,
        val email: String,
        val isOwner: Boolean,
        val lastSync: Long
    )

    private data class Work(
        val syncing: Boolean,
        val synced: Boolean,
        val deleting: Boolean,
        val reauth: Boolean,
        val pending: Int
    )

    private companion object {
        const val KEY_DIALOG = "settings_dialog"
        const val STOP_TIMEOUT_MS = 5_000L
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

/** An error message that names what failed and why. */
private fun failure(@StringRes message: Int, cause: Throwable): UserMessage {
    val text = UiText.StringResource(message, cause.message ?: "")
    return UserMessage.error(text)
}
