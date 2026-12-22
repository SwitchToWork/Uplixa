package com.uplixam3e.ui.theme

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's spacing rhythm, in Pebble's numbers.
 *
 * A page is set on a 20dp gutter with 14dp between things and 20dp between groups, and its corners
 * are the system's three radii rather than a value per screen: a tile (18), a card (28). Every list
 * in the app reads these, so the rhythm is one decision rather than a value per screen.
 */
object Dimensions {
    val ListItemHeight: Dp = 64.dp
    val ListThumbnailSize: Dp = 48.dp

    val ThumbnailCornerRadius: Dp = 18.dp
    val CardCornerRadius: Dp = 22.dp

    val ContentPaddingHorizontal: Dp = 20.dp
    val ContentPaddingVertical: Dp = 16.dp
    val ItemSpacing: Dp = 14.dp
    val SectionSpacing: Dp = 20.dp
}

/**
 * Motion for moving between screens.
 *
 * The theme's motion scheme has no spec that fits: its spatial springs overshoot, and a page sliding
 * the full width of the window overshoots into a strip of the page beside it.
 */
object NavigationMotion {
    /** A page sliding in or out: critically damped, settling in about 250 ms. */
    val PageSlide: FiniteAnimationSpec<Float> =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = PAGE_SLIDE_STIFFNESS,
        )

    /** Material's fade-through between top-level destinations: the old one leaves in the first 30%. */
    val TabFadeOut: FiniteAnimationSpec<Float> = tween(TAB_FADE_OUT_MS, easing = FastOutLinearInEasing)

    /** The new destination of a fade-through, arriving over the remaining 70%. */
    val TabFadeIn: FiniteAnimationSpec<Float> =
        tween(TAB_FADE_TOTAL_MS - TAB_FADE_OUT_MS, delayMillis = TAB_FADE_OUT_MS, easing = LinearOutSlowInEasing)

    /** A page sliding in from the edge: the same spring as [PageSlide], measured in offsets. */
    val PageSlideOffset: FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset> =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = PAGE_SLIDE_STIFFNESS,
            visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1),
        )

    /** A control changing state: a switch filling, a chip choosing, a segment moving. */
    val Control: FiniteAnimationSpec<Float> = tween(CONTROL_MS)

    /** A sheet or dialog arriving. */
    val Sheet: FiniteAnimationSpec<Float> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)
}

/** How long a list waits before its next item pops in. */
const val POP_IN_STAGGER_MS = 70L

private const val PAGE_SLIDE_STIFFNESS = 500f
private const val TAB_FADE_TOTAL_MS = 300
private const val TAB_FADE_OUT_MS = 90
private const val CONTROL_MS = 200
