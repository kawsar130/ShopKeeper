package com.shopkeeper.ui.viewmodel

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.shopkeeper.ui.util.AppLanguage
import com.shopkeeper.ui.util.GoogleSignInResult
import com.shopkeeper.ui.util.UserMessage

// The Settings screen's contract with SettingsViewModel (ADR-0007): its state, actions, effects and
// dialogs. Split from SettingsViewModel.kt (P2-09).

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
    /** A Demo Mode shop: it stays on this phone, so Settings offers no sync. */
    val isDemoShop: Boolean = false,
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
