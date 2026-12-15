package com.shopkeeper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.screens.components.IconBadge
import com.shopkeeper.ui.screens.components.ShopCard
import com.shopkeeper.ui.screens.components.ShopEmptyState
import com.shopkeeper.ui.screens.components.ShopSnackbarHost
import com.shopkeeper.ui.screens.components.ShopTopBar
import com.shopkeeper.ui.theme.ShopMotion
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.bodyCompact
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.theme.fieldText
import com.shopkeeper.ui.util.ObserveEffects
import com.shopkeeper.ui.util.formatMoney
import com.shopkeeper.ui.util.formatProductCode
import com.shopkeeper.ui.util.showUserMessage
import com.shopkeeper.ui.viewmodel.CategoriesAction
import com.shopkeeper.ui.viewmodel.CategoriesEffect
import com.shopkeeper.ui.viewmodel.CategoriesUiState
import com.shopkeeper.ui.viewmodel.CategoriesViewModel
import com.shopkeeper.ui.viewmodel.CategoryGroup
import kotlinx.coroutines.launch

/**
 * The Categories destination: owns the [CategoriesViewModel], shows its messages and hands the
 * product list's part to the caller (ADR-0007 part 1).
 *
 * @param onBack null where the tablet rail is the way back.
 * @param onShowOnProductList leave for the product list, filtered to a category and, when a
 *   product was tapped, searched for its code.
 * @param onCategoryRename a category was renamed: the product list's filter follows it.
 * @param onCategoryDelete a category was deleted: the product list's filter drops it.
 */
@Composable
fun CategoriesRoute(
    onBack: (() -> Unit)?,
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
        onBack = onBack,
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
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = { ShopTopBar(title = stringResource(R.string.categories_title), onBack = onBack) },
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = ShopSpacing.ExtraSmall),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = if (categoryCount == 1) {
                    stringResource(R.string.category_count_single)
                } else {
                    stringResource(R.string.category_count_plural, categoryCount)
                },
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

/** One category: its name and totals, rename and delete, and its products when expanded. */
@Composable
private fun CategoryCard(
    group: CategoryGroup,
    currencySymbol: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onAction: (CategoriesAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val count = group.products.size
    ShopCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CategoryCardHeader(
                group = group,
                currencySymbol = currencySymbol,
                isExpanded = isExpanded,
                onToggle = { if (count > 0) onToggle() },
                onAction = onAction
            )
            AnimatedVisibility(
                visible = isExpanded && count > 0,
                enter = ShopMotion.expandIn(),
                exit = ShopMotion.collapseOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    group.products.forEach { product ->
                        CategoryProductRow(
                            product = product,
                            currencySymbol = currencySymbol,
                            onClick = { onAction(CategoriesAction.ProductChosen(product)) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ShopSpacing.Medium, vertical = ShopSpacing.ExtraSmall),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { onAction(CategoriesAction.CategoryChosen(group.name)) }) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                            Text(
                                text = stringResource(R.string.category_view_in_products),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.fieldLabel,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryCardHeader(
    group: CategoryGroup,
    currencySymbol: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onAction: (CategoriesAction) -> Unit
) {
    val count = group.products.size
    val toggleModifier = if (count > 0) {
        val state = stringResource(
            if (isExpanded) R.string.category_state_expanded else R.string.category_state_collapsed
        )
        Modifier
            .clickable(
                onClickLabel = stringResource(
                    if (isExpanded) R.string.category_collapse_action else R.string.category_expand_action
                ),
                role = Role.Button,
                onClick = onToggle
            )
            .semantics { stateDescription = state }
    } else {
        Modifier.clickable(onClick = onToggle)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(toggleModifier)
            .padding(ShopSpacing.Large),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)
        ) {
            IconBadge(icon = Icons.Default.Category)

            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = group.name,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    // Joined with " • " as before; P2-10 makes these one translated string.
                    text = "${pluralStringResource(R.plurals.category_item_count, count, count)} • " +
                        stringResource(R.string.buying_price_prefix, money(currencySymbol, group.buyingTotalMinor)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        CategoryCardActions(
            group = group,
            currencySymbol = currencySymbol,
            isExpanded = isExpanded,
            onAction = onAction
        )
    }
}

/** The Selling total, rename and delete, and the expand arrow, at the end of a category's header. */
@Composable
private fun CategoryCardActions(
    group: CategoryGroup,
    currencySymbol: String,
    isExpanded: Boolean,
    onAction: (CategoriesAction) -> Unit
) {
    val count = group.products.size
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ShopSpacing.ExtraSmall),
        modifier = Modifier.padding(start = ShopSpacing.Small)
    ) {
        Box(
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(horizontal = ShopSpacing.Small, vertical = ShopSpacing.ExtraSmall)
        ) {
            Text(
                text = money(currencySymbol, group.sellingTotalMinor),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.fieldLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = { onAction(CategoriesAction.RenameClicked(group.name)) },
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.category_action_rename),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        // "General" collects uncategorized products, so it cannot be deleted.
        if (!group.isGeneral) {
            IconButton(
                onClick = { onAction(CategoriesAction.DeleteClicked(group.name)) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.category_action_delete),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (count > 0) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                // The header says whether it is open and what a tap does.
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = ShopSpacing.Hairline)
            )
        }
    }
}

@Composable
private fun CategoryProductRow(product: Product, currencySymbol: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = ShopSpacing.Large, vertical = ShopSpacing.Medium),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatProductCode(product.code)} • " +
                    stringResource(R.string.quantity_prefix, product.quantity),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(ShopSpacing.Small))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(R.string.selling_price_prefix, money(currencySymbol, product.salesPriceMinor)),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.buying_price_prefix, money(currencySymbol, product.purchasePriceMinor)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** A money amount with the shop's currency symbol, as the rest of this screen shows it. */
private fun money(currencySymbol: String, minor: Long): String = "$currencySymbol${formatMoney(minor)}"
