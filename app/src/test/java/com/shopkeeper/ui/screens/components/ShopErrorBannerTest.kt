package com.shopkeeper.ui.screens.components

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import com.shopkeeper.ui.theme.ShopKeeperTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What TalkBack gets from the error banner, which its screenshots cannot show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ShopErrorBannerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `the banner is a polite live region, so TalkBack reads it when it appears`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) { ShopErrorBanner(message = "Couldn't save", details = "Try again") }
        }

        // The live region sits on the banner itself, around the message.
        composeTestRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite) and
                hasAnyDescendant(hasText("Couldn't save")),
            useUnmergedTree = true
        ).assertExists()
    }

    @Test
    fun `with no details the banner shows only its message`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) { ShopErrorBanner(message = "Couldn't save", details = " ") }
        }

        composeTestRule.onNode(hasText("Couldn't save"), useUnmergedTree = true).assertExists()
        composeTestRule.onAllNodes(hasText(" "), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `the message and its details are one TalkBack stop`() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) { ShopErrorBanner(message = "Couldn't save", details = "Try again") }
        }

        // In the merged tree, the banner is one node that holds both texts.
        composeTestRule.onNode(hasText("Couldn't save") and hasText("Try again")).assertExists()
    }
}
