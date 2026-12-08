package com.shopkeeper.ui.screens

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.AuthUiState

// Previews of AuthScreen (ADR-0007 part 1). The screenshot tests render the same states.

@Preview(name = "Ready")
@Composable
private fun AuthScreenReadyPreview() {
    ShopKeeperTheme { AuthScreen(state = AuthUiState(), onAction = {}) }
}

@Preview(name = "Signing in", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AuthScreenWorkingPreview() {
    ShopKeeperTheme(darkTheme = true) { AuthScreen(state = AuthUiState(isWorking = true), onAction = {}) }
}

@Preview(name = "Failed")
@Composable
private fun AuthScreenErrorPreview() {
    ShopKeeperTheme {
        AuthScreen(
            state = AuthUiState(error = UiText.StringResource(R.string.auth_error_user_not_found)),
            onAction = {}
        )
    }
}
