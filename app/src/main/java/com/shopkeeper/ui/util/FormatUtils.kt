package com.shopkeeper.ui.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * An amount of money for display, in [locale]'s digits and separators, with no currency symbol:
 * English "1,500.50", Bangla "১,৫০০.৫০" (lakh grouping: "১২,৩৪,৫৬৭"), Spanish "1.500,50". Whole
 * amounts drop the decimals ("1,500"); a negative amount starts with "-". Exact: Long minor units
 * only, never a floating-point number (rule 1). The owner's choices are in i18n.md.
 */
fun formatAmount(amountMinor: Long, locale: Locale): String {
    val style = numberStyleOf(locale)
    // Divide before taking the magnitude: abs(Long.MIN_VALUE) is still negative.
    val major = group(kotlin.math.abs(amountMinor / 100).toString(), style)
    val cents = kotlin.math.abs(amountMinor % 100)
    val body = if (cents == 0L) major else "$major${style.decimalSeparator}${cents.toString().padStart(2, '0')}"
    val sign = if (amountMinor < 0) "-" else ""
    return localizeDigits(sign + body, locale)
}

/**
 * A price with the shop's currency symbol, always before the amount and with no space, in every
 * language (the owner's choice): "$1,500.50", "৳১,৫০০.৫০", "€1.500,50". A negative price puts its
 * sign first ("-৳৪০"); [showPlus] does the same with "+" for a positive one, for profits.
 */
fun formatPrice(amountMinor: Long, currencySymbol: String, locale: Locale, showPlus: Boolean = false): String {
    val sign = when {
        amountMinor < 0 -> "-"
        showPlus && amountMinor > 0 -> "+"
        else -> ""
    }
    return sign + currencySymbol + formatAmount(amountMinor, locale).removePrefix("-")
}

/** Digits in the last group, and in every group outside Bangla's lakh grouping. */
private const val THOUSANDS_GROUP = 3

/** Digits in each group before the last in lakh grouping (12,34,567). */
private const val LAKH_GROUP = 2

/** Groups [digits] in threes ("1,234,567"), or in lakhs for Bangla ("12,34,567"). */
private fun group(digits: String, style: NumberStyle): String {
    if (digits.length <= THOUSANDS_GROUP) return digits
    val last = digits.takeLast(THOUSANDS_GROUP)
    val head = digits.dropLast(THOUSANDS_GROUP)
    val size = if (style.lakhGrouping) LAKH_GROUP else THOUSANDS_GROUP
    val groups = head.reversed().chunked(size).map { it.reversed() }.reversed()
    return (groups + last).joinToString(style.groupingSeparator.toString())
}

/**
 * Clean numeric formatter for input editing fields using exact Long minor units (no grouping, Latin
 * digits, '.' as the decimal point, which every language's parser accepts).
 * - 150000L -> "1500"
 * - 150050L -> "1500.50"
 */
fun formatInputNumber(amountMinor: Long): String {
    if (amountMinor == 0L) return "0"
    val major = kotlin.math.abs(amountMinor / 100)
    val cents = kotlin.math.abs(amountMinor % 100)
    val sign = if (amountMinor < 0) "-" else ""
    return if (cents == 0L) "$sign$major" else "$sign$major.${cents.toString().padStart(2, '0')}"
}

/** The decimal separator of [locale]: '.' for English and Bengali, ',' for Spanish. */
fun decimalSeparatorOf(locale: Locale): Char = DecimalFormatSymbols.getInstance(locale).decimalSeparator

/**
 * Reads a price the user typed into exact minor units (cents, poisha), or null if it is not a
 * number. Rounds HALF_UP to two decimals through BigDecimal, never through Double.
 *
 * Both '.' and ',' are accepted, as grouping or as the decimal point:
 * - With both present, the last one is the decimal point: "1,500.50" and "1.500,50" are 1500.50.
 * - A separator repeated, or one that splits off exactly three digits ("1,500", or "1.500" when
 *   [decimalSeparator] is ','), is thousands grouping. Lakh grouping ("1,50,000") is accepted too.
 * - Otherwise it is the decimal point: "12,5" and "12.5" are 12.50.
 * Badly grouped input such as "1,5,0" is rejected rather than guessed. Digits of any script
 * (Bengali "১২.৫০") and spaces are accepted.
 *
 * @param decimalSeparator the app language's decimal separator; see [decimalSeparatorOf].
 */
fun parseToMinorUnits(input: String, decimalSeparator: Char = '.'): Long? {
    val text = buildString {
        for (c in input) {
            when {
                c.isWhitespace() || c == ' ' || c == ' ' -> Unit
                Character.isDigit(c) -> append(Character.digit(c, 10))
                else -> append(c)
            }
        }
    }
    val sign = if (text.startsWith("-")) "-" else ""
    val body = text.removePrefix("-")
    if (body.isEmpty() || body.any { !it.isDigit() && it != '.' && it != ',' }) return null

    val plain = toPlainDecimal(body, decimalSeparator) ?: return null
    return try {
        BigDecimal(sign + plain).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
    } catch (e: NumberFormatException) {
        null
    } catch (e: ArithmeticException) {
        null
    }
}

/** [body] (digits, '.' and ',') as "1234.5", or null if its separators make no sense. */
private fun toPlainDecimal(body: String, decimalSeparator: Char): String? {
    val separators = body.filter { it == '.' || it == ',' }
    if (separators.isEmpty()) return body

    val decimalPoint: Char? = when {
        // Both kinds: the last one is the decimal point, the other is grouping.
        separators.toSet().size == 2 -> separators.last()

        // One kind, repeated: grouping only.
        separators.length > 1 -> null

        // One separator: grouping if it can only be thousands grouping, otherwise the decimal point.
        separators[0] != decimalSeparator && isGrouped(body, separators[0]) -> null

        else -> separators[0]
    }

    val integerPart = if (decimalPoint == null) body else body.substringBeforeLast(decimalPoint)
    val fraction = if (decimalPoint == null) "" else body.substringAfterLast(decimalPoint)
    if (fraction.any { !it.isDigit() }) return null

    val groupSeparator = integerPart.firstOrNull { !it.isDigit() }
    val digits = when {
        groupSeparator == null -> integerPart
        integerPart.any { !it.isDigit() && it != groupSeparator } -> return null
        isGrouped(integerPart, groupSeparator) -> integerPart.filter { it.isDigit() }
        else -> return null
    }
    if (digits.isEmpty() && fraction.isEmpty()) return null
    return if (fraction.isEmpty()) digits else "${digits.ifEmpty { "0" }}.$fraction"
}

/** True if [number] is thousands-grouped ("1,234,567") or lakh-grouped ("12,34,567") by [separator]. */
private fun isGrouped(number: String, separator: Char): Boolean {
    val s = Regex.escape(separator.toString())
    return Regex("""[1-9]\d{0,2}($s\d{3})+""").matches(number) ||
        Regex("""[1-9]\d?($s\d{2})+$s\d{3}""").matches(number)
}

/**
 * Canonical product code display formatter.
 * Ensures that product codes are consistently prefixed with '#' across all UI surfaces
 * (ProductCard, ProductListScreen, CategoriesScreen, DeleteDialog, etc.) without duplication.
 * Blank or empty strings are returned as empty.
 */
fun formatProductCode(code: String): String {
    val trimmed = code.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("#")) trimmed else "#$trimmed"
}
