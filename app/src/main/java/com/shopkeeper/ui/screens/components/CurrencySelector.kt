package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.caption
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.theme.fieldText
import com.shopkeeper.ui.util.appLocale

/**
 * Reusable Currency Selector with 2-row wrapped popular chips (100% visible, no scrolling needed)
 * and a wide, high-contrast searchable all-currencies dialog with custom symbol input.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurrencySelector(
    selectedCurrency: String,
    onCurrencySelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPickerModal by remember { mutableStateOf(false) }

    val chips = remember(selectedCurrency) {
        if (selectedCurrency in POPULAR_CURRENCIES) {
            POPULAR_CURRENCIES
        } else {
            POPULAR_CURRENCIES + selectedCurrency
        }
    }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
    ) {
        chips.forEach { curr ->
            val isSelected = curr == selectedCurrency
            ShopFilterChip(
                label = curr,
                selected = isSelected,
                onClick = { onCurrencySelected(curr) }
            )
        }

        // "+ More..." chip - always visible on screen without scrolling
        ShopMoreChip(
            label = stringResource(R.string.currency_more_button),
            onClick = { showPickerModal = true }
        )
    }

    if (showPickerModal) {
        CurrencyPickerDialog(
            currentCurrency = selectedCurrency,
            onDismiss = { showPickerModal = false },
            onSelectCurrency = {
                onCurrencySelected(it)
                showPickerModal = false
            }
        )
    }
}

@Composable
fun CurrencyPickerDialog(
    currentCurrency: String,
    onDismiss: () -> Unit,
    onSelectCurrency: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var customSymbolInput by remember { mutableStateOf("") }

    val locale = appLocale()
    val rows = remember(locale) { currencyRows(locale) }
    val filteredCurrencies = remember(rows, searchQuery) { rows.matching(searchQuery, locale) }

    ShopFormDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.currency_picker_title),
        modifier = modifier.heightIn(max = 620.dp),
        subtitle = stringResource(R.string.currency_picker_subtitle),
        icon = Icons.Default.Payments,
        scrollable = false
    ) {
        Spacer(modifier = Modifier.height(ShopSpacing.Medium))

        // 1. Search Field
        SearchBarComponent(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholderText = stringResource(R.string.currency_search_placeholder),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(ShopSpacing.Medium))

        // 2. The matching currencies, or an offer to use what was typed as a custom symbol
        if (filteredCurrencies.isEmpty()) {
            ShopEmptyState(
                icon = Icons.Default.SearchOff,
                title = stringResource(R.string.currency_no_results, searchQuery),
                actionText = stringResource(R.string.currency_use_custom_symbol, searchQuery.trim()),
                onActionClick = { onSelectCurrency(searchQuery.trim()) },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
            ) {
                items(filteredCurrencies, key = { it.info.code }) { row ->
                    val curr = row.info
                    val isSelected = curr.symbol == currentCurrency || curr.code == currentCurrency
                    Surface(
                        selected = isSelected,
                        onClick = { onSelectCurrency(curr.symbol) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(fadeInSpec = null, fadeOutSpec = null)
                            .semantics { role = Role.RadioButton }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ShopSpacing.Medium, vertical = ShopSpacing.Medium),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = curr.symbol,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.fieldText,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.currency_name_with_code, row.name, curr.code),
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.fieldLabel,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (row.region != null) {
                                        Text(
                                            text = row.region,
                                            style = MaterialTheme.typography.caption,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(ShopSpacing.Medium))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(ShopSpacing.Medium))

        // 3. Custom Currency Input
        Text(
            text = stringResource(R.string.currency_custom_label),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(ShopSpacing.Small))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
        ) {
            ShopTextField(
                value = customSymbolInput,
                onValueChange = { customSymbolInput = it },
                modifier = Modifier.weight(1f),
                placeholder = stringResource(R.string.currency_custom_placeholder)
            )
            Button(
                onClick = {
                    val trimmed = customSymbolInput.trim()
                    if (trimmed.isNotEmpty()) {
                        onSelectCurrency(trimmed)
                    }
                },
                enabled = customSymbolInput.trim().isNotEmpty(),
                // As tall as the text field beside it.
                modifier = Modifier.heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Text(
                    text = stringResource(R.string.action_apply),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.fieldLabel
                )
            }
        }
    }
}
