package com.shopkeeper.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.ui.screens.components.CurrencySelector
import com.shopkeeper.ui.screens.components.ShopCard
import com.shopkeeper.ui.screens.components.ShopSectionCard
import com.shopkeeper.ui.screens.components.ShopSectionHeader
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.bodyCompact
import com.shopkeeper.ui.util.AppLanguage
import java.text.SimpleDateFormat
import java.util.Date

// The sections of the Settings screen, top to bottom. Each takes plain values and click lambdas;
// SettingsScreen wires them to the state and its actions.

/** The shop, who is signed in and as what, and logging out. */
@Composable
internal fun ProfileSection(shopName: String, email: String, isOwner: Boolean, onLogoutClick: () -> Unit) {
    ShopCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(ShopSpacing.Large)) {
            val roleBadge = if (isOwner) {
                stringResource(R.string.settings_owner_badge)
            } else {
                stringResource(R.string.settings_staff_badge)
            }
            ShopSectionHeader(
                title = shopName,
                icon = Icons.Default.Store,
                subtitle = stringResource(
                    R.string.detail_pair,
                    stringResource(R.string.settings_signed_in_as, email),
                    roleBadge
                ),
                large = true
            )

            Spacer(modifier = Modifier.height(ShopSpacing.Large))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(ShopSpacing.Medium))

            OutlinedButton(
                onClick = onLogoutClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(ShopSpacing.Small))
                Text(
                    text = stringResource(R.string.action_logout),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** The way to the Staff screen. */
@Composable
internal fun StaffSection(onOpenStaff: () -> Unit) {
    ShopSectionCard(
        title = stringResource(R.string.settings_staff_management),
        icon = Icons.Default.Group,
        subtitle = stringResource(R.string.settings_manage_staff),
        badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        badgeContentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Button(
            onClick = onOpenStaff,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                text = stringResource(R.string.settings_manage_staff),
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Exporting the inventory, syncing now, and when it last synced. A demo shop never syncs, so it
 * gets only the export and a line saying its data stays on this phone.
 */
@Composable
internal fun SyncSection(
    isDemoShop: Boolean,
    isSyncing: Boolean,
    showSyncSuccess: Boolean,
    lastSync: Long,
    onExportClick: () -> Unit,
    onSyncClick: () -> Unit
) {
    ShopSectionCard(title = stringResource(R.string.settings_cloud_sync), icon = Icons.Default.CloudSync) {
        Text(
            text = stringResource(
                if (isDemoShop) R.string.settings_cloud_sync_demo_desc else R.string.settings_cloud_sync_desc
            ),
            style = MaterialTheme.typography.bodyCompact,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(ShopSpacing.Medium))

        OutlinedButton(
            onClick = onExportClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Icon(
                imageVector = Icons.Default.FileDownload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(ShopSpacing.Small))
            Text(
                text = stringResource(R.string.settings_export_csv),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!isDemoShop) {
            Spacer(modifier = Modifier.height(ShopSpacing.Medium))

            SyncNowButton(isSyncing = isSyncing, showSyncSuccess = showSyncSuccess, onClick = onSyncClick)

            LastSynced(lastSync)
        }
    }
}

/** The shop's currency. Only the owner can change it, online; the ViewModel says so if not. */
@Composable
internal fun CurrencySection(currency: String, onCurrencyChange: (String) -> Unit) {
    ShopSectionCard(title = stringResource(R.string.settings_currency), icon = Icons.Default.Payments) {
        CurrencySelector(
            selectedCurrency = currency,
            onCurrencySelected = onCurrencyChange
        )
    }
}

/** The app language. */
@Composable
internal fun LanguageSection(currentLang: AppLanguage, onLanguageClick: () -> Unit) {
    ShopSectionCard(title = stringResource(R.string.settings_language), icon = Icons.Default.Translate) {
        Text(
            text = stringResource(R.string.settings_language_desc),
            style = MaterialTheme.typography.bodyCompact,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(ShopSpacing.Medium))

        OutlinedButton(
            onClick = onLanguageClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(currentLang.labelRes),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Deleting the account and its data (Google Play's account-deletion policy). */
@Composable
internal fun PrivacySection(onDeleteAccountClick: () -> Unit) {
    ShopSectionCard(
        title = stringResource(R.string.settings_privacy_section),
        icon = Icons.Default.DeleteForever,
        badgeContainerColor = MaterialTheme.colorScheme.errorContainer,
        badgeContentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Text(
            text = stringResource(R.string.settings_privacy_desc),
            style = MaterialTheme.typography.bodyCompact,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(ShopSpacing.Large))

        OutlinedButton(
            onClick = onDeleteAccountClick,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Icon(
                imageVector = Icons.Default.DeleteForever,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(ShopSpacing.Small))
            Text(
                text = stringResource(R.string.settings_delete_account_button),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** "Sync now", with a spinner while it runs and a check after it succeeds. */
@Composable
private fun SyncNowButton(isSyncing: Boolean, showSyncSuccess: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !isSyncing,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            // While it syncs the button is disabled; these keep its text readable.
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        if (isSyncing) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = LocalContentColor.current,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.CloudSync,
                contentDescription = null
            )
        }
        Spacer(modifier = Modifier.width(ShopSpacing.Small))
        Text(
            text = stringResource(R.string.settings_sync_now),
            fontWeight = FontWeight.Bold
        )
        if (showSyncSuccess) {
            Spacer(modifier = Modifier.width(ShopSpacing.Small))
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.sync_status_synced),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** When the last manual sync finished, in the app language; nothing before the first one. */
@Composable
private fun LastSynced(lastSync: Long) {
    if (lastSync <= 0) return
    // One Column, so the spacer and the line come from one place (the Compose rules' single emitter).
    Column {
        Spacer(modifier = Modifier.height(ShopSpacing.Small))
        // Locale from the composition, so the date re-formats when the app language changes.
        val configuration = LocalConfiguration.current
        val locale = configuration.locales[0]
        val dateFormatted = remember(lastSync, locale) {
            SimpleDateFormat("MMM dd, yyyy hh:mm a", locale).format(Date(lastSync))
        }
        Text(
            text = stringResource(R.string.settings_last_synced, dateFormatted),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
