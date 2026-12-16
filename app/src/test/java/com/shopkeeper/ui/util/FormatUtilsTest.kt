package com.shopkeeper.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatUtilsTest {

    private val english = java.util.Locale.ENGLISH
    private val bangla = java.util.Locale.forLanguageTag("bn")
    private val spanish = java.util.Locale.forLanguageTag("es")

    @Test
    fun `English amounts group in thousands and drop whole decimals`() {
        assertEquals("0", formatAmount(0L, english))
        assertEquals("50", formatAmount(5000L, english))
        assertEquals("1,500", formatAmount(150000L, english))
        assertEquals("1,000,000", formatAmount(100000000L, english))
        assertEquals("1,250.75", formatAmount(125075L, english))
        assertEquals("0.99", formatAmount(99L, english))
        assertEquals("-0.50", formatAmount(-50L, english))
    }

    @Test
    fun `Bangla amounts use Bengali digits and lakh grouping`() {
        assertEquals("০", formatAmount(0L, bangla))
        assertEquals("১,৫০০", formatAmount(150000L, bangla))
        assertEquals("১২,৩৪,৫৬৭", formatAmount(123456700L, bangla))
        assertEquals("১,০০,০০০.৫০", formatAmount(10000050L, bangla))
        assertEquals("-০.০৫", formatAmount(-5L, bangla))
    }

    @Test
    fun `Spanish amounts swap the separators`() {
        assertEquals("1.500", formatAmount(150000L, spanish))
        assertEquals("1.250,75", formatAmount(125075L, spanish))
        assertEquals("1.000.000", formatAmount(100000000L, spanish))
    }

    @Test
    fun `prices put the symbol first, with the sign before it`() {
        assertEquals("$1,500.50", formatPrice(150050L, "$", english))
        assertEquals("৳১,৫০০.৫০", formatPrice(150050L, "৳", bangla))
        assertEquals("€1.500,50", formatPrice(150050L, "€", spanish))
        assertEquals("-৳৪০", formatPrice(-4000L, "৳", bangla))
        assertEquals("+$70", formatPrice(7000L, "$", english, showPlus = true))
        assertEquals("$0", formatPrice(0L, "$", english, showPlus = true))
        assertEquals("-$1,250.50", formatPrice(-125050L, "$", english))
    }

    @Test
    fun `the extremes of Long format without garbling`() {
        assertEquals("92,233,720,368,547,758.07", formatAmount(Long.MAX_VALUE, english))
        assertEquals("-92,233,720,368,547,758.08", formatAmount(Long.MIN_VALUE, english))
        assertEquals("-$92,233,720,368,547,758.08", formatPrice(Long.MIN_VALUE, "$", english))
        assertEquals("-92233720368547758.08", formatInputNumber(Long.MIN_VALUE))
    }

    @Test
    fun `formatInputNumber Long minor units formats without commas`() {
        assertEquals("0", formatInputNumber(0L))
        assertEquals("1500", formatInputNumber(150000L))
        assertEquals("1500.50", formatInputNumber(150050L))
        assertEquals("1500.05", formatInputNumber(150005L))
        assertEquals("1000000", formatInputNumber(100000000L))
    }

    @Test
    fun `parseToMinorUnits parses valid numeric strings to exact cents`() {
        assertEquals(1250L, parseToMinorUnits("12.50"))
        assertEquals(1250L, parseToMinorUnits("12.5"))
        assertEquals(1250L, parseToMinorUnits("12,50"))
        assertEquals(1200L, parseToMinorUnits("12"))
        assertEquals(1205L, parseToMinorUnits("12.05"))
        assertEquals(0L, parseToMinorUnits("0"))
        assertEquals(0L, parseToMinorUnits("0.00"))
        assertEquals(100000000L, parseToMinorUnits("1000000"))
        assertEquals(1235L, parseToMinorUnits("12.345")) // HALF_UP rounding
    }

    @Test
    fun `parseToMinorUnits returns null on invalid or blank strings`() {
        assertNull(parseToMinorUnits(""))
        assertNull(parseToMinorUnits("   "))
        assertNull(parseToMinorUnits("abc"))
        assertNull(parseToMinorUnits("12..50"))
    }

    // U-18: "1,500" used to become 1.50 because every comma was read as a decimal point.

    @Test
    fun `a comma between thousands is grouping, not the decimal point (English, Bengali)`() {
        assertEquals(150000L, parseToMinorUnits("1,500"))
        assertEquals(150050L, parseToMinorUnits("1,500.50"))
        assertEquals(123456700L, parseToMinorUnits("1,234,567"))
        // Lakh grouping, as typed in Bangladesh and India.
        assertEquals(15000000L, parseToMinorUnits("1,50,000"))
        assertEquals(15000050L, parseToMinorUnits("1,50,000.50"))
        // A comma that cannot be thousands grouping is still a decimal comma.
        assertEquals(1250L, parseToMinorUnits("12,5"))
        assertEquals(50L, parseToMinorUnits("0,500"))
    }

    @Test
    fun `Spanish reads a dot between thousands as grouping and a comma as the decimal`() {
        assertEquals(150000L, parseToMinorUnits("1.500", decimalSeparator = ','))
        assertEquals(150050L, parseToMinorUnits("1.500,50", decimalSeparator = ','))
        assertEquals(1250L, parseToMinorUnits("12,5", decimalSeparator = ','))
        assertEquals(1234500L, parseToMinorUnits("12.345", decimalSeparator = ','))
        // The form pre-fills prices as "1500.50" in every language; that must read back unchanged.
        assertEquals(150050L, parseToMinorUnits(formatInputNumber(150050L), decimalSeparator = ','))
    }

    @Test
    fun `Bengali digits and spaces are accepted`() {
        assertEquals(1250L, parseToMinorUnits("১২.৫০"))
        assertEquals(150000L, parseToMinorUnits("১,৫০০"))
        assertEquals(150000L, parseToMinorUnits(" 1 500 "))
    }

    @Test
    fun `badly grouped numbers are rejected instead of guessed`() {
        assertNull(parseToMinorUnits("1,5,0"))
        assertNull(parseToMinorUnits("1,500,5"))
        assertNull(parseToMinorUnits("1.500.50,5", decimalSeparator = ','))
        assertNull(parseToMinorUnits("1,500.50.5"))
        assertNull(parseToMinorUnits("12a"))
    }

    @Test
    fun `the decimal separator follows the locale`() {
        assertEquals('.', decimalSeparatorOf(java.util.Locale.ENGLISH))
        assertEquals('.', decimalSeparatorOf(java.util.Locale.forLanguageTag("bn")))
        assertEquals(',', decimalSeparatorOf(java.util.Locale.forLanguageTag("es")))
    }

    @Test
    fun `formatProductCode prefixes non-prefixed codes with hash`() {
        assertEquals("#105", formatProductCode("105"))
        assertEquals("#A-99", formatProductCode("A-99"))
        assertEquals("#SKU_123", formatProductCode("SKU_123"))
    }

    @Test
    fun `formatProductCode does not double-prefix already prefixed codes`() {
        assertEquals("#105", formatProductCode("#105"))
        assertEquals("#A-99", formatProductCode("#A-99"))
    }

    @Test
    fun `formatProductCode trims whitespace and handles blanks`() {
        assertEquals("#105", formatProductCode("  105  "))
        assertEquals("#105", formatProductCode("  #105  "))
        assertEquals("", formatProductCode(""))
        assertEquals("", formatProductCode("   "))
    }
}
