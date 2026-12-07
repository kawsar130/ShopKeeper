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
import androidx.navigation.compose.composable
import androidx.navigation.testing.TestNavHostController
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.AuthState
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
    private var authState by mutableStateOf<AuthState>(AuthState.Idle)

    private val signedIn = AuthState.Authenticated(
        email = "owner@shop.test",
        shopName = "Corner Shop",
        shopId = "shop-1"
    )
    private val demo = AuthState.Authenticated(
        email = "demo@shopkeeper.local",
        shopName = "Demo Local Shop",
        shopId = "DEMO_SHOP_LOCAL"
    )
    private val failure = AuthState.Error(UiText.StringResource(android.R.string.unknownName))
    private val newAccount = AuthState.NeedsShopSetup(email = "new@shop.test", displayName = "New Owner")
    private val staffOfTwoShops = AuthState.SelectExistingShop(
        email = "staff@shop.test",
        availableShops = listOf(ShopInfo(shopId = "a", shopName = "A"), ShopInfo(shopId = "b", shopName = "B"))
    )

    /** The app's NavHost, with empty screens, after the splash: [startState] is the state at that moment. */
    private fun startApp(startState: AuthState) {
        authState = startState
        composeTestRule.setContent {
            val context = LocalContext.current
            navController = remember {
                TestNavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
            }
            SessionNavHost(
                navController = navController,
                authState = authState,
                sideRailShown = false,
                signedOutScreens = {
                    composable<Destination.SignIn> {}
                    composable<Destination.ShopSetup> {}
                },
                shopScreens = {
                    composable<Destination.Products> {}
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

    private fun changeState(state: AuthState) {
        authState = state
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
        startApp(AuthState.Idle)
        assertEquals(Destination.SignIn, showing())

        changeState(AuthState.Loading)
        assertEquals("Signing in in progress stays on sign-in", Destination.SignIn, showing())

        changeState(signedIn)
        assertEquals(Destination.Products, showing())
        assertEquals(listOf(Destination.Products), backStack())
    }

    @Test
    fun `a new account goes to shop setup, and creating the shop opens the product list`() {
        startApp(AuthState.Idle)

        changeState(newAccount)
        assertEquals(Destination.ShopSetup, showing())
        assertEquals(listOf(Destination.ShopSetup), backStack())

        changeState(AuthState.Loading)
        assertEquals("Creating the shop stays on setup", Destination.ShopSetup, showing())

        changeState(signedIn)
        assertEquals(Destination.Products, showing())
        assertEquals(listOf(Destination.Products), backStack())
    }

    @Test
    fun `staff of several shops pick one in the shop picker`() {
        startApp(AuthState.Idle)

        changeState(staffOfTwoShops)
        assertEquals(Destination.ShopSetup, showing())

        changeState(signedIn)
        assertEquals(Destination.Products, showing())
    }

    @Test
    fun `Demo Mode opens the product list straight from sign-in`() {
        startApp(AuthState.Idle)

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
        changeState(AuthState.SigningOut)
        assertEquals(Destination.SignIn, showing())
        assertEquals(listOf(Destination.SignIn), backStack())

        changeState(AuthState.Idle)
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

        changeState(AuthState.SigningOut)
        changeState(AuthState.Idle)
        changeState(signedIn.copy(email = "other@shop.test", shopId = "shop-2"))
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
    fun `signing out from shop setup returns to sign-in`() {
        startApp(newAccount)
        assertEquals(Destination.ShopSetup, showing())

        changeState(AuthState.SigningOut)
        assertEquals(Destination.SignIn, showing())
        assertEquals(listOf(Destination.SignIn), backStack())
    }

    @Test
    fun `a failed sign-in stays on sign-in`() {
        startApp(AuthState.Idle)

        changeState(failure)
        assertEquals(Destination.SignIn, showing())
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

        // A changed signed-in state (the shop renamed) keeps the same target.
        changeState(signedIn.copy(shopName = "Corner Shop (renamed)"))
        assertEquals(Destination.Categories, showing())

        // FollowSession runs showSession again when the activity is recreated (rotation); the
        // screen the user is on must survive it.
        tap { showSession(SessionTarget.Main) }
        assertEquals(listOf(Destination.Products, Destination.Categories), backStack())
    }

    @Test
    fun `showing sign-in again on sign-in keeps the screen`() {
        startApp(AuthState.Idle)
        val entry = navController.currentBackStackEntry!!.id
        tap { showSession(SessionTarget.SignIn) }
        assertEquals(entry, navController.currentBackStackEntry!!.id)
    }

    @Test
    fun `progress and error states never move the user`() {
        assertNull(sessionTargetFor(AuthState.CheckingLogin))
        assertNull(sessionTargetFor(AuthState.Loading))
        assertNull(sessionTargetFor(failure))
        assertEquals(SessionTarget.SignIn, sessionTargetFor(AuthState.SigningOut))
        assertEquals(SessionTarget.SignIn, firstSessionTarget(failure))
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
