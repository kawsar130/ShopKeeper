package com.shopkeeper.ui.screens

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.AppLanguage
import com.shopkeeper.ui.viewmodel.SettingsDialog
import com.shopkeeper.ui.viewmodel.SettingsUiState

// Previews of SettingsScreen (ADR-0007 part 1). The screenshot tests render the same states.

private val previewState = SettingsUiState(
    shopName = "Corner Shop",
    currencySymbol = "৳",
    email = "owner@cornershop.test",
    lastSyncTime = 1_765_000_000_000L
)

@Preview(name = "Settings, owner", heightDp = 1400)
@Composable
private fun SettingsScreenPreview() {
    ShopKeeperTheme {
        SettingsScreen(
            state = previewState,
            onAction = {},
            onBack = {}
        )
    }
}

@Preview(name = "Settings, staff member, dark", uiMode = Configuration.UI_MODE_NIGHT_YES, heightDp = 1400)
@Composable
private fun SettingsScreenStaffPreview() {
    ShopKeeperTheme(darkTheme = true) {
        SettingsScreen(
            state = previewState.copy(isOwner = false, email = "ana@cornershop.test", language = AppLanguage.BENGALI),
            onAction = {},
            onBack = {}
        )
    }
}

@Preview(name = "Logout with unsynced changes")
@Composable
private fun SettingsScreenLogoutPreview() {
    ShopKeeperTheme {
        SettingsScreen(
            state = previewState.copy(pendingCount = 3, dialog = SettingsDialog.Logout),
            onAction = {},
            onBack = {}
        )
    }
}
