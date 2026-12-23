package com.shopkeeper.ui.screens.components

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the category picker sheet offers for a search, which its screenshots cannot show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CategoryPickerBottomSheetTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val chosen = mutableListOf<String>()

    private fun openSheetAndSearch(query: String) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoryPickerBottomSheet(
                    selectedCategory = "General",
                    availableCategories = persistentListOf("General", "Snacks"),
                    onCategorySelected = { chosen += it }
                )
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.category_add_new_chip))
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.onAllNodes(hasSetTextAction())[0].performTextReplacement(query)
        composeTestRule.waitForIdle()
    }

    @Test
    fun `typing All explains it is reserved and offers nothing to create`() {
        openSheetAndSearch("all")

        composeTestRule.onNodeWithText(context.getString(R.string.category_name_reserved)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.category_create_new, "all")).assertDoesNotExist()
    }

    @Test
    fun `a new name is offered trimmed and chosen when tapped`() {
        openSheetAndSearch(" Toys ")

        composeTestRule.onNodeWithText(context.getString(R.string.category_name_reserved)).assertDoesNotExist()
        composeTestRule.onNodeWithText(context.getString(R.string.category_create_new, "Toys"))
            .performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("Toys"), chosen)
    }
}
