package com.shopkeeper.ui.screenshot

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.shopkeeper.ui.screens.SettingsScreen
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.SettingsDialog
import com.shopkeeper.ui.viewmodel.SettingsUiState
import java.util.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A phone as wide as a Pixel 7 but tall enough to show every Settings section at once. */
private const val TALL_PHONE =
    "w412dp-h1600dp-normal-long-notround-port-xxhdpi-finger-keyshidden-nokeys-navhidden-nonav"

/** Tall enough for every section at 200% text; mdpi keeps the image small. */
private const val FONT_SCALE_PHONE =
    "w412dp-h1800dp-normal-long-notround-port-mdpi-finger-keyshidden-nokeys-navhidden-nonav"

/** The stateless Settings screen with fixed states (ADR-0007 part 10). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = TALL_PHONE)
class SettingsScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // "Last synced" is formatted in the device's time zone; pin it so every machine draws the same time.
    private val originalTimeZone = TimeZone.getDefault()

    @Before
    fun pinTimeZone() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(originalTimeZone)
    }

    private val owner = SettingsUiState(
        shopName = "Corner Shop",
        currencySymbol = "$",
        email = "owner@cornershop.test",
        // A fixed instant, so the "last synced" line does not change between runs.
        lastSyncTime = 1_765_000_000_000L
    )

    private fun capture(state: SettingsUiState, darkTheme: Boolean = false, onBack: (() -> Unit)? = {}) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = darkTheme) {
                SettingsScreen(
                    state = state,
                    onAction = {},
                    onBack = onBack
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun settingsScreen_owner_light() = capture(owner)

    @Test
    fun settingsScreen_owner_dark() = capture(owner, darkTheme = true)

    /** The largest system font size (200%): no row, label or button may clip (P2-12). */
    @Test
    @Config(qualifiers = FONT_SCALE_PHONE, fontScale = 2.0f)
    fun settingsScreen_owner_fontScale2() = capture(owner)

    @Test
    @Config(qualifiers = "bn-" + TALL_PHONE)
    fun settingsScreen_owner_bengali() = capture(owner)

    @Test
    @Config(qualifiers = "es-" + TALL_PHONE)
    fun settingsScreen_owner_spanish() = capture(owner)

    @Test
    fun settingsScreen_staffMemberSyncing_light() = capture(
        owner.copy(isOwner = false, email = "ana@cornershop.test", isSyncing = true, lastSyncTime = 0L)
    )

    /** A demo shop never syncs: no Sync button and no "last synced" line, even with a time saved. */
    @Test
    @Config(qualifiers = TALL_PHONE)
    fun settingsScreen_demoShop_light() = capture(
        owner.copy(shopName = "Demo Local Shop", email = "demo@shopkeeper.local", isDemoShop = true)
    )

    @Test
    fun settingsScreen_logoutDialogUnsynced_light() = capture(
        owner.copy(pendingCount = 3, dialog = SettingsDialog.Logout)
    )

    @Test
    fun settingsScreen_deleteAccountDialog_light() = capture(owner.copy(dialog = SettingsDialog.DeleteAccount))

    @Test
    fun settingsScreen_languageDialog_light() = capture(owner.copy(dialog = SettingsDialog.Language))

    @Test
    @Config(qualifiers = DeviceQualifiers.TABLET)
    fun settingsScreen_owner_tablet() = capture(owner, onBack = null)

    @Test
    @Config(qualifiers = DeviceQualifiers.FOLDABLE)
    fun settingsScreen_owner_foldable() = capture(owner, onBack = null)
}
