package com.shopkeeper.ui.screens

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.CategoriesAction
import com.shopkeeper.ui.viewmodel.CategoriesUiState
import com.shopkeeper.ui.viewmodel.CategoryDialog
import com.shopkeeper.ui.viewmodel.CategoryGroups
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the Categories screen lets the user do, which its screenshots cannot show. The screen is
 * stateless, so each test sets the state the ViewModel would answer an action with, and asserts
 * the actions the taps sent.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class CategoriesScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val actions = mutableListOf<CategoriesAction>()
    private var backs = 0
    private var state by mutableStateOf(CategoriesUiState())

    private val products = listOf(
        Product(id = "1", code = "101", name = "Frying Pan", category = "Kitchen", quantity = 3),
        Product(id = "2", code = "102", name = "Ladle", category = "Kitchen", quantity = 5),
        Product(id = "3", code = "201", name = "Rice 5kg", category = "Groceries", quantity = 10)
    )

    private val loaded = CategoriesUiState(
        isLoaded = true,
        groups = CategoryGroups.build(products, listOf("All", "General", "Kitchen", "Groceries")),
        productCount = products.size,
        currencySymbol = "$"
    )

    private fun string(id: Int, vararg args: Any): String {
        return ApplicationProvider.getApplicationContext<Context>().getString(id, *args)
    }

    private fun show(initial: CategoriesUiState) {
        state = initial
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CategoriesScreen(state = state, onAction = { actions += it }, onBack = { backs++ })
            }
        }
    }

    /** The open dialog's text field; the dialog is its own window, so match inside it. */
    private fun dialogTextField() = composeTestRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))

    private fun inDialog(text: String) = composeTestRule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    @Test
    fun `Add Category, a typed name and Add send the add actions in order`() {
        show(loaded)

        composeTestRule.onNodeWithText(string(R.string.category_action_add)).performClick()
        state = loaded.copy(dialog = CategoryDialog.Add(input = "", error = null))
        // Nothing to add yet.
        inDialog(string(R.string.action_add)).assertIsNotEnabled()
        dialogTextField().performTextInput("Snacks")
        state = loaded.copy(dialog = CategoryDialog.Add(input = "Snacks", error = null))
        inDialog(string(R.string.action_add)).assertIsEnabled().performClick()

        val expected = listOf(
            CategoriesAction.AddClicked,
            CategoriesAction.InputChanged("Snacks"),
            CategoriesAction.DialogConfirmed
        )
        assertEquals(expected, actions)
    }

    @Test
    fun `a category's Rename button, a new name and Save send the rename actions in order`() {
        show(loaded)

        composeTestRule.onNodeWithContentDescription(string(R.string.category_action_rename_named, "Kitchen"))
            .performClick()
        val renaming = CategoryDialog.Rename(oldName = "Kitchen", input = "Kitchen", error = null, mergesInto = false)
        state = loaded.copy(dialog = renaming)
        // The name has not changed yet, so there is nothing to save.
        inDialog(string(R.string.action_save)).assertIsNotEnabled()
        dialogTextField().performTextReplacement("Cookware")
        state = loaded.copy(dialog = renaming.copy(input = "Cookware"))
        inDialog(string(R.string.action_save)).assertIsEnabled().performClick()

        val expected = listOf(
            CategoriesAction.RenameClicked("Kitchen"),
            CategoriesAction.InputChanged("Cookware"),
            CategoriesAction.DialogConfirmed
        )
        assertEquals(expected, actions)
    }

    @Test
    fun `deleting a category with products asks where they go and confirms with the target chosen`() {
        show(loaded)

        composeTestRule.onNodeWithContentDescription(string(R.string.category_action_delete_named, "Kitchen"))
            .performClick()
        val deleting = CategoryDialog.Delete(
            name = "Kitchen",
            productCount = 2,
            targets = persistentListOf("General", "Groceries"),
            target = "General"
        )
        state = loaded.copy(dialog = deleting)
        // Open the picker (it shows the current target), then choose from its menu, not the list behind.
        inDialog(string(R.string.category_default_general)).performClick()
        composeTestRule.onNode(hasText("Groceries") and hasAnyAncestor(isPopup())).performClick()
        state = loaded.copy(dialog = deleting.copy(target = "Groceries"))
        inDialog("Groceries").assertExists()
        inDialog(string(R.string.category_dialog_reassign_and_delete_confirm)).performClick()

        val expected = listOf(
            CategoriesAction.DeleteClicked("Kitchen"),
            CategoriesAction.DeleteTargetChosen("Groceries"),
            CategoriesAction.DialogConfirmed
        )
        assertEquals(expected, actions)
    }

    @Test
    fun `an empty category is deleted without asking where its products go`() {
        val empty = CategoryDialog.Delete(name = "Toys", productCount = 0, targets = persistentListOf(), target = "")
        show(loaded.copy(dialog = empty))

        inDialog(string(R.string.category_dialog_reassign_label)).assertDoesNotExist()
        inDialog(string(R.string.category_action_delete)).performClick()

        assertEquals(listOf<CategoriesAction>(CategoriesAction.DialogConfirmed), actions)
    }

    @Test
    fun `General's Rename button asks to rename the stored General`() {
        show(loaded)
        val general = string(R.string.category_default_general)

        // Shown translated, but the action carries the stored name. (That it has no Delete button is in
        // TalkBackSemanticsTest.)
        composeTestRule.onNodeWithContentDescription(string(R.string.category_action_rename_named, general))
            .performScrollTo()
            .performClick()

        assertEquals(listOf<CategoriesAction>(CategoriesAction.RenameClicked("General")), actions)
    }

    @Test
    fun `Cancel in a dialog dismisses it`() {
        show(loaded.copy(dialog = CategoryDialog.Add(input = "Snacks", error = null)))

        inDialog(string(R.string.action_cancel)).performClick()

        assertEquals(listOf<CategoriesAction>(CategoriesAction.DialogDismissed), actions)
    }

    @Test
    fun `the top bar's back button calls onBack`() {
        show(loaded)

        composeTestRule.onNodeWithContentDescription(string(R.string.action_back)).performClick()

        assertEquals(1, backs)
        assertEquals(emptyList<CategoriesAction>(), actions)
    }

    @Test
    fun `with no categories, the empty state's button asks to add one`() {
        show(CategoriesUiState(isLoaded = true))

        composeTestRule.onNodeWithText(string(R.string.category_action_add)).performClick()

        assertEquals(listOf<CategoriesAction>(CategoriesAction.AddClicked), actions)
    }
}
