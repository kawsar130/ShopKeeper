package com.shopkeeper.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun `formatMoney Long minor units formats whole numbers with thousands separator`() {
        assertEquals("0", formatMoney(0L))
        assertEquals("50", formatMoney(5000L))
        assertEquals("1,000", formatMoney(100000L))
        assertEquals("1,500", formatMoney(150000L))
        assertEquals("1,000,000", formatMoney(100000000L))
    }

    @Test
    fun `formatMoney Long minor units formats decimals with two places`() {
        assertEquals("12.50", formatMoney(1250L))
        assertEquals("1,250.75", formatMoney(125075L))
        assertEquals("0.99", formatMoney(99L))
        assertEquals("0.05", formatMoney(5L))
        assertEquals("-1,250.50", formatMoney(-125050L))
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
