package com.shopkeeper.ui.screens.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The spec code field must stay open while the user edits it, even when the text is cleared. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SpecCodeInputRowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun string(id: Int): String =
        ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    private fun setRow(initialCode: String = "") {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                var code by remember { mutableStateOf(initialCode) }
                SpecCodeInputRow(code = code, onCodeChange = { code = it })
            }
        }
    }

    private fun input() = composeTestRule.onNode(hasSetTextAction())

    private fun field() = composeTestRule.onNodeWithText(string(R.string.spec_code_label), useUnmergedTree = true)

    @Test
    fun `clearing the typed code keeps the field open`() {
        setRow()
        composeTestRule.onNodeWithText(string(R.string.action_add_spec)).performClick()

        input().performTextInput("AB")
        composeTestRule.waitForIdle()
        input().performTextClearance()
        composeTestRule.waitForIdle()

        field().assertIsDisplayed()
    }

    @Test
    fun `clearing an existing code keeps the field open`() {
        setRow(initialCode = "400MFD")

        input().performTextClearance()
        composeTestRule.waitForIdle()

        field().assertIsDisplayed()
    }

    @Test
    fun `the hide button collapses the empty field`() {
        setRow()
        composeTestRule.onNodeWithText(string(R.string.action_add_spec)).performClick()
        composeTestRule.onNodeWithContentDescription(string(R.string.action_hide_spec)).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(string(R.string.action_add_spec)).assertIsDisplayed()
        field().assertDoesNotExist()
    }
}
