package com.shopkeeper.ui.screens.components

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the currency picker lets the user tap, which its screenshots cannot show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CurrencyPickerDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `when no currency matches, the empty state offers the typed text as the symbol`() {
        val chosen = mutableListOf<String>()
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CurrencyPickerDialog(currentCurrency = "$", onDismiss = {}, onSelectCurrency = { chosen += it })
            }
        }

        composeTestRule.onAllNodes(hasSetTextAction())[0].performTextReplacement("zzz ")
        val offer = ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.currency_use_custom_symbol, "zzz")
        composeTestRule.onNodeWithText(offer).performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("zzz"), chosen)
    }
}
