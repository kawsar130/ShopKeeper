package com.shopkeeper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.screens.components.IconBadge
import com.shopkeeper.ui.screens.components.ShopCard
import com.shopkeeper.ui.theme.ShopMotion
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.util.appLocale
import com.shopkeeper.ui.util.categoryLabel
import com.shopkeeper.ui.util.formatPrice
import com.shopkeeper.ui.util.formatProductCode
import com.shopkeeper.ui.viewmodel.CategoriesAction
import com.shopkeeper.ui.viewmodel.CategoryGroup

// A category's card on the Categories screen: its header (name, totals, rename, delete, expand)
// and its products. Split from CategoriesScreen.kt (P2-09).

/** One category: its name and totals, rename and delete, and its products when expanded. */
@Composable
internal fun CategoryCard(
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
                    text = categoryLabel(group.name),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.detail_pair,
                        pluralStringResource(R.plurals.category_item_count, count, count),
                        stringResource(R.string.buying_price_prefix, money(currencySymbol, group.buyingTotalMinor))
                    ),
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

        // "General" is built in, collects uncategorized products and is named in the app language, so it can
        // be neither renamed nor deleted.
        if (!group.isGeneral) {
            IconButton(
                onClick = { onAction(CategoriesAction.RenameClicked(group.name)) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(
                        R.string.category_action_rename_named,
                        categoryLabel(group.name)
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = { onAction(CategoriesAction.DeleteClicked(group.name)) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(
                        R.string.category_action_delete_named,
                        categoryLabel(group.name)
                    ),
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
                text = stringResource(
                    R.string.detail_pair,
                    formatProductCode(product.code),
                    stringResource(R.string.quantity_prefix, product.quantity)
                ),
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

/** A price with the shop's currency symbol, in the app language (`formatPrice`). */
@Composable
@ReadOnlyComposable
private fun money(currencySymbol: String, minor: Long): String = formatPrice(minor, currencySymbol, appLocale())
