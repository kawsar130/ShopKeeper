package com.shopkeeper.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.AuthAction
import com.shopkeeper.ui.viewmodel.AuthUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the sign-in screen lets the user tap, which its screenshots cannot show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class AuthScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val actions = mutableListOf<AuthAction>()

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun show(state: AuthUiState) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                AuthScreen(state = state, onAction = { actions += it })
            }
        }
    }

    @Test
    fun `Sign in with Google sends its action`() {
        show(AuthUiState())

        composeTestRule.onNodeWithText(string(R.string.auth_google_sign_in)).performScrollTo().performClick()

        assertEquals(listOf<AuthAction>(AuthAction.GoogleSignInClicked), actions)
    }

    @Test
    fun `Demo Mode sends its action`() {
        show(AuthUiState())

        composeTestRule.onNodeWithText(string(R.string.auth_continue_demo)).performScrollTo().performClick()

        assertEquals(listOf<AuthAction>(AuthAction.DemoModeClicked), actions)
    }

    @Test
    fun `while signing in, neither button can be tapped`() {
        show(AuthUiState(isWorking = true))

        // The Google button shows progress in place of its label.
        composeTestRule.onNodeWithText(string(R.string.auth_google_sign_in)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.action_loading)).assertIsNotEnabled().performClick()
        composeTestRule.onNodeWithText(string(R.string.auth_continue_demo)).assertIsNotEnabled().performClick()

        assertEquals(emptyList<AuthAction>(), actions)
    }

    @Test
    fun `after a failed sign-in, both buttons can be tapped again`() {
        show(
            AuthUiState(
                error = UiText.StringResource(R.string.auth_error_google_rejected_app),
                suggestDemoMode = true
            )
        )

        composeTestRule.onNodeWithText(string(R.string.auth_google_sign_in)).performScrollTo().assertIsEnabled()
            .performClick()
        composeTestRule.onNodeWithText(string(R.string.auth_continue_demo)).performScrollTo().assertIsEnabled()
            .performClick()

        assertEquals(listOf(AuthAction.GoogleSignInClicked, AuthAction.DemoModeClicked), actions)
    }
}
