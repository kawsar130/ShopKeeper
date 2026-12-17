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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.ui.screens.components.ShopDialogCard
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.bodyCompact

// The delete-account dialog's content: the warning, the acknowledgement and the buttons.
// Split from SettingsScreen.kt (P2-09).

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
                        .heightIn(min = 48.dp),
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
                        .heightIn(min = 48.dp),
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
