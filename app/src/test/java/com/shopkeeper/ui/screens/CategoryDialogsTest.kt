package com.shopkeeper.ui.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.CategoriesAction
import com.shopkeeper.ui.viewmodel.CategoryDialog
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the category dialogs let the user tap, which their screenshots cannot show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CategoryDialogsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val actions = mutableListOf<CategoriesAction>()

    private fun showDeleteDialog() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoryDialogs(
                    dialog = CategoryDialog.Delete(
                        name = "Kitchen",
                        productCount = 1,
                        targets = persistentListOf("General", "Groceries"),
                        target = "General"
                    ),
                    onAction = { actions += it }
                )
            }
        }
    }

    @Test
    fun `the delete dialog's picker opens the list of categories and sends the one chosen`() {
        showDeleteDialog()

        composeTestRule.onNodeWithText("General").performClick()
        composeTestRule.onNodeWithText("Groceries").performClick()

        assertEquals(listOf<CategoriesAction>(CategoriesAction.DeleteTargetChosen("Groceries")), actions)
        composeTestRule.onNodeWithText("Groceries").assertDoesNotExist()
    }

    @Test
    fun `TalkBack's click on the picker's text opens the list`() {
        showDeleteDialog()

        // A screen reader clicks the node that carries the text, so that node must open the menu.
        composeTestRule.onNodeWithText("General").performSemanticsAction(SemanticsActions.OnClick)

        composeTestRule.onNodeWithText("Groceries").assertIsDisplayed()
    }
}
