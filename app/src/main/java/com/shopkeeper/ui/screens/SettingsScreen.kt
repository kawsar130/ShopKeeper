package com.shopkeeper.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shopkeeper.R
import com.shopkeeper.data.export.CsvExporter
import com.shopkeeper.ui.screens.components.ShopSnackbarHost
import com.shopkeeper.ui.screens.components.ShopTopBar
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.util.LanguageManager
import com.shopkeeper.ui.util.ObserveEffects
import com.shopkeeper.ui.util.rememberGoogleSignInLauncher
import com.shopkeeper.ui.util.showUserMessage
import com.shopkeeper.ui.util.signInAndReport
import com.shopkeeper.ui.viewmodel.SettingsAction
import com.shopkeeper.ui.viewmodel.SettingsDialog
import com.shopkeeper.ui.viewmodel.SettingsEffect
import com.shopkeeper.ui.viewmodel.SettingsUiState
import com.shopkeeper.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

/**
 * The Settings destination: owns the [SettingsViewModel], shows its messages, opens the share
 * sheet and the Google account picker, applies a language, and hands logout and a deleted
 * account to the session (ADR-0007 part 1).
 *
 * @param onBack null where the tablet rail is the way back.
 * @param onDeletionFinish runs once the account and its data are deleted.
 */
@Composable
fun SettingsRoute(
    onBack: (() -> Unit)?,
    onOpenStaff: () -> Unit,
    onLogOut: () -> Unit,
    onDeletionFinish: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val googleSignIn = rememberGoogleSignInLauncher()

    // Account deletion asks for the Google account again; the picker needs the Activity, so it runs here.
    LaunchedEffect(state.isReauthenticationRequested) {
        if (state.isReauthenticationRequested) {
            googleSignIn.signInAndReport(authorizedAccountsOnly = true) { picked ->
                viewModel.onAction(SettingsAction.AccountPicked(picked))
            }
        }
    }

    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            // In its own coroutine, so a later effect never waits for a snackbar to go (ObserveEffects).
            is SettingsEffect.ShowMessage -> scope.launch { snackbarHostState.showUserMessage(effect.message, context) }

            is SettingsEffect.ShareExport -> {
                val share = CsvExporter.createShareIntent(effect.uri, effect.shopName, effect.exportedAt)
                context.startActivity(share)
            }

            is SettingsEffect.ApplyLanguage -> LanguageManager.setLanguage(effect.language)

            SettingsEffect.OpenStaff -> onOpenStaff()

            SettingsEffect.LogOut -> onLogOut()

            SettingsEffect.AccountDeleted -> onDeletionFinish()
        }
    }

    SettingsScreen(
        state = state.copy(language = LanguageManager.getCurrentLanguage()),
        onAction = viewModel::onAction,
        onBack = onBack,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    )
}

/**
 * The shop and account, sync and export, currency, language, logout and account deletion.
 * Stateless: everything comes from [state], and every tap goes to [onAction].
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = { ShopTopBar(title = stringResource(R.string.settings_title), onBack = onBack) },
        snackbarHost = { ShopSnackbarHost(snackbarHostState) }
    ) { padding ->
        SettingsContent(
            state = state,
            onAction = onAction,
            modifier = Modifier.padding(padding)
        )
    }
    SettingsDialogs(state = state, onAction = onAction)
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            // widthIn before fillMaxWidth: the other way round the fill wins and the cap never applies.
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(ShopSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(ShopSpacing.Large)
        ) {
            ProfileSection(
                shopName = state.shopName,
                email = state.email,
                isOwner = state.isOwner,
                onLogoutClick = { onAction(SettingsAction.LogoutClicked) }
            )
            StaffSection(onOpenStaff = { onAction(SettingsAction.StaffClicked) })
            SyncSection(
                isDemoShop = state.isDemoShop,
                isSyncing = state.isSyncing,
                showSyncSuccess = state.showSyncSuccess,
                lastSync = state.lastSyncTime,
                onExportClick = { onAction(SettingsAction.ExportClicked) },
                onSyncClick = { onAction(SettingsAction.SyncClicked) }
            )
            CurrencySection(
                currency = state.currencySymbol,
                onCurrencyChange = { onAction(SettingsAction.CurrencyChosen(it)) }
            )
            LanguageSection(
                currentLang = state.language,
                onLanguageClick = { onAction(SettingsAction.LanguageClicked) }
            )
            PrivacySection(onDeleteAccountClick = { onAction(SettingsAction.DeleteAccountClicked) })
        }
    }
}

/** The dialog the state says is open. */
@Composable
private fun SettingsDialogs(state: SettingsUiState, onAction: (SettingsAction) -> Unit) {
    val dismiss = { onAction(SettingsAction.DialogDismissed) }
    when (state.dialog) {
        SettingsDialog.Language -> LanguageDialog(
            currentLang = state.language,
            onChoose = { onAction(SettingsAction.LanguageChosen(it)) },
            onDismiss = dismiss
        )

        SettingsDialog.Logout -> LogoutDialog(
            pendingCount = state.pendingCount,
            onConfirm = { onAction(SettingsAction.LogoutConfirmed) },
            onDismiss = dismiss
        )

        SettingsDialog.DeleteAccount -> DeleteAccountDialog(
            isOwner = state.isOwner,
            isDeletingAccount = state.isDeletingAccount,
            onConfirm = { onAction(SettingsAction.DeleteAccountConfirmed) },
            onDismiss = dismiss
        )

        null -> Unit
    }
}
