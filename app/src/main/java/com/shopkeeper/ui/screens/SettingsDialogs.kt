package com.shopkeeper.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.shopkeeper.R
import com.shopkeeper.ui.screens.components.ShopConfirmationDialog
import com.shopkeeper.ui.screens.components.ShopDialog
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.fieldText
import com.shopkeeper.ui.util.AppLanguage

/** The language picker. */
@Composable
internal fun LanguageDialog(currentLang: AppLanguage, onChoose: (AppLanguage) -> Unit, onDismiss: () -> Unit) {
    ShopDialog(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.dialog_select_language_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(ShopSpacing.Large))
            AppLanguage.entries.forEach { lang ->
                val isSelected = currentLang == lang
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onChoose(lang) }
                        .padding(horizontal = ShopSpacing.Small, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(lang.labelRes),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            style = MaterialTheme.typography.fieldText
                        )
                        if (lang.nativeName.isNotBlank() && lang != AppLanguage.SYSTEM) {
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(ShopSpacing.Large))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}

/** Logging out, with a warning when changes have not been uploaded yet. */
@Composable
internal fun LogoutDialog(pendingCount: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ShopConfirmationDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.action_logout) + "?",
        subtitle = if (pendingCount > 0) {
            pluralStringResource(R.plurals.dialog_logout_unsynced_desc, pendingCount, pendingCount)
        } else {
            stringResource(R.string.dialog_logout_desc)
        },
        icon = Icons.AutoMirrored.Filled.Logout,
        iconTint = MaterialTheme.colorScheme.error,
        iconContainerColor = MaterialTheme.colorScheme.errorContainer,
        confirmButtonText = stringResource(R.string.action_logout),
        confirmButtonColor = MaterialTheme.colorScheme.error,
        confirmButtonContentColor = MaterialTheme.colorScheme.onError,
        onConfirm = onConfirm
    )
}

/** Deleting the account and its data. It cannot be dismissed while the deletion runs. */
@Composable
internal fun DeleteAccountDialog(
    isOwner: Boolean,
    isDeletingAccount: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ShopDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = !isDeletingAccount,
            dismissOnClickOutside = !isDeletingAccount,
            usePlatformDefaultWidth = false
        )
    ) {
        DeleteAccountDialogContent(
            isOwner = isOwner,
            isDeletingAccount = isDeletingAccount,
            onCancel = onDismiss,
            onConfirmDelete = onConfirm
        )
    }
}
