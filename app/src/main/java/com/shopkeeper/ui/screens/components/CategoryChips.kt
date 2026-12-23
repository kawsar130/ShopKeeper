package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.util.categoryLabel
import kotlinx.collections.immutable.ImmutableList

@Composable
fun CategoryChips(
    categories: ImmutableList<String>,
    selectedCategory: String,
    onCategorySelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) return

    val listState = rememberLazyListState()

    LaunchedEffect(selectedCategory, categories) {
        val index = categories.indexOfFirst { it.equals(selectedCategory, ignoreCase = true) }
        if (index >= 0) {
            listState.animateScrollToItem(index)
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = ShopSpacing.Large),
        horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
    ) {
        items(categories, key = { it }) { category ->
            val isSelected = category.equals(selectedCategory, ignoreCase = true)
            ShopFilterChip(
                label = categoryLabel(category),
                selected = isSelected,
                onClick = { onCategorySelected(category) },
                modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
            )
        }
    }
}
