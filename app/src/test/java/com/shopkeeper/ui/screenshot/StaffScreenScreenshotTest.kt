package com.shopkeeper.ui.screenshot

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.data.model.StaffMember
import com.shopkeeper.ui.screens.StaffScreen
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.StaffUiState
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The stateless Staff screen with fixed states (ADR-0007 part 10). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class StaffScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val ownerWithStaff = StaffUiState(
        isOwner = true,
        staff = persistentListOf(
            StaffMember(email = "ana@cornershop.test", displayName = "Ana Rahman"),
            StaffMember(email = "ben.long.address.for.wrapping@cornershop.test")
        )
    )

    private fun capture(state: StaffUiState, darkTheme: Boolean = false) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = darkTheme) {
                StaffScreen(state = state, onAction = {}, onBack = {})
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun staffScreen_owner_light() = capture(ownerWithStaff)

    @Test
    fun staffScreen_owner_dark() = capture(ownerWithStaff, darkTheme = true)

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun staffScreen_owner_bengali() = capture(ownerWithStaff)

    @Test
    @Config(qualifiers = "es-" + RobolectricDeviceQualifiers.Pixel7)
    fun staffScreen_owner_spanish() = capture(ownerWithStaff)

    @Test
    fun staffScreen_ownerEmptyWithError_light() = capture(
        StaffUiState(
            isOwner = true,
            emailInput = "ana",
            emailError = UiText.StringResource(R.string.staff_error_invalid_email)
        )
    )

    @Test
    fun staffScreen_staffMember_light() = capture(ownerWithStaff.copy(isOwner = false))

    @Test
    fun staffScreen_staffMember_dark() = capture(ownerWithStaff.copy(isOwner = false), darkTheme = true)

    @Test
    fun staffScreen_removeDialog_light() = capture(ownerWithStaff.copy(pendingRemoval = ownerWithStaff.staff.first()))

    @Test
    fun staffScreen_addDialog_light() = capture(
        ownerWithStaff.copy(emailInput = "cara@cornershop.test", pendingAdd = "cara@cornershop.test")
    )

    /** The content stops growing at 760dp and centres on wide screens. */
    @Test
    @Config(qualifiers = DeviceQualifiers.TABLET)
    fun staffScreen_owner_tablet() = capture(ownerWithStaff)
}
