package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.shopkeeper.ui.theme.ShopSpacing

/**
 * Text with an amount at its end: [end] sits to the right of [start] when it fits there on one line and
 * leaves room for the longest word of [start]; otherwise it goes on a line of its own below, still at the
 * end. For amounts that must never lose digits to an ellipsis: give it enough width, since an amount wider
 * than the whole layout still breaks in two. Needs a bounded width, which it fills, and no intrinsic
 * measuring by a parent.
 */
@Composable
internal fun EndOrBelow(
    start: @Composable () -> Unit,
    end: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Layout(
        content = {
            Box { start() }
            Box { end() }
        },
        modifier = modifier
    ) { (startPart, endPart), constraints ->
        val width = constraints.maxWidth
        val gap = ShopSpacing.Small.roundToPx()
        val room = width - gap - endPart.maxIntrinsicWidth(Constraints.Infinity)
        if (startPart.minIntrinsicWidth(Constraints.Infinity) <= room) {
            val e = endPart.measure(Constraints(maxWidth = width))
            val s = startPart.measure(Constraints(maxWidth = width - gap - e.width))
            val height = maxOf(s.height, e.height)
            layout(width, height) {
                s.placeRelative(0, Alignment.CenterVertically.align(s.height, height))
                e.placeRelative(width - e.width, Alignment.CenterVertically.align(e.height, height))
            }
        } else {
            val s = startPart.measure(Constraints(maxWidth = width))
            val e = endPart.measure(Constraints(maxWidth = width))
            val below = ShopSpacing.ExtraSmall.roundToPx()
            layout(width, s.height + below + e.height) {
                s.placeRelative(0, 0)
                e.placeRelative(width - e.width, s.height + below)
            }
        }
    }
}
