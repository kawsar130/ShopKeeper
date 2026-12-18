package com.shopkeeper.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.SettingsAction
import com.shopkeeper.ui.viewmodel.SettingsDialog
import com.shopkeeper.ui.viewmodel.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the Settings screen lets the user tap, which its screenshots cannot show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val actions = mutableListOf<SettingsAction>()
    private var backs = 0

    private val owner = SettingsUiState(
        shopName = "Corner Shop",
        currencySymbol = "$",
        email = "owner@cornershop.test",
        lastSyncTime = 1_765_000_000_000L
    )

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun show(state: SettingsUiState) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                SettingsScreen(state = state, onAction = { actions += it }, onBack = { backs++ })
            }
        }
    }

    @Test
    fun `tapping a currency chip sends that currency`() {
        show(owner)

        composeTestRule.onNodeWithText("৳").performScrollTo().performClick()

        assertEquals(listOf<SettingsAction>(SettingsAction.CurrencyChosen("৳")), actions)
    }

    @Test
    fun `Export to CSV sends its action`() {
        show(owner)

        composeTestRule.onNodeWithText(string(R.string.settings_export_csv)).performScrollTo().performClick()

        assertEquals(listOf<SettingsAction>(SettingsAction.ExportClicked), actions)
    }

    @Test
    fun `a signed-in shop offers sync`() {
        show(owner)

        composeTestRule.onNodeWithText(string(R.string.settings_sync_now)).assertExists()
    }

    @Test
    fun `a demo shop can export but offers no sync`() {
        show(owner.copy(isDemoShop = true))

        composeTestRule.onNodeWithText(string(R.string.settings_sync_now)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.settings_export_csv)).performScrollTo().performClick()

        assertEquals(listOf<SettingsAction>(SettingsAction.ExportClicked), actions)
    }

    @Test
    fun `Delete Account asks to delete the account`() {
        show(owner)

        composeTestRule.onNodeWithText(string(R.string.settings_delete_account_button)).performScrollTo().performClick()

        assertEquals(listOf<SettingsAction>(SettingsAction.DeleteAccountClicked), actions)
    }

    @Test
    fun `Permanently Delete is disabled until the warning is acknowledged, then confirms`() {
        show(owner.copy(dialog = SettingsDialog.DeleteAccount))
        val confirm = composeTestRule.onNodeWithText(string(R.string.dialog_delete_account_confirm))
        val acknowledge = composeTestRule.onNodeWithText(string(R.string.dialog_delete_account_ack))

        confirm.assertIsNotEnabled().performClick()
        assertEquals(emptyList<SettingsAction>(), actions)

        acknowledge.assertIsOff().performClick()
        acknowledge.assertIsOn()
        confirm.assertIsEnabled().performClick()

        assertEquals(listOf<SettingsAction>(SettingsAction.DeleteAccountConfirmed), actions)
    }

    @Test
    fun `Cancel in the delete dialog dismisses it`() {
        show(owner.copy(dialog = SettingsDialog.DeleteAccount))

        composeTestRule.onNodeWithText(string(R.string.action_cancel)).performClick()

        assertEquals(listOf<SettingsAction>(SettingsAction.DialogDismissed), actions)
    }

    @Test
    fun `while the account is being deleted, nothing in the dialog can be tapped`() {
        show(owner.copy(dialog = SettingsDialog.DeleteAccount, isDeletingAccount = true))

        composeTestRule.onNodeWithText(string(R.string.dialog_delete_account_progress)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.dialog_delete_account_ack)).assertIsNotEnabled()
        composeTestRule.onNodeWithText(string(R.string.dialog_delete_account_confirm)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.action_cancel)).assertDoesNotExist()
    }

    @Test
    fun `the top bar's back button calls onBack`() {
        show(owner)

        composeTestRule.onNodeWithContentDescription(string(R.string.action_back)).performClick()

        assertEquals(1, backs)
        assertEquals(emptyList<SettingsAction>(), actions)
    }
}
