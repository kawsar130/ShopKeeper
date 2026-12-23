package com.shopkeeper.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.navigation
import com.shopkeeper.ui.viewmodel.SessionState

/**
 * The target for [session], or null while it is still being read (the splash covers that). Failed
 * attempts and work in progress belong to the screens, so they never move the user.
 */
fun sessionTargetFor(session: SessionState): SessionTarget? = when (session) {
    is SessionState.InShop -> SessionTarget.Main

    SessionState.NeedsShop -> SessionTarget.ShopSetup

    // Logging out shows sign-in at once; it shows the work still running as busy.
    SessionState.SignedOut, SessionState.SigningOut -> SessionTarget.SignIn

    SessionState.Checking -> null
}

/** Where the first screen after the splash is: the session's target, or sign-in when it has none. */
fun firstSessionTarget(session: SessionState): SessionTarget = sessionTargetFor(session) ?: SessionTarget.SignIn

/** The root graph's start: where the first screen after the splash lives. */
fun startGraphFor(target: SessionTarget): Any = if (target == SessionTarget.Main) MainGraph else AuthGraph

/** The signed-out graph. It starts at shop setup when that is where the session begins. */
fun NavGraphBuilder.authGraph(startTarget: SessionTarget, builder: NavGraphBuilder.() -> Unit) {
    val start: Destination = if (startTarget == SessionTarget.ShopSetup) Destination.ShopSetup else Destination.SignIn
    navigation<AuthGraph>(startDestination = start, builder = builder)
}

/** The graph of an open shop, starting at the product list. */
fun NavGraphBuilder.mainGraph(builder: NavGraphBuilder.() -> Unit) {
    navigation<MainGraph>(startDestination = Destination.Products, builder = builder)
}

/**
 * Shows [target] with a fresh back stack, so Back never returns to a signed-out screen from the
 * shop, or the other way round. It also drops the state the shop's sections saved between visits
 * ([openShopSection]), so the next account starts with fresh screens. Does nothing when [target]
 * is already showing, so it is safe to call again for the same session, after a rotation too.
 */
fun NavController.showSession(target: SessionTarget) {
    val current = currentBackStackEntry?.destination
    val alreadyShowing = when (target) {
        SessionTarget.Main -> current?.hierarchy?.any { it.hasRoute(MainGraph::class) } == true
        SessionTarget.SignIn -> current?.hasRoute(Destination.SignIn::class) == true
        SessionTarget.ShopSetup -> current?.hasRoute(Destination.ShopSetup::class) == true
    }
    if (alreadyShowing) return

    val route: Any = when (target) {
        SessionTarget.Main -> MainGraph
        SessionTarget.SignIn -> Destination.SignIn
        SessionTarget.ShopSetup -> Destination.ShopSetup
    }
    clearSavedScreens()
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

/**
 * Drops every back stack saved with `saveState`. By id, because looking a route up from the current
 * screen fails for screens in the other graph.
 */
private fun NavController.clearSavedScreens() {
    fun NavGraph.screens(): List<NavDestination> = flatMap { node ->
        if (node is NavGraph) node.screens() else listOf(node)
    }
    graph.screens().forEach { clearBackStack(it.id) }
}

/**
 * Opens one of the shop's sections from the bottom bar or rail: [Destination.Products],
 * [Destination.Categories] or [Destination.Settings]. Switching between Categories and Settings
 * (with Staff, which opens from Settings) keeps the one you leave, so it comes back as it was;
 * going to the product list, the root of the shop, closes it.
 */
fun NavController.openShopSection(section: Destination) {
    require(section == Destination.Products || section == Destination.Categories || section == Destination.Settings) {
        "Not a section of the shop: $section"
    }
    val current = currentBackStackEntry?.destination.toDestination()
    // A screen opened from Categories or Settings (Staff) counts as that section being open. Products is
    // the root, so choosing it always returns to the list, also from a screen opened over it.
    val alreadyOpen = current == section ||
        (section != Destination.Products && ShopSection.of(current) == ShopSection.of(section))
    if (alreadyOpen) return

    val keepsState = section != Destination.Products
    navigate(section) {
        popUpTo(Destination.Products) { saveState = keepsState }
        launchSingleTop = true
        restoreState = keepsState
    }
}

/**
 * Opens the product form over the product list ([from], its entry) on [productId], or on none to
 * add a product. Does nothing once something covers the list, so a second tap before the form
 * shows (on the add button, or on another product) can't stack a second form.
 */
fun NavController.openProductForm(from: NavBackStackEntry, productId: String?) {
    if (from.lifecycle.currentState != Lifecycle.State.RESUMED) return
    navigate(Destination.ProductForm(productId))
}

/**
 * Keeps the NavHost on the session's target (ADR-0007 part 9): the one place that moves the user
 * between sign-in, shop setup and the shop. Call it next to the NavHost that [navController] drives.
 */
@Composable
fun FollowSession(navController: NavController, session: SessionState) {
    val target = sessionTargetFor(session)
    LaunchedEffect(navController, target) {
        target?.let { navController.showSession(it) }
    }
}
