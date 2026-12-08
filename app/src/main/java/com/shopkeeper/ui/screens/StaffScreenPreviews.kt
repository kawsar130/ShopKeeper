package com.shopkeeper.ui.screens

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.shopkeeper.R
import com.shopkeeper.data.model.StaffMember
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.StaffUiState
import kotlinx.collections.immutable.persistentListOf

// Previews of StaffScreen (ADR-0007 part 1). The screenshot tests render the same states.

private val previewStaff = persistentListOf(
    StaffMember(email = "ana@cornershop.test", displayName = "Ana Rahman"),
    StaffMember(email = "ben@cornershop.test")
)

@Preview(name = "Owner")
@Composable
private fun StaffScreenOwnerPreview() {
    ShopKeeperTheme { StaffScreen(state = StaffUiState(staff = previewStaff), onAction = {}, onBack = {}) }
}

@Preview(name = "Staff member", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StaffScreenStaffMemberPreview() {
    ShopKeeperTheme(darkTheme = true) {
        StaffScreen(state = StaffUiState(isOwner = false, staff = previewStaff), onAction = {}, onBack = {})
    }
}

@Preview(name = "Invalid address, no staff yet")
@Composable
private fun StaffScreenErrorPreview() {
    ShopKeeperTheme {
        StaffScreen(
            state = StaffUiState(
                emailInput = "ana",
                emailError = UiText.StringResource(R.string.staff_error_invalid_email)
            ),
            onAction = {},
            onBack = {}
        )
    }
}
