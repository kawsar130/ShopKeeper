package com.shopkeeper.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.DialogNavigator
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.testing.TestNavHostController
import com.shopkeeper.ui.viewmodel.SessionState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What Categories hands back to the product list (ADR-0007 part 9): it waits in the product list's
 * back stack entry and arrives once, in order, when the product list shows again. Drives the app's
 * NavHost as [SessionNavigationTest] does, with the real send and receive.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProductListResultTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var navController: TestNavHostController
    private var session by mutableStateOf<SessionState>(SessionState.InShop("shop-1"))
    private val received = mutableListOf<ProductListResult>()

    private fun startApp(startState: SessionState, sideRailShown: Boolean = false) {
        session = startState
        composeTestRule.setContent {
            val context = LocalContext.current
            navController = remember {
                TestNavHostController(context).apply {
                    navigatorProvider.addNavigator(ComposeNavigator())
                    navigatorProvider.addNavigator(DialogNavigator())
                }
            }
            SessionNavHost(
                navController = navController,
                session = session,
                sideRailShown = sideRailShown,
                signedOutScreens = {
                    composable<Destination.SignIn> {}
                    composable<Destination.ShopSetup> {}
                },
                shopScreens = {
                    composable<Destination.Products> { entry ->
                        ReceiveProductListResults(entry) { received += it }
                    }
                    dialog<Destination.ProductForm> {}
                    composable<Destination.Categories> {}
                    composable<Destination.Settings> {}
                    composable<Destination.Staff> {}
                }
            )
        }
        composeTestRule.waitForIdle()
    }

    private fun tap(action: TestNavHostController.() -> Unit) {
        composeTestRule.runOnIdle { navController.action() }
        composeTestRule.waitForIdle()
    }

    private val show = ProductListResult.ShowOnList(category = "Snacks", code = "101")
    private val showCategory = ProductListResult.ShowOnList(category = "Drinks", code = null)
    private val renamed = ProductListResult.CategoryRenamed(oldName = "Snacks", newName = "Treats")
    private val deleted = ProductListResult.CategoryDeleted(name = "Drinks")
    private val added = ProductListResult.ProductSaved(isNew = true)
    private val updated = ProductListResult.ProductSaved(isNew = false)
    private val gone = ProductListResult.EditedProductGone

    @Test
    fun `results sent from Categories arrive in order when the product list shows again`() {
        startApp(SessionState.InShop("shop-1"))
        tap { openShopSection(Destination.Categories) }

        tap {
            sendToProductList(renamed)
            sendToProductList(deleted)
            sendToProductList(show)
            sendToProductList(showCategory)
        }
        assertEquals("Nothing arrives while Categories shows", emptyList<ProductListResult>(), received)

        tap { popBackStack() }

        assertEquals(listOf(renamed, deleted, show, showCategory), received)
    }

    @Test
    fun `each result arrives once`() {
        startApp(SessionState.InShop("shop-1"))
        tap { openShopSection(Destination.Categories) }
        tap { sendToProductList(renamed) }
        tap { popBackStack() }

        tap { openShopSection(Destination.Settings) }
        tap { popBackStack() }

        assertEquals(listOf(renamed), received)
    }

    @Test
    fun `with the side rail, a result arrives once when Products is chosen again`() {
        startApp(SessionState.InShop("shop-1"), sideRailShown = true)
        tap { openShopSection(Destination.Categories) }
        tap { sendToProductList(renamed) }

        tap { openShopSection(Destination.Products) }
        assertEquals(Destination.Products, navController.currentBackStackEntry?.destination.toDestination())
        tap { openShopSection(Destination.Categories) }
        tap { openShopSection(Destination.Products) }

        assertEquals(listOf(renamed), received)
    }

    @Test
    fun `the product form, a dialog over the list, hands back each save once`() {
        startApp(SessionState.InShop("shop-1"))

        tap { navigate(Destination.ProductForm()) }
        assertEquals(Destination.ProductForm(), navController.currentBackStackEntry?.destination.toDestination())
        tap {
            sendToProductList(added)
            popBackStack<Destination.ProductForm>(inclusive = true)
        }
        tap { navigate(Destination.ProductForm(productId = "p-1")) }
        tap {
            sendToProductList(updated)
            popBackStack<Destination.ProductForm>(inclusive = true)
        }
        tap { navigate(Destination.ProductForm(productId = "p-2")) }
        tap {
            sendToProductList(gone)
            popBackStack<Destination.ProductForm>(inclusive = true)
        }

        assertEquals(listOf(added, updated, gone), received)
    }

    @Test
    fun `a second tap before the form shows does not stack a second form`() {
        startApp(SessionState.InShop("shop-1"))
        val list = composeTestRule.runOnIdle { navController.currentBackStackEntry!! }

        tap {
            openProductForm(from = list, productId = null)
            openProductForm(from = list, productId = "p-1")
        }

        val forms = navController.currentBackStack.value
            .count { it.destination.toDestination() is Destination.ProductForm }
        assertEquals(1, forms)
        tap { popBackStack<Destination.ProductForm>(inclusive = true) }
        assertEquals(Destination.Products, navController.currentBackStackEntry?.destination.toDestination())

        tap { openProductForm(from = list, productId = "p-1") }
        val shown = navController.currentBackStackEntry?.destination.toDestination()
        assertEquals("Once the list shows again, the form opens", Destination.ProductForm(), shown)
    }

    @Test
    fun `closing the form twice leaves the product list in place`() {
        startApp(SessionState.InShop("shop-1"))
        tap { navigate(Destination.ProductForm()) }

        tap { popBackStack<Destination.ProductForm>(inclusive = true) }
        tap { popBackStack<Destination.ProductForm>(inclusive = true) }

        assertEquals(Destination.Products, navController.currentBackStackEntry?.destination.toDestination())
    }

    @Test
    fun `a result sent while the product list shows arrives at once`() {
        startApp(SessionState.InShop("shop-1"))

        tap { sendToProductList(deleted) }

        assertEquals(listOf(deleted), received)
    }

    @Test
    fun `outside the shop there is no product list, and nothing is kept for one`() {
        startApp(SessionState.SignedOut)

        tap { sendToProductList(show) } // must not throw

        session = SessionState.InShop("shop-1")
        composeTestRule.waitForIdle()
        assertEquals(Destination.Products, navController.currentBackStackEntry?.destination.toDestination())
        assertEquals(emptyList<ProductListResult>(), received)
    }
}
