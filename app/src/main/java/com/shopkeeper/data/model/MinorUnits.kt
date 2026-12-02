package com.shopkeeper.data.model

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Prices are Long minor units: 1/100 of the currency unit (cents, paisa). This object holds the
 * only conversions between minor units and decimal amounts outside the UI formatters, all exact
 * (BigDecimal), never through Double arithmetic.
 */
object MinorUnits {

    /** Plain decimal with exactly two places, e.g. 1230 -> "12.30" and -5 -> "-0.05" (CSV export). */
    fun toPlainDecimal(minor: Long): String = BigDecimal.valueOf(minor, 2).toPlainString()

    /**
     * Reads a legacy Firestore price field: app 1.0.0 stored prices as major-unit numbers (12.5).
     * Goes through the number's decimal form, so 1.005 becomes 101 minor units (Math.round of
     * 1.005 * 100.0 would give 100). Non-finite values read as 0.
     */
    fun fromLegacyMajor(major: Double): Long {
        if (!major.isFinite()) return 0L
        return BigDecimal.valueOf(major).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
    }

    /**
     * The legacy major-unit number still written next to the minor-unit fields, so app 1.0.0
     * installs can read prices. Only for that Firestore field, never for arithmetic.
     */
    fun toLegacyMajor(minor: Long): Double = BigDecimal.valueOf(minor, 2).toDouble()
}
