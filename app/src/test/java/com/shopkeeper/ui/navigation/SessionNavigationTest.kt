package com.shopkeeper.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.DialogNavigator
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.testing.TestNavHostController
import com.shopkeeper.ui.viewmodel.SessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The session state alone decides between sign-in, shop setup and the shop (ADR-0007 part 9).
 * Drives [FollowSession] with the app's graphs and checks where each change lands, and that Back
 * never leads from the shop to a signed-out screen or the other way round.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SessionNavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var navController: TestNavHostController
    private var session by mutableStateOf<SessionState>(SessionState.SignedOut)

    private val signedIn = SessionState.InShop(shopId = "shop-1")
    private val demo = SessionState.InShop(shopId = "DEMO_SHOP_LOCAL")

    // Shop setup shows creating a shop and picking one of several alike: the account has no shop yet.
    private val newAccount = SessionState.NeedsShop
    private val staffOfTwoShops = SessionState.NeedsShop

    /** The app's NavHost, with empty screens, after the splash: [startState] is the state at that moment. */
    private fun startApp(startState: SessionState) {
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
                signedOutScreens = {
                    composable<Destination.SignIn> {}
                    composable<Destination.ShopSetup> {}
                },
                shopScreens = {
                    composable<Destination.Products> {}
                    dialog<Destination.ProductForm> {}
                    composable<Destination.Categories> {}
                    composable<Destination.Settings> {}
                    composable<Destination.Staff> {}
                }
            )
        }
        composeTestRule.waitForIdle()
    }

    /** Does [action] on the NavController, as a tap would, and waits for the screen to settle. */
    private fun tap(action: TestNavHostController.() -> Unit) {
        composeTestRule.runOnIdle { navController.action() }
        composeTestRule.waitForIdle()
    }

    private fun changeState(state: SessionState) {
        session = state
        composeTestRule.waitForIdle()
    }

    private fun showing(): Destination? = navController.currentBackStackEntry?.destination.toDestination()

    /** The screens on the back stack, oldest first, without the graphs. */
    private fun backStack(): List<Destination> {
        val entries = navController.currentBackStack.value
        return entries.mapNotNull { it.destination.toDestination() }
    }

    @Test
    fun `signing in to an existing shop opens the product list, and Back cannot return to sign-in`() {
        startApp(SessionState.SignedOut)
        assertEquals(Destination.SignIn, showing())

        changeState(signedIn)
        assertEquals(Destination.Products, showing())
        assertEquals(listOf(Destination.Products), backStack())
    }

    @Test
    fun `a new account goes to shop setup, and creating the shop opens the product list`() {
        startApp(SessionState.SignedOut)

        changeState(newAccount)
        assertEquals(Destination.ShopSetup, showing())
        assertEquals(listOf(Destination.ShopSetup), backStack())

        changeState(signedIn)
        assertEquals(Destination.Products, showing())
        assertEquals(listOf(Destination.Products), backStack())
    }

    @Test
    fun `staff of several shops pick one in the shop picker`() {
        startApp(SessionState.SignedOut)

        changeState(staffOfTwoShops)
        assertEquals(Destination.ShopSetup, showing())

        changeState(signedIn)
        assertEquals(Destination.Products, showing())
    }

    @Test
    fun `Demo Mode opens the product list straight from sign-in`() {
        startApp(SessionState.SignedOut)

        changeState(demo)
        assertEquals(Destination.Products, showing())
        assertEquals(listOf(Destination.Products), backStack())
    }

    @Test
    fun `logging out from Settings shows sign-in at once, with nothing to go back to`() {
        startApp(signedIn)
        tap { openShopSection(Destination.Settings) }
        assertEquals(listOf(Destination.Products, Destination.Settings), backStack())

        // Pending changes may still be uploading; the user waits on sign-in, not on Settings.
        changeState(SessionState.SigningOut)
        assertEquals(Destination.SignIn, showing())
        assertEquals(listOf(Destination.SignIn), backStack())

        changeState(SessionState.SignedOut)
        assertEquals(listOf(Destination.SignIn), backStack())
    }

    @Test
    fun `switching sections keeps the one you leave, within one session`() {
        startApp(signedIn)
        tap { openShopSection(Destination.Categories) }
        val firstVisit = navController.currentBackStackEntry!!.id

        tap { openShopSection(Destination.Settings) }
        tap { openShopSection(Destination.Categories) }

        assertEquals("Categories comes back as it was left", firstVisit, navController.currentBackStackEntry!!.id)
    }

    @Test
    fun `the next account does not get the previous account's sections back`() {
        startApp(signedIn)
        tap { openShopSection(Destination.Categories) }
        val previousAccount = navController.currentBackStackEntry!!.id
        // Saved, as the test above shows, until the session ends.
        tap { openShopSection(Destination.Settings) }

        changeState(SessionState.SigningOut)
        changeState(SessionState.SignedOut)
        changeState(SessionState.InShop(shopId = "shop-2"))
        tap { openShopSection(Destination.Categories) }

        assertEquals(Destination.Categories, showing())
        assertNotEquals("Categories starts fresh", previousAccount, navController.currentBackStackEntry!!.id)
    }

    @Test
    fun `Staff counts as the Settings section`() {
        startApp(signedIn)
        tap { openShopSection(Destination.Settings) }
        tap { navigate(Destination.Staff) }

        tap { openShopSection(Destination.Settings) }
        assertEquals(listOf(Destination.Products, Destination.Settings, Destination.Staff), backStack())
    }

    @Test
    fun `choosing Products with the product form open returns to the list`() {
        startApp(signedIn)
        tap { navigate(Destination.ProductForm()) }
        assertEquals(Destination.ProductForm(), showing())

        tap { openShopSection(Destination.Products) }

        assertEquals(listOf(Destination.Products), backStack())
    }

    @Test
    fun `every shop screen but the product list and its form ends the splash itself`() {
        // A new shop screen belongs here too: without it, a restore on that screen never leaves the splash.
        assertEquals(
            listOf(Destination.Categories, Destination.Settings, Destination.Staff),
            Destination.all.filter { showsWithoutProductList(it) }
        )
        assertFalse(showsWithoutProductList(null))
    }

    @Test
    fun `signing out from shop setup returns to sign-in`() {
        startApp(newAccount)
        assertEquals(Destination.ShopSetup, showing())

        changeState(SessionState.SigningOut)
        assertEquals(Destination.SignIn, showing())
        assertEquals(listOf(Destination.SignIn), backStack())
    }

    @Test
    fun `a failed sign-in stays on sign-in`() {
        startApp(SessionState.SignedOut)

        // A failed attempt saves nobody, so the session stays signed out (AuthViewModel shows why).
        changeState(SessionState.SignedOut)
        assertEquals(Destination.SignIn, showing())
    }

    @Test
    fun `a session being read again leaves every screen where it is`() {
        startApp(newAccount)
        changeState(SessionState.Checking)
        assertEquals(listOf(Destination.ShopSetup), backStack())

        changeState(signedIn)
        tap { openShopSection(Destination.Categories) }
        changeState(SessionState.Checking)
        assertEquals(listOf(Destination.Products, Destination.Categories), backStack())
    }

    @Test
    fun `the app opens where the session already is`() {
        startApp(signedIn)
        assertEquals(Destination.Products, showing())
        assertFalse(
            "The signed-out graph is not under the shop",
            navController.currentBackStack.value.any { it.destination.hasRoute(AuthGraph::class) }
        )
    }

    @Test
    fun `the app opens on shop setup when the account has no shop yet`() {
        startApp(newAccount)
        assertEquals(listOf(Destination.ShopSetup), backStack())
    }

    @Test
    fun `moving inside the shop is not undone by the session`() {
        startApp(signedIn)
        tap { openShopSection(Destination.Categories) }

        // A new signed-in state with the same target (an equal one is not even a change) keeps the screen.
        changeState(SessionState.InShop(shopId = "shop-1"))
        assertEquals(Destination.Categories, showing())

        // FollowSession runs showSession again when the activity is recreated (rotation); the
        // screen the user is on must survive it.
        tap { showSession(SessionTarget.Main) }
        assertEquals(listOf(Destination.Products, Destination.Categories), backStack())
    }

    @Test
    fun `showing sign-in again on sign-in keeps the screen`() {
        startApp(SessionState.SignedOut)
        val entry = navController.currentBackStackEntry!!.id
        tap { showSession(SessionTarget.SignIn) }
        assertEquals(entry, navController.currentBackStackEntry!!.id)
    }

    @Test
    fun `only a session still being read leaves the user where they are`() {
        assertNull(sessionTargetFor(SessionState.Checking))
        assertEquals(SessionTarget.SignIn, firstSessionTarget(SessionState.Checking))
    }

    @Test
    fun `each session state has its target`() {
        assertEquals(SessionTarget.SignIn, sessionTargetFor(SessionState.SignedOut))
        assertEquals(SessionTarget.SignIn, sessionTargetFor(SessionState.SigningOut))
        assertEquals(SessionTarget.ShopSetup, sessionTargetFor(SessionState.NeedsShop))
        assertEquals(SessionTarget.Main, sessionTargetFor(SessionState.InShop("shop-1")))
    }

    @Test
    fun `every destination type maps back from its graph node`() {
        startApp(signedIn)
        val screens = navController.graph.allDestinations().mapNotNull { it.toDestination() }
        assertEquals(Destination.all.toSet(), screens.toSet())
        assertEquals("Each screen is registered once", Destination.all.size, screens.size)
    }

    /** Every destination of this graph and of the graphs inside it, graphs included. */
    private fun NavGraph.allDestinations(): List<NavDestination> = flatMap { node ->
        if (node is NavGraph) listOf(node) + node.allDestinations() else listOf(node)
    }
}
