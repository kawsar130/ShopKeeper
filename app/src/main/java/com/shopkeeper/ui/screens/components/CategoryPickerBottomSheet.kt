package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.theme.fieldText
import com.shopkeeper.ui.viewmodel.CatalogRules
import kotlinx.coroutines.delay

/**
 * Two-tier category selector optimized for fast mobile retail workflow:
 * - Tier 1: Top recent/popular chips + "More (N)..." button directly on the form.
 * - Tier 2: Searchable Modal Bottom Sheet with auto-focus search, item counts, and instant "+ Create New" capability.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryPickerBottomSheet(
    selectedCategory: String,
    availableCategories: List<String>,
    onCategorySelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    categoryItemCounts: Map<String, Int> = emptyMap(),
    onCategoryCreated: ((String) -> Unit)? = null
) {
    var isSheetOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var localCreatedCategories by remember { mutableStateOf(emptySet<String>()) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val searchFocusRequester = remember { FocusRequester() }

    // Filter out "All" or empty categories, sort alphabetically with "General" first
    val cleanCategories = remember(availableCategories, localCreatedCategories) {
        CatalogRules.managedCategories(availableCategories + localCreatedCategories)
    }

    // Top 5 quick chips (ensure current selected category is prominently shown and fills 2 balanced rows)
    val topCategories = remember(cleanCategories, selectedCategory) {
        CatalogRules.pickerTopChips(cleanCategories, selectedCategory)
    }

    val remainingCount = (cleanCategories.size - topCategories.size).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.category_picker_label),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.fieldLabel,
            modifier = Modifier.padding(bottom = ShopSpacing.Small)
        )

        // Tier 1: Horizontal Chips Row
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small),
            verticalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
        ) {
            topCategories.forEach { category ->
                val isSelected = category.equals(selectedCategory, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { onCategorySelected(category) },
                    label = {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.fieldLabel,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    shape = MaterialTheme.shapes.medium,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            // Dynamic Dual-State Trailing Chip: "More (N)..." if categories overflow, else "Add Category"
            FilterChip(
                selected = false,
                onClick = {
                    searchQuery = ""
                    isSheetOpen = true
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                label = {
                    Text(
                        text = if (remainingCount > 0) {
                            stringResource(R.string.category_more_button, remainingCount)
                        } else {
                            stringResource(R.string.category_add_new_chip)
                        },
                        style = MaterialTheme.typography.fieldLabel,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                shape = MaterialTheme.shapes.medium,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    labelColor = MaterialTheme.colorScheme.primary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = false,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )
        }
    }

    // Tier 2: Searchable Modal Bottom Sheet
    if (isSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { isSheetOpen = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            val filteredCategories = remember(cleanCategories, searchQuery) {
                if (searchQuery.isBlank()) {
                    cleanCategories
                } else {
                    cleanCategories.filter { it.contains(searchQuery.trim(), ignoreCase = true) }
                }
            }

            val isExactMatch = cleanCategories.any { it.equals(searchQuery.trim(), ignoreCase = true) }
            val showCreateNewOption = searchQuery.trim().isNotBlank() && !isExactMatch

            LaunchedEffect(Unit) {
                delay(150)
                try {
                    searchFocusRequester.requestFocus()
                } catch (_: Exception) {
                    // Ignored if window not ready
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ShopSpacing.LargePlus)
                    .navigationBarsPadding()
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.category_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { isSheetOpen = false }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(ShopSpacing.Medium))

                // Search Field with auto-focus
                SearchBarComponent(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholderText = stringResource(R.string.category_search_placeholder),
                    focusRequester = searchFocusRequester,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(ShopSpacing.Large))

                // Instant "+ Create New Category" Action
                if (showCreateNewOption) {
                    Card(
                        onClick = {
                            val newCat = searchQuery.trim()
                            localCreatedCategories = localCreatedCategories + newCat
                            onCategorySelected(newCat)
                            onCategoryCreated?.invoke(newCat)
                            isSheetOpen = false
                        },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = ShopSpacing.Medium)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                // 16dp keeps the card at least 48dp tall to tap.
                                .padding(horizontal = ShopSpacing.Large, vertical = ShopSpacing.Large),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(ShopSpacing.Small))
                            Text(
                                text = stringResource(R.string.category_create_new, searchQuery.trim()),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Category List with Item Counts
                if (filteredCategories.isEmpty() && !showCreateNewOption) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = ShopSpacing.Huge),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(ShopSpacing.Small))
                            Text(
                                text = stringResource(R.string.category_no_results),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.6f)
                    ) {
                        items(filteredCategories, key = { it }) { category ->
                            val isSelected = category.equals(selectedCategory, ignoreCase = true)
                            val count = categoryItemCounts[category]
                            Row(
                                modifier = Modifier
                                    .animateItem(fadeInSpec = null, fadeOutSpec = null)
                                    .fillMaxWidth()
                                    .clickable {
                                        onCategorySelected(category)
                                        isSheetOpen = false
                                    }
                                    .padding(vertical = ShopSpacing.Large, horizontal = ShopSpacing.Small),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Category,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(ShopSpacing.Medium))
                                    Text(
                                        text = category,
                                        style = MaterialTheme.typography.fieldText,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (count != null && count > 0) {
                                        Text(
                                            text = pluralStringResource(R.plurals.category_item_count, count, count),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(end = ShopSpacing.Small)
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = stringResource(R.string.category_selected),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(ShopSpacing.LargePlus))
            }
        }
    }
}

@Preview(name = "Category Quick Chips Row", widthDp = 360, showBackground = true)
@Composable
fun CategoryPickerRowPreview() {
    ShopKeeperTheme {
        CategoryPickerBottomSheet(
            selectedCategory = "Electrical",
            availableCategories = listOf("General", "Electrical", "Groceries", "Hardware", "Stationery"),
            onCategorySelected = {},
            categoryItemCounts = mapOf(
                "General" to 5,
                "Electrical" to 14,
                "Groceries" to 28,
                "Hardware" to 9
            )
        )
    }
}
