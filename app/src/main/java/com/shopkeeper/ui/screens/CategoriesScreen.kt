package com.shopkeeper.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shopkeeper.R
import com.shopkeeper.ui.screens.components.ShopEmptyState
import com.shopkeeper.ui.screens.components.ShopSnackbarHost
import com.shopkeeper.ui.screens.components.ShopTopBar
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.bodyCompact
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.theme.fieldText
import com.shopkeeper.ui.util.ObserveEffects
import com.shopkeeper.ui.util.showUserMessage
import com.shopkeeper.ui.viewmodel.CategoriesAction
import com.shopkeeper.ui.viewmodel.CategoriesEffect
import com.shopkeeper.ui.viewmodel.CategoriesUiState
import com.shopkeeper.ui.viewmodel.CategoriesViewModel
import kotlinx.coroutines.launch

/**
 * The Categories destination: owns the [CategoriesViewModel], shows its messages and hands the
 * product list's part to the caller (ADR-0007 part 1).
 *
 * @param onShowOnProductList leave for the product list, filtered to a category and, when a
 *   product was tapped, searched for its code.
 * @param onCategoryRename a category was renamed: the product list's filter follows it.
 * @param onCategoryDelete a category was deleted: the product list's filter drops it.
 */
@Composable
fun CategoriesRoute(
    onShowOnProductList: (category: String, code: String?) -> Unit,
    onCategoryRename: (oldName: String, newName: String) -> Unit,
    onCategoryDelete: (name: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            // In its own coroutine: a snackbar stays up for seconds, and the effects after it
            // (leaving for the product list, keeping its filter in step) must not wait for it.
            is CategoriesEffect.ShowMessage -> scope.launch {
                snackbarHostState.showUserMessage(effect.message, context)
            }

            is CategoriesEffect.ShowOnProductList -> onShowOnProductList(effect.category, effect.code)

            is CategoriesEffect.CategoryRenamed -> onCategoryRename(effect.oldName, effect.newName)

            is CategoriesEffect.CategoryDeleted -> onCategoryDelete(effect.name)
        }
    }
    CategoriesScreen(
        state = state,
        onAction = viewModel::onAction,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    )
}

/**
 * Every category with its products and Buying and Selling totals, and adding, renaming (or
 * merging) and deleting categories. Stateless apart from which cards are expanded.
 */
@Composable
fun CategoriesScreen(
    state: CategoriesUiState,
    onAction: (CategoriesAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = { ShopTopBar(title = stringResource(R.string.categories_title)) },
        snackbarHost = { ShopSnackbarHost(snackbarHostState) }
    ) { padding ->
        CategoriesContent(state = state, onAction = onAction, modifier = Modifier.padding(padding))
    }
    CategoryDialogs(dialog = state.dialog, onAction = onAction)
}

@Composable
private fun CategoriesContent(
    state: CategoriesUiState,
    onAction: (CategoriesAction) -> Unit,
    modifier: Modifier = Modifier
) {
    // Which cards are open is screen-only state; it does not need to outlive the screen.
    val expanded = remember { mutableStateMapOf<String, Boolean>() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (!state.isLoaded) {
            // Room answers within a frame or two; an empty state or a list of one would only flash.
            return@Box
        }
        if (state.groups.isEmpty()) {
            ShopEmptyState(
                icon = Icons.Default.Category,
                title = stringResource(R.string.categories_empty),
                subtitle = stringResource(R.string.categories_empty_subtitle),
                actionText = stringResource(R.string.category_action_add),
                actionIcon = Icons.Default.Add,
                onActionClick = { onAction(CategoriesAction.AddClicked) },
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 360.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = ShopSpacing.Large),
                contentPadding = PaddingValues(top = ShopSpacing.Medium, bottom = ShopSpacing.Huge),
                horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium),
                verticalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = CategoriesContentType.HEADER) {
                    CategoriesHeader(
                        categoryCount = state.groups.size,
                        productCount = state.productCount,
                        onAdd = { onAction(CategoriesAction.AddClicked) }
                    )
                }
                items(state.groups, key = { it.name }, contentType = { CategoriesContentType.CATEGORY }) { group ->
                    CategoryCard(
                        group = group,
                        currencySymbol = state.currencySymbol,
                        isExpanded = expanded[group.name] ?: false,
                        onToggle = { expanded[group.name] = !(expanded[group.name] ?: false) },
                        onAction = onAction,
                        modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                    )
                }
                item(contentType = CategoriesContentType.SPACER) {
                    Spacer(modifier = Modifier.height(ShopSpacing.ExtraLarge))
                }
            }
        }
    }
}

/** The kinds of grid item, so the grid reuses a card's composition only for another card. */
private enum class CategoriesContentType { HEADER, CATEGORY, SPACER }

/** How many categories and products there are, and the add button. */
@Composable
private fun CategoriesHeader(categoryCount: Int, productCount: Int, onAdd: () -> Unit) {
    // At large text sizes the button moves below the counts instead of breaking its label.
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = ShopSpacing.ExtraSmall),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(ShopSpacing.Small),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        // The padding is the least gap to the button: SpaceBetween has none of its own.
        Column(modifier = Modifier.padding(end = ShopSpacing.Small)) {
            Text(
                text = pluralStringResource(R.plurals.category_count, categoryCount, categoryCount),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.fieldText,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = pluralStringResource(R.plurals.products_total_count, productCount, productCount),
                style = MaterialTheme.typography.bodyCompact,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedButton(
            onClick = onAdd,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
            Text(
                text = stringResource(R.string.category_action_add),
                style = MaterialTheme.typography.fieldLabel,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
