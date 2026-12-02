package com.shopkeeper.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductCalculationTest {

    @Test
    fun `profit calculates unit profit in minor units`() {
        // Purchase: $100.00 (10000 minor), Sales: $135.00 (13500 minor)
        val product = Product(purchasePriceMinor = 10000L, salesPriceMinor = 13500L)
        assertEquals(3500L, product.profitMinor)

        // Loss: Purchase $200.00, Sales $180.00
        val lossProduct = Product(purchasePriceMinor = 20000L, salesPriceMinor = 18000L)
        assertEquals(-2000L, lossProduct.profitMinor)

        // Break-even
        val breakEvenProduct = Product(purchasePriceMinor = 5000L, salesPriceMinor = 5000L)
        assertEquals(0L, breakEvenProduct.profitMinor)
    }

    @Test
    fun `markupPercentage computes markup on purchase cost`() {
        // Normal product: Cost 200.00, Sales 250.00 -> Markup = (50 / 200) * 100 = 25.0%
        val normalProduct = Product(purchasePriceMinor = 20000L, salesPriceMinor = 25000L)
        assertEquals(25.0, normalProduct.markupPercentage, 0.001)

        // Zero cost product: Cost 0, Sales 50 -> 100% markup
        val zeroCostProduct = Product(purchasePriceMinor = 0L, salesPriceMinor = 5000L)
        assertEquals(100.0, zeroCostProduct.markupPercentage, 0.001)

        // Zero price and cost -> 0%
        val zeroPriceAndCost = Product(purchasePriceMinor = 0L, salesPriceMinor = 0L)
        assertEquals(0.0, zeroPriceAndCost.markupPercentage, 0.001)
    }

    @Test
    fun `profitMarginPercentage computes gross margin on sales price`() {
        // Cost 200.00, Sales 250.00 -> Profit = 50. Margin = (50 / 250) * 100 = 20.0%
        val normalProduct = Product(purchasePriceMinor = 20000L, salesPriceMinor = 25000L)
        assertEquals(20.0, normalProduct.profitMarginPercentage, 0.001)

        // Cost 100.00, Sales 125.00 -> Margin = (25 / 125) * 100 = 20.0%
        val retailProduct = Product(purchasePriceMinor = 10000L, salesPriceMinor = 12500L)
        assertEquals(20.0, retailProduct.profitMarginPercentage, 0.001)

        // Zero cost: Cost 0, Sales 50 -> (50 / 50) * 100 = 100.0%
        val zeroCostProduct = Product(purchasePriceMinor = 0L, salesPriceMinor = 5000L)
        assertEquals(100.0, zeroCostProduct.profitMarginPercentage, 0.001)

        // Zero sales price -> 0.0%
        val zeroSales = Product(purchasePriceMinor = 5000L, salesPriceMinor = 0L)
        assertEquals(0.0, zeroSales.profitMarginPercentage, 0.001)
    }

    @Test
    fun `isLowStock accurately evaluates stock boundaries with configurable threshold`() {
        // When lowStockThreshold is enabled (e.g. 5)
        assertFalse("0 stock is out of stock, not low stock", Product(quantity = 0, lowStockThreshold = 5).isLowStock)
        assertTrue("1 stock is low stock when threshold is 5", Product(quantity = 1, lowStockThreshold = 5).isLowStock)
        assertTrue("3 stock is low stock when threshold is 5", Product(quantity = 3, lowStockThreshold = 5).isLowStock)
        assertTrue("5 stock is low stock when threshold is 5", Product(quantity = 5, lowStockThreshold = 5).isLowStock)
        assertFalse("6 stock is normal stock when threshold is 5", Product(quantity = 6, lowStockThreshold = 5).isLowStock)
        assertFalse("Negative quantity is not low stock", Product(quantity = -1, lowStockThreshold = 5).isLowStock)

        // When lowStockThreshold is 0 (alerts explicitly disabled)
        assertFalse("Low stock alert disabled when threshold is 0", Product(quantity = 1, lowStockThreshold = 0).isLowStock)
        assertFalse("Low stock alert disabled when threshold is 0", Product(quantity = 3, lowStockThreshold = 0).isLowStock)
        assertFalse("Low stock alert disabled when threshold is 0", Product(quantity = 5, lowStockThreshold = 0).isLowStock)

        // Custom threshold (e.g. 10)
        assertTrue("8 stock is low stock when threshold is 10", Product(quantity = 8, lowStockThreshold = 10).isLowStock)
        assertFalse("11 stock is normal stock when threshold is 10", Product(quantity = 11, lowStockThreshold = 10).isLowStock)
    }

    @Test
    fun `totalPurchaseValue and totalSalesValue evaluate correctly with exact minor precision`() {
        val product = Product(purchasePriceMinor = 1550L, salesPriceMinor = 2025L, quantity = 10)
        assertEquals(15500L, product.totalPurchaseValueMinor)
        assertEquals(20250L, product.totalSalesValueMinor)

        val negativeStockProduct = Product(purchasePriceMinor = 1500L, salesPriceMinor = 2000L, quantity = -5)
        assertEquals(0L, negativeStockProduct.totalPurchaseValueMinor)
    }

    @Test
    fun `csv and legacy conversions are exact`() {
        assertEquals("12.30", MinorUnits.toPlainDecimal(1230L))
        assertEquals("-0.05", MinorUnits.toPlainDecimal(-5L))
        assertEquals("0.00", MinorUnits.toPlainDecimal(0L))
        assertEquals("1000000000.00", MinorUnits.toPlainDecimal(100_000_000_000L))

        assertEquals(1234L, MinorUnits.fromLegacyMajor(12.34))
        // Math.round(1.005 * 100.0) is 100: the double is 100.49999999999999.
        assertEquals(101L, MinorUnits.fromLegacyMajor(1.005))
        assertEquals(29L, MinorUnits.fromLegacyMajor(0.29))
        assertEquals(0L, MinorUnits.fromLegacyMajor(Double.NaN))

        assertEquals(12.3, MinorUnits.toLegacyMajor(1230L), 0.0)
        // A legacy value written and read back gives the same minor units.
        for (minor in listOf(0L, 1L, 29L, 101L, 1999L, 123_456_789L)) {
            assertEquals(minor, MinorUnits.fromLegacyMajor(MinorUnits.toLegacyMajor(minor)))
        }
    }
}
