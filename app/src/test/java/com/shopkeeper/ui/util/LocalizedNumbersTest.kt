package com.shopkeeper.ui.util

import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalizedNumbersTest {

    private val english = Locale.ENGLISH
    private val bangla = Locale.forLanguageTag("bn")
    private val spanish = Locale.forLanguageTag("es")

    @Test
    fun `percentages have one decimal in each language`() {
        assertEquals("28.0", formatPercent(28.0, english))
        assertEquals("২৮.০", formatPercent(28.0, bangla))
        assertEquals("28,0", formatPercent(28.0, spanish))
        assertEquals("33.3", formatPercent(100.0 / 3, english))
    }

    @Test
    fun `percentages round half up and carry their sign`() {
        assertEquals("12.3", formatPercent(12.25, english))
        assertEquals("+28.0", formatPercent(28.0, english, showPlus = true))
        assertEquals("-25.0", formatPercent(-25.0, english, showPlus = true))
        assertEquals("0.0", formatPercent(0.0, english, showPlus = true))
        assertEquals("-২৫.০", formatPercent(-25.0, bangla))
    }

    @Test
    fun `a percentage that is not a number shows a dash instead of crashing`() {
        assertEquals("—", formatPercent(Double.NaN, english))
        assertEquals("—", formatPercent(Double.POSITIVE_INFINITY, bangla))
    }

    @Test
    fun `numbers follow the app's languages, and English for any other`() {
        assertEquals(bangla, formattingLocaleOf(bangla))
        assertEquals(spanish, formattingLocaleOf(spanish))
        assertEquals(Locale.forLanguageTag("en-IN"), formattingLocaleOf(Locale.forLanguageTag("en-IN")))
        assertEquals(Locale.ENGLISH, formattingLocaleOf(Locale.FRENCH))
        assertEquals(Locale.ENGLISH, formattingLocaleOf(Locale.forLanguageTag("ar")))
    }

    @Test
    fun `only Bangla changes the digits, and only the Latin ones`() {
        assertEquals("৳১২ (৩৪)", localizeDigits("৳12 (34)", bangla))
        assertEquals("৫", localizeDigits("৫", bangla))
        assertEquals("12", localizeDigits("12", spanish))
    }

    @Test
    fun `dates follow the language and its digits`() {
        val zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        try {
            val moment = 1_765_000_000_000L // 2025-12-06 05:46 UTC
            val inEnglish = formatDateTime(moment, english)
            assertTrue(inEnglish, inEnglish.contains("Dec") && inEnglish.contains("2025"))
            val inBangla = formatDateTime(moment, bangla)
            assertTrue(inBangla, inBangla.contains("২০২৫"))
            assertFalse(inBangla, inBangla.any { it in '0'..'9' })
            assertTrue(formatDateTime(moment, spanish).contains("2025"))
        } finally {
            TimeZone.setDefault(zone)
        }
    }
}
