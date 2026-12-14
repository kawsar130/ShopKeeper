package com.shopkeeper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.navigation.ProductListResult
import com.shopkeeper.ui.navigation.ReceiveProductListResults
import com.shopkeeper.ui.screens.components.CategoryChips
import com.shopkeeper.ui.screens.components.ProductCard
import com.shopkeeper.ui.screens.components.SearchBarComponent
import com.shopkeeper.ui.screens.components.ShopConfirmationDialog
import com.shopkeeper.ui.screens.components.ShopEmptyState
import com.shopkeeper.ui.screens.components.ShopSnackbarHost
import com.shopkeeper.ui.screens.components.SyncStatusIndicator
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.theme.ShopMotion
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.util.ObserveEffects
import com.shopkeeper.ui.util.formatProductCode
import com.shopkeeper.ui.util.showUserMessage
import com.shopkeeper.ui.viewmodel.ProductListAction
import com.shopkeeper.ui.viewmodel.ProductListEffect
import com.shopkeeper.ui.viewmodel.ProductListUiState
import com.shopkeeper.ui.viewmodel.ProductListViewModel
import kotlinx.coroutines.launch

/**
 * The product list. Collects the ViewModel's state and effects, and the results other screens leave
 * for it ([resultsFrom], its own back stack entry). [onShowContent] runs once the list has its
 * products, which the app's splash waits for. [onOpenForm] opens the product form on a product's
 * id, or on none to add one.
 */
@Composable
fun ProductListRoute(
    resultsFrom: NavBackStackEntry,
    onShowContent: () -> Unit,
    onOpenForm: (productId: String?) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProductListViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isLoaded = !state.isLoading
    val showContent by rememberUpdatedState(onShowContent)
    LaunchedEffect(isLoaded) {
        if (isLoaded) showContent()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            // In its own coroutine, so a later effect never waits for a snackbar to go (ObserveEffects).
            is ProductListEffect.ShowMessage ->
                scope.launch { snackbarHostState.showUserMessage(effect.message, context) }
        }
    }
    ReceiveProductListResults(resultsFrom) { result ->
        viewModel.onAction(
            when (result) {
                is ProductListResult.ShowOnList -> ProductListAction.ShowOnList(result.category, result.code)

                is ProductListResult.CategoryRenamed ->
                    ProductListAction.CategoryRenamed(result.oldName, result.newName)

                is ProductListResult.CategoryDeleted -> ProductListAction.CategoryDeleted(result.name)

                is ProductListResult.ProductSaved -> ProductListAction.ProductSaved(result.isNew)

                ProductListResult.EditedProductGone -> ProductListAction.EditedProductGone
            }
        )
    }
    ProductListScreen(
        state = state,
        onAction = viewModel::onAction,
        onOpenForm = onOpenForm,
        onOpenCategories = onOpenCategories,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    )
}

/**
 * The shop's products with search, category filter and stock totals, and the delete dialog.
 * Stateless: everything comes from [state], and every tap goes to [onAction]; adding and editing
 * open the product form through [onOpenForm].
 */
@Composable
fun ProductListScreen(
    state: ProductListUiState,
    onAction: (ProductListAction) -> Unit,
    onOpenForm: (productId: String?) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { ShopSnackbarHost(snackbarHostState) },
        topBar = {
            ProductTopBarContent(
                totalCount = state.stats.totalCount,
                filteredCount = state.products.size,
                isFiltered = state.isFiltered,
                syncStatus = state.syncStatus,
                searchQuery = state.searchQuery,
                onSearchQueryChange = { onAction(ProductListAction.SearchChanged(it)) },
                categories = state.categories,
                selectedCategory = state.selectedCategory,
                onCategorySelected = { onAction(ProductListAction.CategorySelected(it)) },
                onRefreshSync = { onAction(ProductListAction.RefreshClicked) },
                onNavigateToCategories = onOpenCategories,
                onNavigateToSettings = onOpenSettings
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onOpenForm(null) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier.navigationBarsPadding()
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.products_add_product),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    ) { paddingValues ->
        ProductListBody(
            state = state,
            onAction = onAction,
            onOpenForm = onOpenForm,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        )
    }

    state.pendingDelete?.let { product -> DeleteProductDialog(product = product, onAction = onAction) }
}

/** Progress until Room answers, an empty state, or the grid of products. */
@Composable
private fun ProductListBody(
    state: ProductListUiState,
    onAction: (ProductListAction) -> Unit,
    onOpenForm: (productId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when {
            state.isLoading -> CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(36.dp)
            )

            // A shop just opened has nothing on this phone until its first download lands; saying
            // "add a product" then would invite codes that clash with the cloud's.
            state.products.isEmpty() && state.stats.totalCount == 0 && state.isDownloading ->
                DownloadingProducts()

            state.products.isEmpty() && state.stats.totalCount == 0 -> ShopEmptyState(
                icon = Icons.Default.Add,
                title = stringResource(R.string.products_empty_title),
                subtitle = stringResource(R.string.products_empty_subtitle),
                actionText = stringResource(R.string.products_add_product),
                actionIcon = Icons.Default.Add,
                onActionClick = { onOpenForm(null) }
            )

            state.products.isEmpty() -> ShopEmptyState(
                icon = Icons.Default.SearchOff,
                title = stringResource(R.string.search_no_results_title),
                subtitle = stringResource(R.string.search_no_results_subtitle),
                secondaryActionText = stringResource(R.string.search_clear_filters),
                onSecondaryActionClick = { onAction(ProductListAction.ClearFilters) }
            )

            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 320.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("product_list")
            ) {
                items(state.products, key = { it.id }, contentType = { "product" }) { product ->
                    ProductCard(
                        product = product,
                        currencySymbol = state.currencySymbol,
                        onEditClick = { onOpenForm(it.id) },
                        onDeleteClick = { onAction(ProductListAction.DeleteClicked(it)) },
                        modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "spacer") {
                    Spacer(modifier = Modifier.height(ShopSpacing.FabClearance))
                }
            }
        }
    }
}

@Composable
private fun DownloadingProducts() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp,
            modifier = Modifier.size(36.dp)
        )
        Spacer(modifier = Modifier.height(ShopSpacing.Large))
        Text(
            text = stringResource(R.string.products_downloading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DeleteProductDialog(product: Product, onAction: (ProductListAction) -> Unit) {
    ShopConfirmationDialog(
        onDismissRequest = { onAction(ProductListAction.DeleteDismissed) },
        title = stringResource(R.string.action_delete) + "?",
        subtitle = stringResource(R.string.product_delete_confirm, product.name),
        icon = Icons.Default.Delete,
        iconTint = MaterialTheme.colorScheme.error,
        iconContainerColor = MaterialTheme.colorScheme.errorContainer,
        confirmButtonText = stringResource(R.string.action_delete),
        confirmButtonColor = MaterialTheme.colorScheme.error,
        confirmButtonContentColor = MaterialTheme.colorScheme.onError,
        onConfirm = { onAction(ProductListAction.DeleteConfirmed) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(ShopSpacing.Medium)
        ) {
            Column {
                Text(
                    text = product.name,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(ShopSpacing.Hairline))
                val displayCode = formatProductCode(product.code)
                Text(
                    text = "${stringResource(R.string.code_prefix, displayCode)} • ${product.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ProductTopBarContent(
    totalCount: Int,
    filteredCount: Int,
    isFiltered: Boolean,
    syncStatus: SyncStatus,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    categories: List<String>,
    selectedCategory: String,
    onCategorySelected: (String) -> Unit,
    onRefreshSync: () -> Unit,
    onNavigateToCategories: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShopSpacing.Large, vertical = ShopSpacing.Small),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val stockSubtitle = if (isFiltered) {
                    pluralStringResource(R.plurals.products_total_count, filteredCount, filteredCount)
                } else {
                    pluralStringResource(R.plurals.products_total_count, totalCount, totalCount)
                }
                Text(
                    text = stockSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val isExpandedOrMedium = LocalConfiguration.current.screenWidthDp >= 600
            if (!isExpandedOrMedium) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
                ) {
                    IconButton(onClick = onRefreshSync) {
                        SyncStatusIndicator(status = syncStatus)
                    }

                    IconButton(onClick = onNavigateToCategories) {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = stringResource(R.string.products_view_categories),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.products_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Search Bar & Category Filter Strip (Animated Transition)
        AnimatedVisibility(
            visible = totalCount > 0,
            enter = ShopMotion.expandIn(),
            exit = ShopMotion.collapseOut()
        ) {
            Column(
                modifier = Modifier
                    // The cap first: after fillMaxWidth() it would never apply.
                    .widthIn(max = 840.dp)
                    .fillMaxWidth()
            ) {
                // Instant Search Bar
                SearchBarComponent(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    modifier = Modifier
                        .testTag("search_field")
                        .padding(horizontal = ShopSpacing.Large, vertical = ShopSpacing.Small)
                )

                // Category Filter Chips
                CategoryChips(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    onCategorySelected = onCategorySelected,
                    modifier = Modifier.padding(bottom = ShopSpacing.Small)
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}

@Preview(name = "TopBar: Empty Inventory (0 Products)", widthDp = 360, showBackground = true)
@Composable
fun ProductTopBarEmptyPreview() {
    ShopKeeperTheme {
        ProductTopBarContent(
            totalCount = 0,
            filteredCount = 0,
            isFiltered = false,
            syncStatus = SyncStatus.Idle,
            searchQuery = "",
            onSearchQueryChange = {},
            categories = emptyList(),
            selectedCategory = "All",
            onCategorySelected = {},
            onRefreshSync = {},
            onNavigateToCategories = {},
            onNavigateToSettings = {}
        )
    }
}

@Preview(name = "TopBar: With Products (Populated)", widthDp = 360, showBackground = true)
@Composable
fun ProductTopBarWithProductsPreview() {
    ShopKeeperTheme {
        ProductTopBarContent(
            totalCount = 12,
            filteredCount = 12,
            isFiltered = false,
            syncStatus = SyncStatus.Idle,
            searchQuery = "",
            onSearchQueryChange = {},
            categories = listOf("All", "Groceries", "Electronics", "Clothing"),
            selectedCategory = "All",
            onCategorySelected = {},
            onRefreshSync = {},
            onNavigateToCategories = {},
            onNavigateToSettings = {}
        )
    }
}
