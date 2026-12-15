package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.theme.shopColors

/**
 * Minimal icon-only sync status indicator.
 * Displays real-time synchronization state without text and without button interactions.
 */
@Composable
fun SyncStatusIndicator(
    status: SyncStatus,
    modifier: Modifier = Modifier
) {
    val successTint = MaterialTheme.shopColors.success
    val warningTint = MaterialTheme.shopColors.warning
    val errorTint = MaterialTheme.colorScheme.error
    val description = when (status) {
        is SyncStatus.Syncing -> stringResource(R.string.sync_status_syncing)
        is SyncStatus.Success -> stringResource(R.string.sync_status_synced)
        is SyncStatus.PendingSync -> stringResource(R.string.sync_status_pending, status.pendingChangesCount)
        is SyncStatus.Offline -> stringResource(R.string.sync_status_offline, status.pendingChangesCount)
        is SyncStatus.Error -> stringResource(R.string.sync_status_error, status.errorMessage)
        SyncStatus.Idle -> stringResource(R.string.sync_status_connected)
    }

    Box(
        // One node TalkBack reads, and re-reads politely when the state changes. The icons and
        // the spinner inside draw the state and say nothing themselves.
        modifier = modifier
            .size(36.dp)
            .clearAndSetSemantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center
    ) {
        when (status) {
            is SyncStatus.Syncing -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            is SyncStatus.Success -> {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = successTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            is SyncStatus.PendingSync -> {
                Icon(
                    imageVector = Icons.Default.CloudUpload,
                    contentDescription = null,
                    tint = warningTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            is SyncStatus.Offline -> {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = warningTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            is SyncStatus.Error -> {
                Icon(
                    imageVector = Icons.Default.SyncProblem,
                    contentDescription = null,
                    tint = errorTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            SyncStatus.Idle -> {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
