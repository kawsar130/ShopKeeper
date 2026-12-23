package com.shopkeeper.ui.util

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The app language as Compose state. On API 32, where AppCompat keeps the choice itself. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class AppLanguageStateTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var language: AppLanguageState

    private fun show() {
        composeTestRule.setContent {
            language = rememberAppLanguageState()
            Text(language.current.name)
        }
    }

    @After
    fun tearDown() = LanguageManager.setLanguage(AppLanguage.SYSTEM)

    @Test
    fun `choosing a language applies it and redraws, without the activity restarting`() {
        show()
        composeTestRule.onNodeWithText("SYSTEM").assertIsDisplayed()

        composeTestRule.runOnIdle { language.choose(AppLanguage.BENGALI) }

        composeTestRule.onNodeWithText("BENGALI").assertIsDisplayed()
        assertEquals(AppLanguage.BENGALI, LanguageManager.getCurrentLanguage())
    }

    @Test
    fun `a language changed elsewhere shows when the screen comes back`() {
        show()

        composeTestRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        LanguageManager.setLanguage(AppLanguage.SPANISH)
        composeTestRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        composeTestRule.onNodeWithText("SPANISH").assertIsDisplayed()
    }
}
