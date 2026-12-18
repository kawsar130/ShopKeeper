package com.shopkeeper.ui.screenshot

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.ui.screens.AuthScreen
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.AuthUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The stateless sign-in screen with fixed states (ADR-0007 part 10). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class AuthScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    /** The longest sign-in error, so the banner shows how it wraps. */
    private val failed = AuthUiState(error = UiText.StringResource(R.string.auth_error_google_no_usable_account))

    private fun capture(state: AuthUiState, darkTheme: Boolean = false) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = darkTheme) {
                AuthScreen(state = state, onAction = {})
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun authScreen_ready_light() = capture(AuthUiState())

    @Test
    fun authScreen_ready_dark() = capture(AuthUiState(), darkTheme = true)

    /** The card stays phone-sized (480dp at most) in the middle of a tablet (P2-15). */
    @Test
    @Config(qualifiers = DeviceQualifiers.TABLET)
    fun authScreen_ready_tablet() = capture(AuthUiState())

    @Test
    fun authScreen_working_light() = capture(AuthUiState(isWorking = true))

    @Test
    fun authScreen_error_light() = capture(failed)

    /** Google refused the app: the banner adds that Demo Mode keeps data on this phone. */
    @Test
    fun authScreen_appRejected_light() = capture(
        AuthUiState(
            error = UiText.StringResource(R.string.auth_error_google_rejected_app),
            suggestDemoMode = true
        )
    )

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun authScreen_error_bengali() = capture(failed)

    @Test
    @Config(qualifiers = "es-" + RobolectricDeviceQualifiers.Pixel7)
    fun authScreen_error_spanish() = capture(failed)
}
