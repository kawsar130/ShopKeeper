package com.shopkeeper.ui

import android.os.Bundle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shopkeeper.R
import com.shopkeeper.ui.navigation.AdaptiveNavigationShell
import com.shopkeeper.ui.navigation.Destination
import com.shopkeeper.ui.navigation.SessionNavHost
import com.shopkeeper.ui.navigation.openShopSection
import com.shopkeeper.ui.navigation.toDestination
import com.shopkeeper.ui.screens.AuthScreen
import com.shopkeeper.ui.screens.CategoryScreen
import com.shopkeeper.ui.screens.ProductListScreen
import com.shopkeeper.ui.screens.SettingsScreen
import com.shopkeeper.ui.screens.ShopSetupScreen
import com.shopkeeper.ui.screens.StaffManagementScreen
import com.shopkeeper.ui.screens.components.ShopSnackbarHost
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.AuthState
import com.shopkeeper.ui.viewmodel.AuthViewModel
import com.shopkeeper.ui.viewmodel.ProductViewModel
import com.shopkeeper.ui.viewmodel.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val authViewModel: AuthViewModel by viewModels()
    private val productViewModel: ProductViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // One splash: the system splash stays up until the first real screen is ready, instead
        // of being followed by a second, Compose-drawn splash.
        val splashScreen = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition {
            isInitializing(authViewModel.authState.value, productViewModel.isLoading.value)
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
                    MainAppNavHost(
                        authViewModel = authViewModel,
                        productViewModel = productViewModel,
                        // Created on first use (Settings/Staff), not at launch: its init loads staff over the network.
                        settingsViewModel = { settingsViewModel }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppNavHost(
    authViewModel: AuthViewModel,
    productViewModel: ProductViewModel,
    settingsViewModel: () -> SettingsViewModel
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination.toDestination()
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    // Only whether the first list is ready: reading the full list state here would recompose the
    // whole app shell (and rebuild the nav graph) on every keystroke and database change.
    val isProductListLoading by productViewModel.isLoading.collectAsStateWithLifecycle()
    val syncStatus by productViewModel.syncStatus.collectAsStateWithLifecycle()
    val isExpandedOrMedium = LocalConfiguration.current.screenWidthDp >= 600

    val isInitializing = isInitializing(authState, isProductListLoading)

    // Tells Android (startup metrics, Play vitals, Macrobenchmark) when real content is on screen.
    ReportDrawnWhen { !isInitializing }

    if (isInitializing) {
        // The system splash (see MainActivity.onCreate) covers the screen until this changes.
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    } else {
        AdaptiveNavigationShell(
            currentDestination = currentDestination,
            syncStatus = syncStatus,
            onNavigateToProducts = { navController.openShopSection(Destination.Products) },
            onNavigateToCategories = { navController.openShopSection(Destination.Categories) },
            onNavigateToSettings = { navController.openShopSection(Destination.Settings) },
            onRefreshSync = { productViewModel.refresh() },
            isExpandedOrMedium = isExpandedOrMedium
        ) {
            // The session state alone moves the user between sign-in, shop setup and the shop
            // (ADR-0007 part 9); screens only change that state.
            SessionNavHost(
                navController = navController,
                authState = authState,
                sideRailShown = isExpandedOrMedium,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                signedOutScreens = {
                    // Google sign-in and Demo Mode
                    composable<Destination.SignIn> {
                        AuthScreen(authViewModel = authViewModel)
                    }

                    // Create a shop, or pick one of this account's shops
                    composable<Destination.ShopSetup> {
                        ShopSetupScreen(authViewModel = authViewModel)
                    }
                },
                shopScreens = {
                    // Product list and price checker
                    composable<Destination.Products> {
                        ProductListScreen(
                            viewModel = productViewModel,
                            onNavigateToCategories = { navController.navigate(Destination.Categories) },
                            onNavigateToSettings = { navController.navigate(Destination.Settings) }
                        )
                    }

                    // Categories
                    composable<Destination.Categories> {
                        val products by productViewModel.unfilteredProducts.collectAsStateWithLifecycle()
                        val categories by productViewModel.categories.collectAsStateWithLifecycle()
                        val currency by productViewModel.currencySymbol.collectAsStateWithLifecycle()

                        Scaffold(
                            topBar = {
                                Column {
                                    TopAppBar(
                                        title = {
                                            Text(
                                                text = stringResource(R.string.categories_title),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            )
                                        },
                                        navigationIcon = {
                                            if (!isExpandedOrMedium) {
                                                IconButton(onClick = { navController.popBackStack() }) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = stringResource(R.string.action_back)
                                                    )
                                                }
                                            }
                                        },
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                                            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        ) { padding ->
                            CategoryScreen(
                                products = products,
                                categories = categories,
                                currencySymbol = currency,
                                onCategoryClick = { selectedCat ->
                                    productViewModel.onCategorySelected(selectedCat)
                                    navController.popBackStack()
                                },
                                onProductClick = { product ->
                                    productViewModel.onCategorySelected(product.category)
                                    productViewModel.onSearchQueryChanged(product.code)
                                    navController.popBackStack()
                                },
                                onAddCategory = { newCat ->
                                    productViewModel.addCategory(newCat)
                                },
                                onRenameCategory = { oldName, newName ->
                                    productViewModel.renameCategory(oldName, newName)
                                },
                                onDeleteCategory = { categoryToDelete, reassignTo ->
                                    productViewModel.deleteCategory(categoryToDelete, reassignTo)
                                },
                                modifier = Modifier.padding(padding)
                            )
                        }
                    }

                    // Settings
                    composable<Destination.Settings> {
                        val settingsSnackbarHostState = remember { SnackbarHostState() }
                        Scaffold(
                            snackbarHost = { ShopSnackbarHost(settingsSnackbarHostState) },
                            topBar = {
                                Column {
                                    TopAppBar(
                                        title = {
                                            Text(
                                                text = stringResource(R.string.settings_title),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            )
                                        },
                                        navigationIcon = {
                                            if (!isExpandedOrMedium) {
                                                IconButton(onClick = { navController.popBackStack() }) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = stringResource(R.string.action_back)
                                                    )
                                                }
                                            }
                                        },
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                                            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        ) { padding ->
                            SettingsScreen(
                                viewModel = settingsViewModel(),
                                snackbarHostState = settingsSnackbarHostState,
                                onNavigateToStaff = { navController.navigate(Destination.Staff) },
                                // Logging out returns the session to sign-in; the NavHost follows it.
                                onLogout = { authViewModel.logout() },
                                onAccountDeleted = { authViewModel.logout() },
                                modifier = Modifier.padding(padding)
                            )
                        }
                    }

                    // Staff
                    composable<Destination.Staff> {
                        val staffSnackbarHostState = remember { SnackbarHostState() }
                        Scaffold(
                            snackbarHost = { ShopSnackbarHost(staffSnackbarHostState) },
                            topBar = {
                                Column {
                                    TopAppBar(
                                        title = {
                                            Text(
                                                text = stringResource(R.string.staff_title),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            )
                                        },
                                        navigationIcon = {
                                            IconButton(onClick = { navController.popBackStack() }) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                    contentDescription = stringResource(R.string.action_back)
                                                )
                                            }
                                        },
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                                            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        ) { padding ->
                            StaffManagementScreen(
                                viewModel = settingsViewModel(),
                                snackbarHostState = staffSnackbarHostState,
                                modifier = Modifier.padding(padding)
                            )
                        }
                    }
                }
            )
        }
    }
}

/** True until the first real screen (sign-in, setup or the loaded product list) can be shown. */
private fun isInitializing(authState: AuthState, isProductListLoading: Boolean): Boolean = authState is AuthState.CheckingLogin ||
    (authState is AuthState.Authenticated && isProductListLoading)
