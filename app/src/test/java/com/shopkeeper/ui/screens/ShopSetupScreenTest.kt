package com.shopkeeper.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.SetupStep
import com.shopkeeper.ui.viewmodel.ShopSetupAction
import com.shopkeeper.ui.viewmodel.ShopSetupUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the shop setup screen lets the user tap, which its screenshots cannot show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ShopSetupScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val actions = mutableListOf<ShopSetupAction>()
    private var logOuts = 0

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun show(state: ShopSetupUiState) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopSetupScreen(state = state, onAction = { actions += it }, onLogOut = { logOuts++ })
            }
        }
    }

    @Test
    fun `while the shop is being created, Cancel cannot be tapped`() {
        show(ShopSetupUiState(step = SetupStep.CreateShop, shopName = "Corner Shop", isCreating = true))

        composeTestRule.onNodeWithText(string(R.string.action_cancel)).assertIsNotEnabled()
    }

    @Test
    fun `on the create form, Create sends its action and Cancel logs out`() {
        show(ShopSetupUiState(step = SetupStep.CreateShop, shopName = "Corner Shop"))

        composeTestRule.onNodeWithText(string(R.string.setup_create_shop_button)).performScrollTo().performClick()
        val cancel = composeTestRule.onNodeWithText(string(R.string.action_cancel))
        cancel.performScrollTo().assertIsEnabled().performClick()

        assertEquals(listOf<ShopSetupAction>(ShopSetupAction.CreateClicked), actions)
        assertEquals(1, logOuts)
    }

    @Test
    fun `after a failed lookup, only retry and log out are offered`() {
        show(
            ShopSetupUiState(
                step = SetupStep.LookupFailed,
                error = UiText.StringResource(R.string.auth_error_shop_lookup_failed, "UNAVAILABLE")
            )
        )

        composeTestRule.onNodeWithText(string(R.string.setup_create_shop_button)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.action_retry)).performClick()
        composeTestRule.onNodeWithText(string(R.string.action_logout)).performClick()

        assertEquals(listOf<ShopSetupAction>(ShopSetupAction.RetryClicked), actions)
        assertEquals(1, logOuts)
    }
}
