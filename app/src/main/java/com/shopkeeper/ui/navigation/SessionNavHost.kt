package com.shopkeeper.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.shopkeeper.ui.theme.ShopMotion
import com.shopkeeper.ui.theme.ShopMotion.screenEnter
import com.shopkeeper.ui.theme.ShopMotion.screenExit
import com.shopkeeper.ui.viewmodel.AuthState

/**
 * The app's NavHost: the signed-out graph ([AuthGraph]) and the shop ([MainGraph]), with the
 * session state as the only thing that moves the user between them (ADR-0007 part 9), and the
 * app's screen transitions.
 *
 * The screens are passed in, so the app and `SessionNavigationTest` run this same NavHost.
 *
 * @param signedOutScreens registers [Destination.SignIn] and [Destination.ShopSetup].
 * @param shopScreens registers [Destination.Products] (the start), [Destination.Categories],
 *   [Destination.Settings] and [Destination.Staff].
 * @param sideRailShown whether the tablet navigation rail is on screen; switching between the
 *   rail's sections then fades instead of sliding.
 */
@Composable
fun SessionNavHost(
    navController: NavHostController,
    authState: AuthState,
    sideRailShown: Boolean,
    signedOutScreens: NavGraphBuilder.() -> Unit,
    shopScreens: NavGraphBuilder.() -> Unit,
    modifier: Modifier = Modifier
) {
    // Fixes the graphs' start once. Later session changes go through FollowSession, and after a
    // rotation or process death the restored back stack wins, so this needs no saving.
    val firstTarget = remember { firstSessionTarget(authState) }
    FollowSession(navController = navController, authState = authState)

    // One set of screen transitions for taps, the back arrow and the back gesture (which plays
    // the same slide under the finger), so every way back looks the same.
    val slidePx = with(LocalDensity.current) { ShopMotion.SlideDistance.roundToPx() }
    fun AnimatedContentTransitionScope<NavBackStackEntry>.motion() = ShopMotion.kind(
        from = initialState.destination.toDestination(),
        to = targetState.destination.toDestination(),
        sideRailShown = sideRailShown
    )
    NavHost(
        navController = navController,
        startDestination = startGraphFor(firstTarget),
        modifier = modifier,
        enterTransition = { screenEnter(motion(), slidePx) },
        exitTransition = { screenExit(motion(), slidePx) },
        popEnterTransition = { screenEnter(motion(), slidePx) },
        popExitTransition = { screenExit(motion(), slidePx) },
        predictivePopEnterTransition = { _ -> screenEnter(motion(), slidePx, gesture = true) },
        predictivePopExitTransition = { _ -> screenExit(motion(), slidePx, gesture = true) }
    ) {
        authGraph(startTarget = firstTarget, builder = signedOutScreens)
        mainGraph(builder = shopScreens)
    }
}
