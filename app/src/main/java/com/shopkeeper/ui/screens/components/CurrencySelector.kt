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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.bodyCompact
import com.shopkeeper.ui.theme.caption
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.theme.fieldText

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val name: String,
    val country: String = ""
)

val POPULAR_CURRENCIES = listOf("$", "৳", "₹", "€", "£", "AED", "SAR")

val ALL_WORLD_CURRENCIES = listOf(
    // Americas
    CurrencyInfo("USD", "$", "US Dollar", "United States"),
    CurrencyInfo("CAD", "C$", "Canadian Dollar", "Canada"),
    CurrencyInfo("MXN", "Mex$", "Mexican Peso", "Mexico"),
    CurrencyInfo("BRL", "R$", "Brazilian Real", "Brazil"),
    CurrencyInfo("ARS", "$", "Argentine Peso", "Argentina"),
    CurrencyInfo("COP", "$", "Colombian Peso", "Colombia"),
    CurrencyInfo("PEN", "S/.", "Peruvian Sol", "Peru"),
    CurrencyInfo("CLP", "$", "Chilean Peso", "Chile"),

    // South Asia
    CurrencyInfo("BDT", "৳", "Bangladeshi Taka", "Bangladesh"),
    CurrencyInfo("INR", "₹", "Indian Rupee", "India"),
    CurrencyInfo("PKR", "₨", "Pakistani Rupee", "Pakistan"),
    CurrencyInfo("LKR", "රු", "Sri Lankan Rupee", "Sri Lanka"),
    CurrencyInfo("NPR", "रू", "Nepalese Rupee", "Nepal"),

    // Middle East
    CurrencyInfo("AED", "AED", "UAE Dirham", "United Arab Emirates Dubai"),
    CurrencyInfo("SAR", "SAR", "Saudi Riyal", "Saudi Arabia"),
    CurrencyInfo("QAR", "QAR", "Qatari Riyal", "Qatar"),
    CurrencyInfo("KWD", "KD", "Kuwaiti Dinar", "Kuwait"),
    CurrencyInfo("OMR", "OMR", "Omani Rial", "Oman"),
    CurrencyInfo("BHD", "BD", "Bahraini Dinar", "Bahrain"),
    CurrencyInfo("JOD", "JD", "Jordanian Dinar", "Jordan"),
    CurrencyInfo("IQD", "IQD", "Iraqi Dinar", "Iraq"),
    CurrencyInfo("ILS", "₪", "Israeli Shekel", "Israel"),

    // Europe
    CurrencyInfo("EUR", "€", "Euro", "European Union Germany France Italy Spain"),
    CurrencyInfo("GBP", "£", "British Pound", "United Kingdom UK London"),
    CurrencyInfo("CHF", "CHF", "Swiss Franc", "Switzerland"),
    CurrencyInfo("PLN", "zł", "Polish Zloty", "Poland"),
    CurrencyInfo("SEK", "kr", "Swedish Krona", "Sweden"),
    CurrencyInfo("NOK", "kr", "Norwegian Krone", "Norway"),
    CurrencyInfo("DKK", "kr", "Danish Krone", "Denmark"),
    CurrencyInfo("TRY", "₺", "Turkish Lira", "Turkey"),
    CurrencyInfo("RUB", "₽", "Russian Ruble", "Russia"),
    CurrencyInfo("HUF", "Ft", "Hungarian Forint", "Hungary"),
    CurrencyInfo("CZK", "Kč", "Czech Koruna", "Czech Republic"),
    CurrencyInfo("RON", "lei", "Romanian Leu", "Romania"),

    // Southeast & East Asia
    CurrencyInfo("SGD", "S$", "Singapore Dollar", "Singapore"),
    CurrencyInfo("MYR", "RM", "Malaysian Ringgit", "Malaysia"),
    CurrencyInfo("IDR", "Rp", "Indonesian Rupiah", "Indonesia"),
    CurrencyInfo("PHP", "₱", "Philippine Peso", "Philippines"),
    CurrencyInfo("THB", "฿", "Thai Baht", "Thailand"),
    CurrencyInfo("VND", "₫", "Vietnamese Dong", "Vietnam"),
    CurrencyInfo("JPY", "¥", "Japanese Yen", "Japan"),
    CurrencyInfo("CNY", "¥", "Chinese Yuan", "China"),
    CurrencyInfo("KRW", "₩", "South Korean Won", "South Korea"),
    CurrencyInfo("HKD", "HK$", "Hong Kong Dollar", "Hong Kong"),
    CurrencyInfo("TWD", "NT$", "New Taiwan Dollar", "Taiwan"),

    // Africa
    CurrencyInfo("NGN", "₦", "Nigerian Naira", "Nigeria"),
    CurrencyInfo("KES", "KSh", "Kenyan Shilling", "Kenya"),
    CurrencyInfo("GHS", "GH₵", "Ghanaian Cedi", "Ghana"),
    CurrencyInfo("ZAR", "R", "South African Rand", "South Africa"),
    CurrencyInfo("EGP", "E£", "Egyptian Pound", "Egypt"),
    CurrencyInfo("MAD", "MAD", "Moroccan Dirham", "Morocco"),
    CurrencyInfo("TZS", "TSh", "Tanzanian Shilling", "Tanzania"),
    CurrencyInfo("UGX", "USh", "Ugandan Shilling", "Uganda"),
    CurrencyInfo("ETB", "Br", "Ethiopian Birr", "Ethiopia"),
    CurrencyInfo("XOF", "CFA", "West African CFA Franc", "Ivory Coast Senegal"),
    CurrencyInfo("XAF", "FCFA", "Central African CFA Franc", "Cameroon"),

    // Oceania
    CurrencyInfo("AUD", "A$", "Australian Dollar", "Australia"),
    CurrencyInfo("NZD", "NZ$", "New Zealand Dollar", "New Zealand")
)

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
            FilterChip(
                selected = isSelected,
                onClick = { onCurrencySelected(curr) },
                label = { Text(curr, fontWeight = FontWeight.Bold) },
                shape = MaterialTheme.shapes.medium,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }

        // "+ More..." chip - always visible on screen without scrolling
        FilterChip(
            selected = false,
            onClick = { showPickerModal = true },
            label = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ShopSpacing.ExtraSmall)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(stringResource(R.string.currency_more_button), fontWeight = FontWeight.SemiBold)
                }
            },
            shape = MaterialTheme.shapes.medium,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

    val filteredCurrencies = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            ALL_WORLD_CURRENCIES
        } else {
            val q = searchQuery.trim().lowercase()
            ALL_WORLD_CURRENCIES.filter {
                it.code.lowercase().contains(q) ||
                    it.symbol.lowercase().contains(q) ||
                    it.name.lowercase().contains(q) ||
                    it.country.lowercase().contains(q)
            }
        }
    }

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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = ShopSpacing.LargePlus),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.currency_no_results, searchQuery),
                    style = MaterialTheme.typography.bodyCompact,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(ShopSpacing.Medium))
                Button(
                    onClick = { onSelectCurrency(searchQuery.trim()) },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.currency_use_custom_symbol, searchQuery.trim()),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.fieldLabel
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
            ) {
                items(filteredCurrencies, key = { it.code }) { curr ->
                    val isSelected = curr.symbol == currentCurrency || curr.code == currentCurrency
                    Surface(
                        onClick = { onSelectCurrency(curr.symbol) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(fadeInSpec = null, fadeOutSpec = null)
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
                                        text = "${curr.name} (${curr.code})",
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.fieldLabel,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (curr.country.isNotEmpty()) {
                                        Text(
                                            text = curr.country,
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
