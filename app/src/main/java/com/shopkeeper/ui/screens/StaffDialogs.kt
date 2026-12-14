package com.shopkeeper.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.ui.screens.components.ShopConfirmationDialog
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.caption
import com.shopkeeper.ui.viewmodel.StaffAction
import com.shopkeeper.ui.viewmodel.StaffUiState

/** The "add this person?" and "remove this person?" confirmations, open while the state says so. */
@Composable
internal fun StaffDialogs(state: StaffUiState, onAction: (StaffAction) -> Unit) {
    state.pendingAdd?.let { email ->
        ShopConfirmationDialog(
            onDismissRequest = { onAction(StaffAction.AddDismissed) },
            title = stringResource(R.string.staff_add_dialog_title),
            subtitle = stringResource(R.string.staff_add_dialog_subtitle),
            icon = Icons.Default.PersonAdd,
            iconTint = MaterialTheme.colorScheme.primary,
            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
            confirmButtonText = stringResource(R.string.action_confirm),
            confirmButtonColor = MaterialTheme.colorScheme.primary,
            confirmButtonContentColor = MaterialTheme.colorScheme.onPrimary,
            onConfirm = { onAction(StaffAction.AddConfirmed) }
        ) {
            PersonSummary(
                icon = Icons.Default.Email,
                iconSize = 22.dp,
                title = email,
                subtitle = stringResource(R.string.staff_role_inventory_permission),
                subtitleStyle = MaterialTheme.typography.caption
            )
        }
    }

    state.pendingRemoval?.let { member ->
        ShopConfirmationDialog(
            onDismissRequest = { onAction(StaffAction.RemoveDismissed) },
            title = stringResource(R.string.staff_remove_title),
            subtitle = stringResource(R.string.staff_remove_confirm, member.email),
            icon = Icons.Default.PersonRemove,
            iconTint = MaterialTheme.colorScheme.error,
            iconContainerColor = MaterialTheme.colorScheme.errorContainer,
            confirmButtonText = stringResource(R.string.action_delete),
            confirmButtonColor = MaterialTheme.colorScheme.error,
            confirmButtonContentColor = MaterialTheme.colorScheme.onError,
            onConfirm = { onAction(StaffAction.RemoveConfirmed) }
        ) {
            PersonSummary(
                icon = Icons.Default.AccountCircle,
                iconSize = 24.dp,
                title = member.displayName.ifEmpty { member.email },
                subtitle = member.email,
                subtitleStyle = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/** Who a confirmation is about: an icon in a circle, a bold line and a smaller one. */
@Composable
private fun PersonSummary(
    icon: ImageVector,
    iconSize: Dp,
    title: String,
    subtitle: String,
    subtitleStyle: TextStyle
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ShopSpacing.Medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(iconSize)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = subtitleStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
