package com.shopkeeper.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.SetupStep
import com.shopkeeper.ui.viewmodel.ShopSetupAction
import com.shopkeeper.ui.viewmodel.ShopSetupUiState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the shop setup screen lets the user tap, which its screenshots cannot show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ShopSetupScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val cornerShop = ShopInfo(shopId = "1", shopName = "Corner Shop", ownerEmail = "me@cornershop.test")
    private val market = ShopInfo(
        shopId = "2",
        shopName = "Rahman Brothers Wholesale Market Stall",
        ownerEmail = "ana@market.test",
        isOwner = false
    )
    private val choose = ShopSetupUiState(step = SetupStep.ChooseShop, shops = persistentListOf(cornerShop, market))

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

    @Test
    fun `on the shop list, tapping a shop picks that shop`() {
        show(choose)

        composeTestRule.onNodeWithText(market.shopName).performClick()

        assertEquals(listOf<ShopSetupAction>(ShopSetupAction.ShopChosen(market)), actions)
    }

    @Test
    fun `on the shop list, Create a new shop opens the create form and Log out logs out`() {
        show(choose)

        // This card does not scroll; only its list of shops does (finding U-24), so on a short screen these
        // buttons get squeezed. The Pixel 7 screen this class runs on is tall enough.
        composeTestRule.onNodeWithText(string(R.string.setup_create_shop_button)).assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText(string(R.string.action_logout)).assertIsDisplayed().performClick()

        assertEquals(listOf<ShopSetupAction>(ShopSetupAction.CreateInsteadClicked), actions)
        assertEquals(1, logOuts)
    }

    @Test
    @Config(fontScale = 2.0f)
    fun `with many shops and the largest text, Create and Log out can still be scrolled to`() {
        // The whole card scrolls (U-24): before, only a 200dp list did, and these buttons were squeezed away.
        val shops = (1..10).map { ShopInfo(shopId = "$it", shopName = "Shop $it", ownerEmail = "me@cornershop.test") }
        show(ShopSetupUiState(step = SetupStep.ChooseShop, shops = shops.toPersistentList()))

        composeTestRule.onNodeWithText(string(R.string.setup_create_shop_button)).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.action_logout))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(1, logOuts)
    }
}
