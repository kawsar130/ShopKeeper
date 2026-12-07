package com.shopkeeper.ui.util

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.testing.TestLifecycleOwner
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Every screen's effects (snackbars, share sheets) go through [ObserveEffects], so it must deliver
 * each effect once, only while the screen is started, and keep the ones sent while it is not.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ObserveEffectsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val effects = Channel<Int>(Channel.BUFFERED)
    private val handled = mutableListOf<Int>()
    private lateinit var lifecycle: TestLifecycleOwner

    private fun showScreen(state: Lifecycle.State) {
        composeTestRule.runOnUiThread { lifecycle = TestLifecycleOwner(state) }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycle) {
                ObserveEffects(effects.receiveAsFlow()) { handled += it }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun moveTo(state: Lifecycle.State) {
        composeTestRule.runOnUiThread { lifecycle.currentState = state }
        composeTestRule.waitForIdle()
    }

    private fun send(vararg values: Int) {
        values.forEach { effects.trySend(it) }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `each effect is handled once, in order`() {
        showScreen(Lifecycle.State.RESUMED)
        send(1, 2, 3)
        assertEquals(listOf(1, 2, 3), handled)
    }

    @Test
    fun `an effect sent before the screen starts waits for it`() {
        showScreen(Lifecycle.State.CREATED)
        send(1)
        assertEquals("Nothing is handled before the screen starts", emptyList<Int>(), handled)

        moveTo(Lifecycle.State.STARTED)
        assertEquals(listOf(1), handled)
    }

    @Test
    fun `a stopped screen handles nothing until it starts again`() {
        showScreen(Lifecycle.State.RESUMED)
        send(1)
        moveTo(Lifecycle.State.CREATED)
        send(2)
        assertEquals(listOf(1), handled)

        moveTo(Lifecycle.State.RESUMED)
        assertEquals("The effect sent while stopped is handled once on return", listOf(1, 2), handled)
    }
}
