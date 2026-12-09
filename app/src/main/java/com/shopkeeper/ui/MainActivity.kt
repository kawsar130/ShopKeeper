package com.shopkeeper.ui

import android.os.Bundle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import com.shopkeeper.ui.navigation.AdaptiveNavigationShell
import com.shopkeeper.ui.navigation.Destination
import com.shopkeeper.ui.navigation.ProductListResult
import com.shopkeeper.ui.navigation.SessionNavHost
import com.shopkeeper.ui.navigation.openProductForm
import com.shopkeeper.ui.navigation.openShopSection
import com.shopkeeper.ui.navigation.sendToProductList
import com.shopkeeper.ui.navigation.toDestination
import com.shopkeeper.ui.screens.AuthRoute
import com.shopkeeper.ui.screens.CategoriesRoute
import com.shopkeeper.ui.screens.ProductFormRoute
import com.shopkeeper.ui.screens.ProductListRoute
import com.shopkeeper.ui.screens.SettingsRoute
import com.shopkeeper.ui.screens.ShopSetupRoute
import com.shopkeeper.ui.screens.StaffRoute
import com.shopkeeper.ui.screens.components.ShopFormDialogProperties
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.SessionState
import com.shopkeeper.ui.viewmodel.SessionViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val sessionViewModel: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // One splash: the system splash stays up until the first real screen is ready, instead
        // of being followed by a second, Compose-drawn splash.
        val splashScreen = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition {
            !sessionViewModel.isStartupDone.value
        }

        setContent {
            ShopKeeperTheme {
                Surface(
                    // Test tags become resource ids, so UiAutomator (Baseline Profile generator,
                    // Macrobenchmark) finds elements in every language.
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { testTagsAsResourceId = true },
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainAppNavHost(sessionViewModel = sessionViewModel)
                }
            }
        }
    }
}

@Composable
fun MainAppNavHost(sessionViewModel: SessionViewModel) {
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
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    } else {
        AdaptiveNavigationShell(
            currentDestination = currentDestination,
            syncStatus = syncStatus,
            onNavigateToProducts = { navController.openShopSection(Destination.Products) },
            onNavigateToCategories = { navController.openShopSection(Destination.Categories) },
            onNavigateToSettings = { navController.openShopSection(Destination.Settings) },
            onRefreshSync = sessionViewModel::refreshSync,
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
                    // Google sign-in and Demo Mode
                    composable<Destination.SignIn> {
                        AuthRoute(isSigningOut = session is SessionState.SigningOut)
                    }

                    // Create a shop, or pick one of this account's shops
                    composable<Destination.ShopSetup> {
                        ShopSetupRoute(onLogOut = sessionViewModel::logout)
                    }
                },
                shopScreens = {
                    // Product list and price checker
                    composable<Destination.Products> { entry ->
                        ProductListRoute(
                            resultsFrom = entry,
                            onShowContent = sessionViewModel::onShopScreenShown,
                            onOpenForm = { productId ->
                                navController.openProductForm(from = entry, productId = productId)
                            },
                            onOpenCategories = { navController.navigate(Destination.Categories) },
                            onOpenSettings = { navController.navigate(Destination.Settings) }
                        )
                    }

                    // Add or edit a product, a dialog over the list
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

                    // Categories
                    composable<Destination.Categories> {
                        CategoriesRoute(
                            onBack = if (isExpandedOrMedium) {
                                null
                            } else {
                                { navController.popBackStack() }
                            },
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

                    // Settings
                    composable<Destination.Settings> {
                        SettingsRoute(
                            onBack = if (isExpandedOrMedium) {
                                null
                            } else {
                                { navController.popBackStack() }
                            },
                            onOpenStaff = { navController.navigate(Destination.Staff) },
                            // Logging out and a deleted account return the session to sign-in; the NavHost follows it.
                            onLogOut = sessionViewModel::logout,
                            onDeletionFinish = sessionViewModel::logout
                        )
                    }

                    // Staff
                    composable<Destination.Staff> {
                        StaffRoute(onBack = { navController.popBackStack() })
                    }
                }
            )
        }
    }
}
