package com.shopkeeper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.screens.components.CategoryChips
import com.shopkeeper.ui.screens.components.SearchBarComponent
import com.shopkeeper.ui.screens.components.SyncStatusIndicator
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.theme.ShopMotion
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.util.isWideWindow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

// The product list's top bar: title, count, the sync badge (on phones), search and the category filter.
// Split from ProductListScreen.kt (P2-09).

@Composable
fun ProductTopBarContent(
    totalCount: Int,
    filteredCount: Int,
    isFiltered: Boolean,
    syncStatus: SyncStatus,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    categories: ImmutableList<String>,
    selectedCategory: String,
    onCategorySelected: (String) -> Unit,
    onRefreshSync: () -> Unit,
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

            // On a phone the bottom bar has the sections but no sync badge, so it sits here; the rail
            // on a wider window has its own.
            if (!isWideWindow()) {
                IconButton(onClick = onRefreshSync) {
                    SyncStatusIndicator(status = syncStatus)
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
            categories = persistentListOf(),
            selectedCategory = "All",
            onCategorySelected = {},
            onRefreshSync = {}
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
            categories = persistentListOf("All", "Groceries", "Electronics", "Clothing"),
            selectedCategory = "All",
            onCategorySelected = {},
            onRefreshSync = {}
        )
    }
}
