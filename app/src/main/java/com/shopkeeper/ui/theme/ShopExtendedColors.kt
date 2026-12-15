package com.shopkeeper.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Color roles Material 3 has no slot for: success (in stock, profit, synced) and warning (low stock,
 * changes waiting to sync). Read them through [MaterialTheme.shopColors], never from the palette in
 * Color.kt, so they follow the theme's light or dark mode.
 *
 * `onSuccessContainer` and `onWarningContainer` are for text and icons on the matching container.
 * `inverseSuccess` and `inverseError` are for icons on `inverseSurface` (the snackbar), which is dark in
 * the light theme and light in the dark one, so they take the other theme's green and red.
 */
@Immutable
data class ShopExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val inverseSuccess: Color,
    val inverseError: Color
)

internal val LightShopColors = ShopExtendedColors(
    success = GreenSuccess,
    onSuccess = PureWhite,
    successContainer = GreenLight,
    onSuccessContainer = GreenSuccess,
    warning = AmberDeep,
    onWarning = PureWhite,
    warningContainer = AmberLight,
    onWarningContainer = AmberDarkest,
    inverseSuccess = GreenSuccessDark,
    inverseError = RedAlertDark
)

internal val DarkShopColors = ShopExtendedColors(
    success = GreenSuccessDark,
    onSuccess = Slate900,
    successContainer = GreenContainerDark,
    onSuccessContainer = GreenSuccessDark,
    warning = AmberWarningDark,
    onWarning = Slate900,
    warningContainer = AmberContainerDark,
    onWarningContainer = AmberWarningDark,
    inverseSuccess = GreenSuccess,
    inverseError = RedAlert
)

/** Provided by [ShopKeeperTheme]; the light values are only a fallback for code outside the theme. */
val LocalShopColors = staticCompositionLocalOf { LightShopColors }

/** The success and warning roles of the current [ShopKeeperTheme]. */
@Suppress("UnusedReceiverParameter") // Extension on MaterialTheme so call sites read like colorScheme.
val MaterialTheme.shopColors: ShopExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalShopColors.current
