package com.shopkeeper.ui.screens.components

import android.content.Context
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.screens.ProfitPreviewBox
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.viewmodel.ProfitPreview
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Two parts of a row never touch, at any width: one screenshot shows only one width (U-29). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w600dp-h800dp")
class MinimumGapTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun bounds(text: String): DpRect {
        val node = composeTestRule.onNodeWithText(text, substring = true, useUnmergedTree = true)
        return node.getBoundsInRoot()
    }

    /** Draws [content] at 240 to 480dp: the two texts are [leastGap] apart, or the second is on a line below. */
    private fun assertGapOrWrap(start: String, end: String, leastGap: Dp, content: @Composable (Modifier) -> Unit) {
        var width by mutableStateOf(240.dp)
        composeTestRule.setContent { ShopKeeperTheme { content(Modifier.requiredWidth(width)) } }

        var sideBySide = 0
        var wrapped = 0
        for (dp in 240..480 step 2) {
            width = dp.dp
            composeTestRule.waitForIdle()
            val first = bounds(start)
            val second = bounds(end)
            if (second.top >= first.bottom) {
                wrapped++
            } else {
                sideBySide++
                val gap = second.left - first.right
                assertTrue("At $width the texts are $gap apart", gap >= leastGap - 0.5.dp)
            }
        }
        assertTrue("Both layouts are covered: $sideBySide, $wrapped", sideBySide > 0 && wrapped > 0)
    }

    @Test
    fun `product card, stock and profit badges`() {
        val towel = Product(
            id = "1",
            code = "105",
            name = "Cotton Bath Towel",
            category = "Clothing",
            purchasePriceMinor = 6_000_013L,
            salesPriceMinor = 7_300_055L,
            quantity = 20,
            unit = "pcs"
        )
        // Each text sits inside its badge by Small, so the gap between the texts holds two of those as well.
        assertGapOrWrap("Stock:", "Profit:", leastGap = ShopSpacing.Small * 3) { modifier ->
            ProductCard(
                product = towel,
                currencySymbol = "$",
                onEditClick = {},
                onDeleteClick = {},
                modifier = modifier
            )
        }
    }

    @Test
    fun `product form, profit label and amount`() {
        val label = context.getString(R.string.profit_markup_label)
        assertGapOrWrap(label, "13,000.42", leastGap = ShopSpacing.Small) { modifier ->
            ProfitPreviewBox(
                profit = ProfitPreview(profitMinor = 1_300_042L, markupPercent = 21.7),
                currencySymbol = "$",
                modifier = modifier
            )
        }
    }

    @Test
    fun `category sheet, a long name and its product count`() {
        val longName = "Household cleaning supplies, detergents, brushes and other things for the kitchen and bathroom"
        composeTestRule.setContent {
            ShopKeeperTheme {
                CategoryPickerBottomSheet(
                    selectedCategory = "General",
                    availableCategories = persistentListOf("General", longName),
                    onCategorySelected = {},
                    categoryItemCounts = persistentMapOf(longName to 12)
                )
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.category_add_new_chip))
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()

        // The first match is the chip on the form behind the sheet.
        val name = composeTestRule.onAllNodesWithText(longName, useUnmergedTree = true).onLast().getBoundsInRoot()
        val count = bounds("12 items")
        val gap = count.left - name.right
        assertTrue("The name and its count are $gap apart", gap >= ShopSpacing.Small - 0.5.dp)
    }
}
