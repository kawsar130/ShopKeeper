package com.shopkeeper.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Every Material 3 color role is set in both schemes, so no component falls back to the library's
 * purple baseline (`color schemes set every role` in DesignSystemRulesTest checks this).
 *
 * `outlineVariant` is a step darker than `outline` here, against Material's usual order: `outline`
 * (Slate200) is the app's soft field and card border, and `outlineVariant` keeps the weight the
 * library's default gave unselected chip borders (`ShopFilterChip`, `ShopMoreChip`). Pick by look,
 * not by the role's name.
 */
private val LightColorScheme = lightColorScheme(
    primary = BluePrimary,
    onPrimary = PureWhite,
    primaryContainer = BlueLight,
    onPrimaryContainer = BluePrimary,
    secondary = GreenSuccess,
    onSecondary = PureWhite,
    secondaryContainer = GreenLight,
    onSecondaryContainer = GreenSuccess,
    error = RedAlert,
    onError = PureWhite,
    errorContainer = RedLight,
    onErrorContainer = RedAlert,
    background = Slate50,
    surface = PureWhite,
    onBackground = Slate900,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate700,
    outline = Slate200,
    outlineVariant = Slate300,
    tertiary = AmberDeep,
    onTertiary = PureWhite,
    tertiaryContainer = AmberLight,
    onTertiaryContainer = AmberDarkest,
    inverseSurface = Slate800,
    inverseOnSurface = Slate50,
    inversePrimary = BlueInverse,
    surfaceTint = Color.Transparent,
    surfaceDim = Slate100,
    surfaceBright = PureWhite,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = Slate50,
    surfaceContainer = Slate100,
    surfaceContainerHigh = Slate100,
    surfaceContainerHighest = Slate200,
    scrim = Color.Black,
    // The fixed roles are the same in both schemes (Material 3).
    primaryFixed = BlueLight,
    primaryFixedDim = BlueInverse,
    onPrimaryFixed = BlueDeep,
    onPrimaryFixedVariant = BluePrimary,
    secondaryFixed = GreenLight,
    secondaryFixedDim = GreenSuccessDark,
    onSecondaryFixed = GreenDeepest,
    onSecondaryFixedVariant = GreenContainerDark,
    tertiaryFixed = AmberLight,
    tertiaryFixedDim = AmberWarningDark,
    onTertiaryFixed = AmberContainerDark,
    onTertiaryFixedVariant = AmberDarkest
)

private val DarkColorScheme = darkColorScheme(
    primary = BlueSecondary,
    onPrimary = PureWhite,
    primaryContainer = BlueDeep,
    onPrimaryContainer = BlueLight,
    secondary = GreenSuccessDark,
    onSecondary = PureWhite,
    secondaryContainer = GreenContainerDark,
    onSecondaryContainer = GreenPale,
    error = RedAlertDark,
    onError = PureWhite,
    errorContainer = RedContainerDark,
    onErrorContainer = RedPale,
    background = Slate900,
    surface = Slate800,
    onBackground = Slate50,
    onSurface = Slate50,
    surfaceVariant = Slate700,
    onSurfaceVariant = Slate200,
    outline = Slate600,
    outlineVariant = Slate600,
    tertiary = AmberWarningDark,
    onTertiary = Slate900,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberLight,
    inverseSurface = Slate100,
    inverseOnSurface = Slate900,
    inversePrimary = BluePrimary,
    surfaceTint = Color.Transparent,
    surfaceDim = Slate950,
    surfaceBright = Slate700,
    surfaceContainerLowest = Slate950,
    surfaceContainerLow = Slate900,
    surfaceContainer = Slate700,
    surfaceContainerHigh = Slate700,
    surfaceContainerHighest = Slate700,
    scrim = Color.Black,
    // The fixed roles are the same in both schemes (Material 3).
    primaryFixed = BlueLight,
    primaryFixedDim = BlueInverse,
    onPrimaryFixed = BlueDeep,
    onPrimaryFixedVariant = BluePrimary,
    secondaryFixed = GreenLight,
    secondaryFixedDim = GreenSuccessDark,
    onSecondaryFixed = GreenDeepest,
    onSecondaryFixedVariant = GreenContainerDark,
    tertiaryFixed = AmberLight,
    tertiaryFixedDim = AmberWarningDark,
    onTertiaryFixed = AmberContainerDark,
    onTertiaryFixedVariant = AmberDarkest
)

@Composable
fun ShopKeeperTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)
            // The bars themselves are transparent through enableEdgeToEdge() (MainActivity); the
            // deprecated window.statusBarColor/navigationBarColor are not used.
            window.setBackgroundDrawable(ColorDrawable(colorScheme.background.toArgb()))
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalShopColors provides if (darkTheme) DarkShopColors else LightShopColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ShopShapes,
            content = content
        )
    }
}
