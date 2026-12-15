package com.shopkeeper.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shopkeeper.R
import com.shopkeeper.data.export.CsvExporter
import com.shopkeeper.ui.screens.components.ShopDialogCard
import com.shopkeeper.ui.screens.components.ShopSnackbarHost
import com.shopkeeper.ui.screens.components.ShopTopBar
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.bodyCompact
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

@Composable
fun DeleteAccountDialogContent(
    isOwner: Boolean,
    isDeletingAccount: Boolean,
    onCancel: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
    initialAcknowledged: Boolean = false
) {
    // Saved like the dialog itself, so rotation or process death does not untick it (ADR-0007 part 8).
    var isAcknowledged by rememberSaveable { mutableStateOf(initialAcknowledged) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.DeleteForever,
                // The title below says it.
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(modifier = Modifier.height(ShopSpacing.Large))

        Text(
            text = stringResource(R.string.dialog_delete_account_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(ShopSpacing.Small))

        Text(
            text = if (isOwner) {
                stringResource(R.string.dialog_delete_account_owner_desc)
            } else {
                stringResource(R.string.dialog_delete_account_staff_desc)
            },
            style = MaterialTheme.typography.bodyCompact,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(ShopSpacing.Large))

        // Non-technical friendly Acknowledgment Checkbox Gate
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f))
                .toggleable(
                    value = isAcknowledged,
                    enabled = !isDeletingAccount,
                    role = Role.Checkbox,
                    onValueChange = { isAcknowledged = it }
                )
                .padding(horizontal = ShopSpacing.Small, vertical = ShopSpacing.Small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isAcknowledged,
                onCheckedChange = null,
                // Without its own click the box no longer reserves 48dp; keep the space so the row does not shrink.
                modifier = Modifier.minimumInteractiveComponentSize(),
                enabled = !isDeletingAccount,
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.error,
                    checkmarkColor = MaterialTheme.colorScheme.onError
                )
            )
            Spacer(modifier = Modifier.width(ShopSpacing.ExtraSmall))
            Text(
                text = stringResource(R.string.dialog_delete_account_ack),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(ShopSpacing.LargePlus))

        if (isDeletingAccount) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = stringResource(R.string.dialog_delete_account_progress),
                    style = MaterialTheme.typography.bodyCompact,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            // Stacked Full-Width Buttons (Zero truncation, accessible on any screen width)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)
            ) {
                Button(
                    onClick = onConfirmDelete,
                    enabled = isAcknowledged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.dialog_delete_account_confirm),
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Preview(name = "Delete Account Dialog - Unchecked (360dp)", widthDp = 360, showBackground = true)
@Composable
fun DeleteAccountDialogPreview() {
    ShopKeeperTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(ShopSpacing.Large),
            contentAlignment = Alignment.Center
        ) {
            ShopDialogCard {
                DeleteAccountDialogContent(
                    isOwner = true,
                    isDeletingAccount = false,
                    initialAcknowledged = false,
                    onCancel = {},
                    onConfirmDelete = {}
                )
            }
        }
    }
}

@Preview(name = "Delete Account Dialog - Checked Active (360dp)", widthDp = 360, showBackground = true)
@Composable
fun DeleteAccountDialogActivePreview() {
    ShopKeeperTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(ShopSpacing.Large),
            contentAlignment = Alignment.Center
        ) {
            ShopDialogCard {
                DeleteAccountDialogContent(
                    isOwner = true,
                    isDeletingAccount = false,
                    initialAcknowledged = true,
                    onCancel = {},
                    onConfirmDelete = {}
                )
            }
        }
    }
}
