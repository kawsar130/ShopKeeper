package com.shopkeeper.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.data.model.StaffMember
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.StaffAction
import com.shopkeeper.ui.viewmodel.StaffUiState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the Staff screen lets the owner type and tap, which its screenshots cannot show (P2-18). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class StaffScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val actions = mutableListOf<StaffAction>()
    private var backs = 0

    private val ana = StaffMember(email = "ana@cornershop.test", displayName = "Ana Rahman")
    private val ben = StaffMember(email = "ben@cornershop.test")

    private val ownerWithStaff = StaffUiState(isOwner = true, staff = persistentListOf(ana, ben))

    private fun string(id: Int, vararg args: Any): String {
        return ApplicationProvider.getApplicationContext<Context>().getString(id, *args)
    }

    private fun show(state: StaffUiState) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                StaffScreen(state = state, onAction = { actions += it }, onBack = { backs++ })
            }
        }
    }

    private fun emailField() = composeTestRule.onNode(
        hasSetTextAction() and hasContentDescription(string(R.string.staff_add_label))
    )

    @Test
    fun `typing an address sends it`() {
        show(ownerWithStaff)

        emailField().performTextInput("cara@cornershop.test")

        assertEquals(listOf<StaffAction>(StaffAction.EmailChanged("cara@cornershop.test")), actions)
    }

    @Test
    fun `the add button asks to add the typed address`() {
        show(ownerWithStaff.copy(emailInput = "cara@cornershop.test"))

        composeTestRule.onNodeWithText(string(R.string.staff_add_button)).performClick()

        assertEquals(listOf<StaffAction>(StaffAction.AddClicked), actions)
    }

    @Test
    fun `a refused address shows why under the field`() {
        show(
            StaffUiState(
                isOwner = true,
                emailInput = "ana",
                emailError = UiText.StringResource(R.string.staff_error_invalid_email)
            )
        )

        composeTestRule.onNodeWithText(string(R.string.staff_error_invalid_email)).assertIsDisplayed()
    }

    @Test
    fun `the add dialog names the address and Confirm adds it`() {
        val cara = "cara@cornershop.test"
        show(ownerWithStaff.copy(emailInput = cara, pendingAdd = cara))

        composeTestRule.onNodeWithText(string(R.string.staff_add_dialog_title)).assertIsDisplayed()
        // The dialog's summary, not the field behind it, which holds the same address.
        composeTestRule.onNode(hasText(cara) and !hasSetTextAction()).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.action_confirm)).performClick()

        assertEquals(listOf<StaffAction>(StaffAction.AddConfirmed), actions)
    }

    @Test
    fun `Cancel in the add dialog dismisses it without adding`() {
        val cara = "cara@cornershop.test"
        show(ownerWithStaff.copy(emailInput = cara, pendingAdd = cara))

        composeTestRule.onNodeWithText(string(R.string.action_cancel)).performClick()

        assertEquals(listOf<StaffAction>(StaffAction.AddDismissed), actions)
    }

    @Test
    fun `a member's remove button asks to remove that member`() {
        show(ownerWithStaff)

        composeTestRule.onNodeWithContentDescription(string(R.string.action_remove_staff_named, ben.email))
            .performClick()

        assertEquals(listOf<StaffAction>(StaffAction.RemoveClicked(ben)), actions)
    }

    @Test
    fun `a remove button names the member as their row does`() {
        show(ownerWithStaff)

        // Ana has a display name, so her button uses it; Ben has none, so his uses his address (U-25).
        composeTestRule.onNodeWithContentDescription(string(R.string.action_remove_staff_named, ana.displayName))
            .performClick()

        assertEquals(listOf<StaffAction>(StaffAction.RemoveClicked(ana)), actions)
    }

    @Test
    fun `the remove dialog names the member and Delete removes them`() {
        show(ownerWithStaff.copy(pendingRemoval = ana))

        composeTestRule.onNodeWithText(string(R.string.staff_remove_confirm, ana.email)).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.action_delete)).performClick()

        assertEquals(listOf<StaffAction>(StaffAction.RemoveConfirmed), actions)
    }

    @Test
    fun `Cancel in the remove dialog dismisses it without removing`() {
        show(ownerWithStaff.copy(pendingRemoval = ana))

        composeTestRule.onNodeWithText(string(R.string.action_cancel)).performClick()

        assertEquals(listOf<StaffAction>(StaffAction.RemoveDismissed), actions)
    }

    @Test
    fun `staff see neither the add form nor a remove button`() {
        show(ownerWithStaff.copy(isOwner = false))

        composeTestRule.onNodeWithText(string(R.string.staff_collaborator_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.staff_add_button)).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(string(R.string.action_remove_staff_named, ana.displayName))
            .assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(string(R.string.action_remove_staff_named, ben.email))
            .assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = LANDSCAPE_PHONE)
    fun `in landscape with many staff, the last member's remove button can be scrolled to`() {
        // The screen scrolls as a whole (P2-15): a phone on its side shows only the form at first.
        val many = (1..12).map { StaffMember(email = "member$it@cornershop.test") }
        show(StaffUiState(isOwner = true, staff = many.toPersistentList()))

        composeTestRule.onNodeWithContentDescription(string(R.string.action_remove_staff_named, many.last().email))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(listOf<StaffAction>(StaffAction.RemoveClicked(many.last())), actions)
    }

    @Test
    fun `the back button goes back without an action`() {
        show(ownerWithStaff)

        composeTestRule.onNodeWithContentDescription(string(R.string.action_back)).performClick()

        assertEquals(1, backs)
        assertEquals(emptyList<StaffAction>(), actions)
    }
}

/** A Pixel 7 on its side: wide, and only 411dp tall. */
private const val LANDSCAPE_PHONE =
    "w914dp-h411dp-normal-long-notround-land-420dpi-finger-keyshidden-nokeys-navhidden-nonav"
