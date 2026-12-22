/**
 * Uplixa M3e (C) 2026
 * Licensed under GPL-3.0
 */

package com.uplixam3e.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Pebble's type, as a scale rather than a font.
 *
 * The face is OneGit Sans and it is set tight: headings are heavy with negative tracking, captions
 * are semibold rather than light, and numbers are the largest thing on any screen that has one.
 * Nothing is italic, nothing is thin, and nothing below 11sp is used for anything a reader has to
 * act on.
 *
 * The family is read from the Material theme instead of being named here, so the choice of face
 * still moves the whole app. Pebble fixes the *sizes and weights*, which is what makes two screens
 * built weeks apart look like one app; it does not insist on one drawing of the letters.
 *
 * Every style is a composable getter because of that family lookup. Use them as
 * `style = PebbleType.title` inside a composable, never hoisted into a `val`.
 */
object PebbleType {
    /** The face in force, from the theme's own body style. */
    val family: FontFamily?
        @Composable get() = MaterialTheme.typography.bodyLarge.fontFamily

    private fun t(
        size: Int,
        weight: FontWeight = FontWeight.Normal,
        tracking: Float = 0f,
        lineHeight: Int = size + 6,
        family: FontFamily? = null,
    ) = TextStyle(
        fontFamily = family,
        fontSize = size.sp,
        fontWeight = weight,
        letterSpacing = tracking.sp,
        lineHeight = lineHeight.sp,
    )

    /** The line above a page title: "12 hosts", "3 of 4 done". */
    val eyebrow: TextStyle
        @Composable get() = t(14, FontWeight.SemiBold, 0f, 18, family).copy(color = pebble.muted)

    /** A page's name. The largest fixed thing on a page. */
    val title: TextStyle
        @Composable get() = t(32, FontWeight.Bold, -0.7f, 36, family)

    /** A sheet's name, one step under a page's. */
    val sheetTitle: TextStyle
        @Composable get() = t(24, FontWeight.Bold, -0.4f, 28, family)

    /** The heading over a group of rows. */
    val section: TextStyle
        @Composable get() = t(15, FontWeight.SemiBold, 0.1f, 19, family)

    /** A row's name. */
    val row: TextStyle
        @Composable get() = t(16, FontWeight.SemiBold, -0.1f, 20, family)

    /** The line under a row's name, and every paragraph of body copy. */
    val body: TextStyle
        @Composable get() = t(14, FontWeight.Normal, 0f, 19, family)

    /** A footnote: where a number came from. */
    val caption: TextStyle
        @Composable get() = t(13, FontWeight.Normal, 0f, 18, family)

    /** A caption that is a label rather than a sentence. */
    val label: TextStyle
        @Composable get() = t(13, FontWeight.SemiBold, 0.2f, 17, family)

    /** Text inside a pill, chip or segment. */
    val pill: TextStyle
        @Composable get() = t(14, FontWeight.Bold, 0f, 18, family)

    /** The big number on a hero card. */
    val number: TextStyle
        @Composable get() = t(40, FontWeight.Bold, -1.2f, 44, family)

    /** The unit stuck to [number]'s shoulder, set smaller and on the baseline. */
    val unit: TextStyle
        @Composable get() = t(18, FontWeight.SemiBold, 0f, 22, family)

    /** A number in a stat tile, one step under [number]. */
    val stat: TextStyle
        @Composable get() = t(22, FontWeight.Bold, -0.4f, 26, family)

    /** A stat tile's name. */
    val statLabel: TextStyle
        @Composable get() = t(13, FontWeight.Medium, 0f, 17, family)

    /** A tab's name under the nav bar. */
    val tab: TextStyle
        @Composable get() = t(11, FontWeight.SemiBold, 0.1f, 14, family)
}
