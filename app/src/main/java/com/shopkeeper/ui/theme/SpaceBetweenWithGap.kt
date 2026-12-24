package com.shopkeeper.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/**
 * `Arrangement.SpaceBetween` with a least gap of [ShopSpacing.Small], for a row whose parts sit at its two
 * ends. Plain `SpaceBetween` has no minimum, so parts that only just fit touch; with this one a `FlowRow`
 * wraps instead, and a `Row` gives its weighted part less room. A padding on the first part would also keep
 * the gap, but it would still take up room once that part has a line to itself.
 */
object SpaceBetweenWithGap : Arrangement.Horizontal {
    override val spacing: Dp = ShopSpacing.Small

    override fun Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        layoutDirection: LayoutDirection,
        outPositions: IntArray
    ) = with(Arrangement.SpaceBetween) { arrange(totalSize, sizes, layoutDirection, outPositions) }
}
