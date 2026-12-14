package com.shopkeeper.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The spacing scale for padding, gaps (`Arrangement.spacedBy`) and `Spacer`s. Use these instead of raw
 * dp values so screens line up on one 4dp grid; new code uses no raw dp for spacing.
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

    /**
     * 20dp: inside form dialogs and sheets, around the sign-in and setup cards, and above the
     * buttons of a dialog, an empty state or the sign-in card.
     */
    val LargePlus = 20.dp

    /** 24dp: between sections, and dialog padding. */
    val ExtraLarge = 24.dp

    /** 32dp: around empty states and large headers. */
    val Huge = 32.dp

    // Fixed spaces with one job each, not steps of the scale.

    /** 2dp: between two lines of one item, or to nudge an icon. */
    val Hairline = 2.dp

    /** 48dp: around a loading spinner that stands in for a form's content. */
    val LoadingInset = 48.dp

    /** 80dp: below a list, so the floating action button never covers its last item. */
    val FabClearance = 80.dp
}
