// Named Motion.kt, like Color.kt, Shape.kt and Type.kt beside it: theme files are named by concern.
@file:Suppress("ktlint:standard:filename")

package com.shopkeeper.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.unit.dp
import com.shopkeeper.ui.navigation.Destination
import kotlin.math.sign

/**
 * The app's motion, in one place: Material 3 durations and easing, the screen transitions and the
 * expand/collapse used inside screens. Compose scales every duration by the system animation
 * setting, so "Remove animations" in Accessibility turns all of it off.
 */
object ShopMotion {

    /** Short: the outgoing half of a fade, small icons. */
    const val SHORT_MILLIS = 90

    /** Medium: screen transitions and expanding sections. */
    const val MEDIUM_MILLIS = 300

    /** The incoming fade starts once the outgoing one is done, so two screens never blend. */
    const val FADE_IN_MILLIS = MEDIUM_MILLIS - SHORT_MILLIS

    /** Back gesture: the outgoing screen fades over the first 60%, the incoming from 20%. */
    private const val GESTURE_FADE_OUT_MILLIS = 180
    private const val GESTURE_FADE_IN_DELAY_MILLIS = 60

    /** Material 3 emphasized easing: quick start, gentle stop. */
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** How far a screen slides when going one level deeper or back (Material shared axis). */
    val SlideDistance = 30.dp

    /** How the app moves between two screens. */
    enum class Kind { Forward, Back, Fade }

    /**
     * Steps below the product list: Products 0, Categories and Settings 1 (sections of their own, so
     * moving among them fades), Staff 2. Sign-in and shop setup are a flow of their own, not a
     * level. The product form is a dialog over the list, which
     * the NavHost does not animate. A new screen gets its level here.
     */
    private fun depth(destination: Destination?): Int? = when (destination) {
        Destination.Products -> 0
        Destination.Categories, Destination.Settings -> 1
        Destination.Staff -> 2
        Destination.SignIn, Destination.ShopSetup, is Destination.ProductForm, null -> null
    }

    /**
     * Going one level deeper slides forward, coming back slides back. Everything else fades:
     * sign-in and shop setup, logout, and switching sections in the bottom bar or rail (where
     * Products, Categories and Settings sit side by side rather than one inside another).
     */
    fun kind(from: Destination?, to: Destination?): Kind {
        val fromDepth = depth(from)
        val toDepth = depth(to)
        return when {
            fromDepth == null || toDepth == null -> Kind.Fade
            fromDepth <= 1 && toDepth <= 1 -> Kind.Fade
            toDepth > fromDepth -> Kind.Forward
            toDepth < fromDepth -> Kind.Back
            else -> Kind.Fade
        }
    }

    /**
     * The incoming screen: slides in from the end (forward) or start (back), or fades in.
     * [gesture] is for the back gesture, which follows the finger: its fades overlap a little, so
     * a slow swipe never rests on the empty moment between the outgoing and incoming screen.
     */
    fun AnimatedContentTransitionScope<*>.screenEnter(
        kind: Kind,
        slidePx: Int,
        gesture: Boolean = false
    ): EnterTransition {
        val fade = if (gesture) {
            fadeIn(tween(MEDIUM_MILLIS - GESTURE_FADE_IN_DELAY_MILLIS, delayMillis = GESTURE_FADE_IN_DELAY_MILLIS))
        } else {
            fadeIn(tween(FADE_IN_MILLIS, delayMillis = SHORT_MILLIS))
        }
        return when (kind) {
            Kind.Fade -> fade

            else -> slideIntoContainer(
                towards = if (kind == Kind.Forward) SlideDirection.Start else SlideDirection.End,
                animationSpec = tween(MEDIUM_MILLIS, easing = Emphasized),
                initialOffset = { fullSlide -> fullSlide.sign * slidePx }
            ) + fade
        }
    }

    /** The outgoing screen: slides a little the same way while it fades out quickly. */
    fun AnimatedContentTransitionScope<*>.screenExit(
        kind: Kind,
        slidePx: Int,
        gesture: Boolean = false
    ): ExitTransition {
        val fade = fadeOut(tween(if (gesture) GESTURE_FADE_OUT_MILLIS else SHORT_MILLIS))
        return when (kind) {
            Kind.Fade -> fade

            else -> slideOutOfContainer(
                towards = if (kind == Kind.Forward) SlideDirection.Start else SlideDirection.End,
                animationSpec = tween(MEDIUM_MILLIS, easing = Emphasized),
                targetOffset = { fullSlide -> fullSlide.sign * slidePx }
            ) + fade
        }
    }

    /** A section opening inside a screen (search bar, form errors, alerts). */
    fun expandIn(): EnterTransition = expandVertically(tween(MEDIUM_MILLIS, easing = Emphasized)) +
        fadeIn(tween(FADE_IN_MILLIS, delayMillis = SHORT_MILLIS))

    /** A section closing inside a screen. */
    fun collapseOut(): ExitTransition = shrinkVertically(tween(MEDIUM_MILLIS, easing = Emphasized)) + fadeOut(tween(SHORT_MILLIS))

    /** A block growing or shrinking in place as rows come and go (the Staff list). */
    fun <T> sizeChange(): FiniteAnimationSpec<T> = tween(MEDIUM_MILLIS, easing = Emphasized)

    /** A small icon appearing (the search field's clear button). */
    fun iconIn(): EnterTransition = fadeIn(tween(SHORT_MILLIS * 2)) + scaleIn(tween(SHORT_MILLIS * 2), initialScale = 0.8f)

    /** A small icon disappearing. */
    fun iconOut(): ExitTransition = fadeOut(tween(SHORT_MILLIS)) + scaleOut(tween(SHORT_MILLIS), targetScale = 0.8f)
}
