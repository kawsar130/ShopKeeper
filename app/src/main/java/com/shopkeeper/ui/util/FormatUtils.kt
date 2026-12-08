package com.shopkeeper.ui.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Standard monetary amount formatter for UI display using exact Long minor units.
 * Adds thousands comma separators:
 * - 150000L -> "1,500"
 * - 150050L -> "1,500.50"
 * - 150005L -> "1,500.05"
 * - 0L -> "0"
 * - -50L -> "-0.50"
 */
fun formatMoney(amountMinor: Long): String {
    if (amountMinor == 0L) return "0"
    val isNegative = amountMinor < 0
    val absMinor = kotlin.math.abs(amountMinor)
    val major = absMinor / 100
    val cents = absMinor % 100
    val sign = if (isNegative) "-" else ""
    val formattedMajor = String.format(Locale.US, "%,d", major)
    return if (cents == 0L) {
        "$sign$formattedMajor"
    } else {
        "$sign$formattedMajor.${String.format(Locale.US, "%02d", cents)}"
    }
}

/**
 * Clean numeric formatter for input editing fields using exact Long minor units (no commas).
 * - 150000L -> "1500"
 * - 150050L -> "1500.50"
 */
fun formatInputNumber(amountMinor: Long): String {
    if (amountMinor == 0L) return "0"
    val isNegative = amountMinor < 0
    val absMinor = kotlin.math.abs(amountMinor)
    val major = absMinor / 100
    val cents = absMinor % 100
    val sign = if (isNegative) "-" else ""
    return if (cents == 0L) {
        "$sign$major"
    } else {
        "$sign$major.${String.format(Locale.US, "%02d", cents)}"
    }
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
