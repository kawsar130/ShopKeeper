package com.shopkeeper.ui.screens.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp

/**
 * Height actually available to a Compose [androidx.compose.ui.window.Dialog] window.
 *
 * Compose UI 1.6 measures dialog content against `Configuration.screenHeightDp`. For apps
 * targeting Android 15 (API 35) or later, that value includes the status and navigation
 * bars, while the dialog window itself still sits between them. A dialog taller than the
 * screen therefore overflows its window and its bottom (usually the action buttons) can
 * never be scrolled into view. Returns null where no cap is needed.
 */
@Composable
fun rememberDialogMaxHeight(): Dp? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return null
    val view = LocalView.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    return remember(view, density, configuration) {
        val windowManager = view.context.getSystemService(WindowManager::class.java)
            ?: return@remember null
        val metrics = windowManager.currentWindowMetrics
        val bars = metrics.windowInsets.getInsets(
            android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout()
        )
        with(density) { (metrics.bounds.height() - bars.top - bars.bottom).toDp() }
    }
}

/** Caps a dialog's root container to the height its window really has. See [rememberDialogMaxHeight]. */
@Composable
fun Modifier.dialogMaxHeight(): Modifier {
    val maxHeight = rememberDialogMaxHeight() ?: return this
    return this.heightIn(max = maxHeight)
}
