package com.shopkeeper.ui.util

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.shopkeeper.R
import com.shopkeeper.ui.viewmodel.CatalogRules
import com.shopkeeper.ui.viewmodel.ProductDraft
import java.util.Currency
import java.util.Locale

/*
 * Names shown for values the app stores as stable English keys: the units ("pcs", "kg" …), the
 * "All" filter and the "General" category, and currency codes. The stored value never changes;
 * only what the screen shows follows the app language. A unit or category the owner typed is
 * shown as typed.
 */

/** The units the product form offers as chips, in order. Each has a string in [unitLabelRes]. */
val BUILT_IN_UNITS: List<String> = listOf("pcs", "kg", "box", "pkt", "m", "ltr")

/** The string for a built-in unit key ("pcs", "kg", "box", "pkt", "m", "ltr"), or null for one the owner typed. */
@StringRes
internal fun unitLabelRes(unit: String): Int? = when (unit.lowercase(Locale.ROOT)) {
    "pcs" -> R.string.unit_pcs
    "kg" -> R.string.unit_kg
    "box" -> R.string.unit_box
    "pkt" -> R.string.unit_pkt
    "m" -> R.string.unit_m
    "ltr" -> R.string.unit_ltr
    else -> null
}

/** The string for the "All" filter or the "General" category, or null for a category the owner named. */
@StringRes
internal fun categoryLabelRes(category: String): Int? = when {
    category.equals(CatalogRules.ALL_CATEGORIES, ignoreCase = true) -> R.string.products_filter_all
    category.equals(ProductDraft.DEFAULT_CATEGORY, ignoreCase = true) -> R.string.category_default_general
    else -> null
}

/** A unit as the app language names it: "pcs" is "পিস" in Bangla. */
@Composable
@ReadOnlyComposable
fun unitLabel(unit: String): String = unitLabelRes(unit)?.let { stringResource(it) } ?: unit

/** A category as the app language names it: "General" is "সাধারণ" in Bangla. */
@Composable
@ReadOnlyComposable
fun categoryLabel(category: String): String = categoryLabelRes(category)?.let { stringResource(it) } ?: category

/**
 * The currency's name in [locale] ("Bangladeshi Taka", "বাংলাদেশী টাকা"), or null if the platform
 * has none.
 */
fun currencyDisplayName(code: String, locale: Locale): String? {
    val name = runCatching { Currency.getInstance(code).getDisplayName(locale) }.getOrNull()
    return name
        ?.takeIf { it.isNotBlank() && it != code }
        ?.replaceFirstChar { it.titlecase(locale) }
}

/**
 * The country or union that issues the currency, in [locale] ("Bangladesh", "European Union").
 * Null for a currency shared by several countries (its code starts with "X", such as XOF).
 */
fun currencyRegionName(code: String, locale: Locale): String? {
    if (code.length != CURRENCY_CODE_LENGTH || code.startsWith("X")) return null
    val region = code.take(2)
    return runCatching { Locale.Builder().setRegion(region).build().getDisplayCountry(locale) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() && it != region }
}

private const val CURRENCY_CODE_LENGTH = 3
