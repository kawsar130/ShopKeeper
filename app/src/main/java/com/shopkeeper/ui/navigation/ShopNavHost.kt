package com.shopkeeper.ui.navigation

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import com.shopkeeper.ui.screens.AuthRoute
import com.shopkeeper.ui.screens.CategoriesRoute
import com.shopkeeper.ui.screens.ProductFormRoute
import com.shopkeeper.ui.screens.ProductListRoute
import com.shopkeeper.ui.screens.SettingsRoute
import com.shopkeeper.ui.screens.ShopSetupRoute
import com.shopkeeper.ui.screens.StaffRoute
import com.shopkeeper.ui.screens.components.ShopFormDialogProperties
import com.shopkeeper.ui.viewmodel.SessionState
import com.shopkeeper.ui.viewmodel.SessionViewModel

/**
 * The app below the theme: the tablet navigation rail, [SessionNavHost] and every screen in it.
 *
 * It reads the session from [sessionViewModel], the one activity-scoped ViewModel, and tells it
 * when the first shop screen is drawn, which ends the system splash (`MainActivity`).
 */
@Composable
fun ShopNavHost(sessionViewModel: SessionViewModel, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination.toDestination()
    val session by sessionViewModel.state.collectAsStateWithLifecycle()
    val isStartupDone by sessionViewModel.isStartupDone.collectAsStateWithLifecycle()
    val syncStatus by sessionViewModel.syncStatus.collectAsStateWithLifecycle()
    val isExpandedOrMedium = LocalConfiguration.current.screenWidthDp >= 600

    // Tells Android (startup metrics, Play vitals, Macrobenchmark) when real content is on screen.
    ReportDrawnWhen { isStartupDone }

    // The screens compose as soon as the session is known, under the system splash (MainActivity.onCreate),
    // so the product list loads while the splash is still up, which waits for it (isStartupDone).
    // A shop restored on another screen (after process death) has no product list to wait for.
    val restoredOnAnotherShopScreen =
        currentDestination in setOf(Destination.Categories, Destination.Settings, Destination.Staff)
    LaunchedEffect(restoredOnAnotherShopScreen) {
        if (restoredOnAnotherShopScreen) sessionViewModel.onShopScreenShown()
    }

    if (session is SessionState.Checking) {
        Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    AdaptiveNavigationShell(
        currentDestination = currentDestination,
        syncStatus = syncStatus,
        onNavigateToProducts = { navController.openShopSection(Destination.Products) },
        onNavigateToCategories = { navController.openShopSection(Destination.Categories) },
        onNavigateToSettings = { navController.openShopSection(Destination.Settings) },
        onRefreshSync = sessionViewModel::refreshSync,
        modifier = modifier,
        isExpandedOrMedium = isExpandedOrMedium
    ) {
        // The session state alone moves the user between sign-in, shop setup and the shop
        // (ADR-0007 part 9); screens only change that state.
        SessionNavHost(
            navController = navController,
            session = session,
            sideRailShown = isExpandedOrMedium,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            signedOutScreens = {
                authScreens(
                    isSigningOut = { session is SessionState.SigningOut },
                    onLogOut = sessionViewModel::logout
                )
            },
            shopScreens = {
                productScreens(navController = navController, onShowContent = sessionViewModel::onShopScreenShown)
                shopSectionScreens(
                    navController = navController,
                    sideRailShown = isExpandedOrMedium,
                    onLogOut = sessionViewModel::logout
                )
            }
        )
    }
}

/** Sign-in (Google and Demo Mode) and shop setup (create a shop, or pick one of this account's). */
private fun NavGraphBuilder.authScreens(isSigningOut: () -> Boolean, onLogOut: () -> Unit) {
    composable<Destination.SignIn> {
        AuthRoute(isSigningOut = isSigningOut())
    }
    composable<Destination.ShopSetup> {
        ShopSetupRoute(onLogOut = onLogOut)
    }
}

/**
 * The product list (the shop's start, and the price checker) and the product form, a dialog over
 * it. [onShowContent] runs once the list has drawn its products.
 */
private fun NavGraphBuilder.productScreens(navController: NavHostController, onShowContent: () -> Unit) {
    composable<Destination.Products> { entry ->
        ProductListRoute(
            resultsFrom = entry,
            onShowContent = onShowContent,
            onOpenForm = { productId -> navController.openProductForm(from = entry, productId = productId) },
            onOpenCategories = { navController.navigate(Destination.Categories) },
            onOpenSettings = { navController.navigate(Destination.Settings) }
        )
    }

    // Closing pops only the form, so a second tap on Cancel can't pop the list too.
    dialog<Destination.ProductForm>(dialogProperties = ShopFormDialogProperties) {
        ProductFormRoute(
            onSaveComplete = { isNew ->
                navController.sendToProductList(ProductListResult.ProductSaved(isNew))
                navController.popBackStack<Destination.ProductForm>(inclusive = true)
            },
            onProductDelete = {
                navController.sendToProductList(ProductListResult.EditedProductGone)
                navController.popBackStack<Destination.ProductForm>(inclusive = true)
            },
            onClose = { navController.popBackStack<Destination.ProductForm>(inclusive = true) }
        )
    }
}

/**
 * Categories, Settings and Staff. Categories and Settings show no back arrow when [sideRailShown],
 * because the tablet rail is the way back.
 */
private fun NavGraphBuilder.shopSectionScreens(
    navController: NavHostController,
    sideRailShown: Boolean,
    onLogOut: () -> Unit
) {
    val backUnlessRail: (() -> Unit)? = if (sideRailShown) null else ({ navController.popBackStack() })

    composable<Destination.Categories> {
        CategoriesRoute(
            onBack = backUnlessRail,
            // Navigation results: the product list reads them when it shows again.
            onShowOnProductList = { category, code ->
                navController.sendToProductList(ProductListResult.ShowOnList(category, code))
                navController.popBackStack()
            },
            onCategoryRename = { old, new ->
                navController.sendToProductList(ProductListResult.CategoryRenamed(old, new))
            },
            onCategoryDelete = { name ->
                navController.sendToProductList(ProductListResult.CategoryDeleted(name))
            }
        )
    }

    composable<Destination.Settings> {
        SettingsRoute(
            onBack = backUnlessRail,
            onOpenStaff = { navController.navigate(Destination.Staff) },
            // Logging out and a deleted account return the session to sign-in; the NavHost follows it.
            onLogOut = onLogOut,
            onDeletionFinish = onLogOut
        )
    }

    composable<Destination.Staff> {
        StaffRoute(onBack = { navController.popBackStack() })
    }
}
