package com.shopkeeper.ui.util

import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * How numbers look in a language. The owner chose (i18n.md): Bangla uses Bengali digits and lakh
 * grouping; every language takes its separators from the platform ('.' and ',' in English and
 * Bangla, the other way round in Spanish).
 */
internal data class NumberStyle(
    val zeroDigit: Char,
    val groupingSeparator: Char,
    val decimalSeparator: Char,
    val lakhGrouping: Boolean
)

private const val BENGALI_ZERO = '০'

internal fun numberStyleOf(locale: Locale): NumberStyle {
    val symbols = DecimalFormatSymbols.getInstance(locale)
    val bengali = locale.language == "bn"
    return NumberStyle(
        zeroDigit = if (bengali) BENGALI_ZERO else '0',
        groupingSeparator = symbols.groupingSeparator,
        decimalSeparator = symbols.decimalSeparator,
        lakhGrouping = bengali
    )
}
