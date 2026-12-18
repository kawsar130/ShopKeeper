package com.shopkeeper.ui.screenshot

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.ui.screens.ShopSetupScreen
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.SetupStep
import com.shopkeeper.ui.viewmodel.ShopSetupUiState
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The stateless shop setup screen, one golden per step (ADR-0007 part 10). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ShopSetupScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val create = ShopSetupUiState(step = SetupStep.CreateShop, shopName = "Corner Shop")

    private val choose = ShopSetupUiState(
        step = SetupStep.ChooseShop,
        shops = persistentListOf(
            ShopInfo(shopId = "1", shopName = "Corner Shop", ownerEmail = "me@cornershop.test", isOwner = true),
            ShopInfo(
                shopId = "2",
                shopName = "Rahman Brothers Wholesale Market Stall",
                ownerEmail = "ana@market.test",
                isOwner = false
            )
        )
    )

    private val lookupFailed = ShopSetupUiState(
        step = SetupStep.LookupFailed,
        error = UiText.StringResource(R.string.auth_error_shop_lookup_failed, "UNAVAILABLE")
    )

    private fun capture(state: ShopSetupUiState, darkTheme: Boolean = false) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = darkTheme) {
                ShopSetupScreen(state = state, onAction = {}, onLogOut = {})
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopSetupScreen_createShop_light() = capture(create)

    @Test
    fun shopSetupScreen_createShop_dark() = capture(create, darkTheme = true)

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopSetupScreen_createShop_bengali() = capture(create)

    @Test
    @Config(qualifiers = "es-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopSetupScreen_createShop_spanish() = capture(create)

    @Test
    fun shopSetupScreen_createShopNameError_light() = capture(
        create.copy(shopName = "", shopNameError = UiText.StringResource(R.string.setup_shop_name_required_error))
    )

    @Test
    fun shopSetupScreen_createFailed_light() = capture(
        create.copy(error = UiText.StringResource(R.string.auth_error_shop_creation_failed, "PERMISSION_DENIED"))
    )

    @Test
    fun shopSetupScreen_chooseShop_light() = capture(choose)

    @Test
    fun shopSetupScreen_chooseShop_dark() = capture(choose, darkTheme = true)

    /** The shop list is as tall as its shops and the card stays phone-sized on a tablet (P2-15, U-24). */
    @Test
    @Config(qualifiers = DeviceQualifiers.TABLET)
    fun shopSetupScreen_chooseShop_tablet() = capture(choose)

    @Test
    fun shopSetupScreen_lookupFailed_light() = capture(lookupFailed)

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopSetupScreen_lookupFailed_bengali() = capture(lookupFailed)

    @Test
    @Config(qualifiers = "es-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopSetupScreen_lookupFailed_spanish() = capture(lookupFailed)

    /** Creating: the button shows progress and Cancel waits for it. */
    @Test
    fun shopSetupScreen_creating_light() = capture(create.copy(isCreating = true))

    @Test
    fun shopSetupScreen_loading_light() = capture(ShopSetupUiState(step = SetupStep.Loading))
}
