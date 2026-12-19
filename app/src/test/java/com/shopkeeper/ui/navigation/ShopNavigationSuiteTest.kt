package com.shopkeeper.ui.navigation

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.theme.ShopKeeperTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The shop's bottom bar (phone) and rail (wider window): which section is selected, and where a tap goes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ShopNavigationSuiteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val opened = mutableListOf<Destination>()
    private var refreshes = 0

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun show(destination: Destination?, wideWindow: Boolean = false) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopNavigationSuite(
                    currentDestination = destination,
                    syncStatus = SyncStatus.Idle,
                    onNavigate = { opened += it },
                    onRefreshSync = { refreshes++ },
                    wideWindow = wideWindow
                ) {
                    Text("content")
                }
            }
        }
    }

    @Test
    fun `on a phone, the bar shows the three sections and opens the one tapped`() {
        show(Destination.Products)

        composeTestRule.onNodeWithText(string(R.string.nav_products)).assertIsSelected()
        composeTestRule.onNodeWithText(string(R.string.nav_categories)).assertIsNotSelected().performClick()
        composeTestRule.onNodeWithText(string(R.string.nav_settings)).performClick()

        assertEquals(listOf<Destination>(Destination.Categories, Destination.Settings), opened)
    }

    @Test
    fun `Staff, opened from Settings, keeps Settings selected`() {
        show(Destination.Staff)

        composeTestRule.onNodeWithText(string(R.string.nav_settings)).assertIsSelected()
        composeTestRule.onNodeWithText(string(R.string.nav_products)).assertIsNotSelected()
    }

    @Test
    fun `sign-in shows no navigation`() {
        show(Destination.SignIn)

        composeTestRule.onNodeWithText(string(R.string.nav_products)).assertDoesNotExist()
        composeTestRule.onNodeWithText("content").assertExists()
    }

    @Test
    fun `shop setup shows no navigation`() {
        show(Destination.ShopSetup)

        composeTestRule.onNodeWithText(string(R.string.nav_products)).assertDoesNotExist()
    }

    @Test
    fun `the product form, a dialog over the list, keeps Products selected`() {
        show(Destination.ProductForm())

        composeTestRule.onNodeWithText(string(R.string.nav_products)).assertIsSelected()
    }

    @Test
    fun `the rail on a wider window has the sync badge, and a tap on it refreshes`() {
        show(Destination.Categories, wideWindow = true)

        composeTestRule.onNodeWithText(string(R.string.nav_categories)).assertIsSelected()
        composeTestRule.onNodeWithContentDescription(string(R.string.sync_status_connected), substring = true)
            .performClick()

        assertEquals(1, refreshes)
    }
}
