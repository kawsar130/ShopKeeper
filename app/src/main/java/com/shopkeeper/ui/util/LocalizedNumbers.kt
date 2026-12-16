package com.shopkeeper.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Writes the Latin digits in [text] in [locale]'s digits; anything else is left as it is. */
fun localizeDigits(text: String, locale: Locale): String {
    val zero = numberStyleOf(locale).zeroDigit
    if (zero == '0') return text
    return buildString(text.length) {
        for (c in text) append(if (c in '0'..'9') zero + (c - '0') else c)
    }
}

/**
 * A percentage with one decimal, without the "%" (each language's string places it): English
 * "28.0", Bangla "২৮.০", Spanish "28,0". [showPlus] marks a positive one with "+". Rounds HALF_UP
 * through BigDecimal, so 12.25 is "12.3" in every language.
 */
fun formatPercent(value: Double, locale: Locale, showPlus: Boolean = false): String {
    // A ratio with a zero divisor never reaches here, but a screen must not crash on one.
    if (!value.isFinite()) return NOT_A_NUMBER
    val rounded = BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP)
    val sign = when {
        rounded.signum() < 0 -> "-"
        showPlus && rounded.signum() > 0 -> "+"
        else -> ""
    }
    val plain = rounded.abs().toPlainString().replace('.', numberStyleOf(locale).decimalSeparator)
    return localizeDigits(sign + plain, locale)
}

/** A moment as a medium date and a short time in [locale] ("Dec 16, 2026, 2:23 PM"), in its digits. */
fun formatDateTime(epochMillis: Long, locale: Locale): String {
    val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
    return localizeDigits(format.format(Date(epochMillis)), locale)
}

/** Shown for a percentage that is not a number. */
private const val NOT_A_NUMBER = "—"

/**
 * The language numbers and dates are written in: the app's language when it is one the app is
 * translated into (English, Bangla, Spanish), otherwise English, like the text around them. A phone
 * in French or Arabic with "System default" shows English text, so its numbers are English too.
 */
fun formattingLocaleOf(locale: Locale): Locale = if (locale.language in TRANSLATED_LANGUAGES) locale else Locale.ENGLISH

private val TRANSLATED_LANGUAGES = setOf("en", "bn", "es")

/** The app language for numbers and dates (see [formattingLocaleOf]). */
@Composable
@ReadOnlyComposable
fun appLocale(): Locale = formattingLocaleOf(LocalConfiguration.current.locales[0])
