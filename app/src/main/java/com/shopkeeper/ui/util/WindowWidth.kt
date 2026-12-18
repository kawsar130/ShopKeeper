package com.shopkeeper.ui.util

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.window.core.layout.WindowSizeClass

/**
 * True when the window is at least medium width (600dp): an unfolded foldable, a tablet, a phone in
 * landscape or a large desktop window. The app then shows the navigation rail instead of the top
 * bar's shortcuts. Read from the Material window size class (`material3-adaptive`), never from the
 * configuration's screen width, which leaves out the system bars before Android 15.
 */
@Composable
fun isWideWindow(): Boolean {
    val sizeClass = currentWindowAdaptiveInfo().windowSizeClass
    return sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
}
