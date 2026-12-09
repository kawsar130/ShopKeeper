package com.shopkeeper.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The spacing scale for padding and gaps (`Arrangement.spacedBy`). Use these instead of raw dp
 * values so screens line up on one 4dp grid.
 */
object ShopSpacing {
    /** 4dp: between an icon and its label, inside dense rows. */
    val ExtraSmall = 4.dp

    /** 8dp: between related items, such as chips in a row. */
    val Small = 8.dp

    /** 12dp: between fields of a form, and inside compact cards. */
    val Medium = 12.dp

    /** 16dp: screen edges and card padding. */
    val Large = 16.dp

    /** 24dp: between sections, and dialog padding. */
    val ExtraLarge = 24.dp

    /** 32dp: around empty states and large headers. */
    val Huge = 32.dp
}
