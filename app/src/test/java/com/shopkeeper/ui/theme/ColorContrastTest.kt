package com.shopkeeper.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Every colour the app puts text on, and the text colour it pairs with it, reach WCAG AA's 4.5:1 in
 * both themes (P2-14), and the snackbar's icons 3:1. Covers the Material roles the app uses and
 * `MaterialTheme.shopColors`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ColorContrastTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `light theme text pairs reach 4_5 to 1`() = assertPairsReadable(darkTheme = false)

    @Test
    fun `dark theme text pairs reach 4_5 to 1`() = assertPairsReadable(darkTheme = true)

    private fun assertPairsReadable(darkTheme: Boolean) {
        lateinit var scheme: ColorScheme
        lateinit var shop: ShopExtendedColors
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = darkTheme) {
                scheme = MaterialTheme.colorScheme
                shop = MaterialTheme.shopColors
            }
        }
        composeTestRule.waitForIdle()

        val pairs = listOf(
            Triple("onPrimary on primary", scheme.onPrimary, scheme.primary),
            Triple("onPrimaryContainer on primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer),
            Triple("onSecondary on secondary", scheme.onSecondary, scheme.secondary),
            Triple(
                "onSecondaryContainer on secondaryContainer",
                scheme.onSecondaryContainer,
                scheme.secondaryContainer
            ),
            Triple("onTertiary on tertiary", scheme.onTertiary, scheme.tertiary),
            Triple("onTertiaryContainer on tertiaryContainer", scheme.onTertiaryContainer, scheme.tertiaryContainer),
            Triple("onError on error", scheme.onError, scheme.error),
            Triple("onErrorContainer on errorContainer", scheme.onErrorContainer, scheme.errorContainer),
            Triple("onSurface on surface", scheme.onSurface, scheme.surface),
            Triple("onSurfaceVariant on surface", scheme.onSurfaceVariant, scheme.surface),
            Triple("onSurfaceVariant on surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant),
            Triple("onBackground on background", scheme.onBackground, scheme.background),
            // Used as text on cards: links, selected names, totals, errors.
            Triple("primary on surface", scheme.primary, scheme.surface),
            Triple("primary on background", scheme.primary, scheme.background),
            // "+ More" chips, the low-stock threshold, the product card's price box.
            Triple("primary on surfaceVariant", scheme.primary, scheme.surfaceVariant),
            Triple("secondary on surfaceVariant", scheme.secondary, scheme.surfaceVariant),
            // Snackbars.
            Triple("inverseOnSurface on inverseSurface", scheme.inverseOnSurface, scheme.inverseSurface),
            Triple("secondary on surface", scheme.secondary, scheme.surface),
            Triple("error on surface", scheme.error, scheme.surface),
            Triple("onSuccess on success", shop.onSuccess, shop.success),
            Triple("onSuccessContainer on successContainer", shop.onSuccessContainer, shop.successContainer),
            Triple("onWarning on warning", shop.onWarning, shop.warning),
            Triple("onWarningContainer on warningContainer", shop.onWarningContainer, shop.warningContainer)
        )
        // Icons need 3:1 (WCAG 1.4.11): the snackbar's success and error icons on inverseSurface.
        val iconPairs = listOf(
            Triple("inverseSuccess on inverseSurface", shop.inverseSuccess, scheme.inverseSurface),
            Triple("inverseError on inverseSurface", shop.inverseError, scheme.inverseSurface),
            Triple("inverseOnSurface on inverseSurface", scheme.inverseOnSurface, scheme.inverseSurface)
        )
        val failing = pairs.below(MIN_TEXT_CONTRAST) + iconPairs.below(MIN_ICON_CONTRAST)

        assertTrue("Too little contrast (dark = $darkTheme):\n${failing.joinToString("\n")}", failing.isEmpty())
    }

    private fun List<Triple<String, Color, Color>>.below(minimum: Double): List<String> = this
        .map { (name, foreground, background) -> name to contrast(foreground, background) }
        .filter { (_, ratio) -> ratio < minimum }
        .map { (name, ratio) -> "$name: ${"%.2f".format(Locale.ROOT, ratio)}:1 (needs $minimum)" }

    private fun contrast(a: Color, b: Color): Double {
        val lighter = maxOf(a.luminance(), b.luminance())
        val darker = minOf(a.luminance(), b.luminance())
        return (lighter + 0.05) / (darker + 0.05)
    }

    private companion object {
        const val MIN_TEXT_CONTRAST = 4.5
        const val MIN_ICON_CONTRAST = 3.0
    }
}
