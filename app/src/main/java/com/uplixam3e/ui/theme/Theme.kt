@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.uplixam3e.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.platform.LocalContext
import android.os.Build
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.uplixam3e.R

/** Light, dark, or true black for OLED screens, or whatever the phone is doing. */
enum class ThemeMode(
    val key: String,
    val label: String,
    val blurb: String,
) {
    SYSTEM("system", "System", "Follow the phone's own light and dark setting."),
    LIGHT("light", "Light", "Always the light room."),
    DARK("dark", "Dark", "Always the dark room."),
    OLED("oled", "Black", "The dark room, with the page at #000000 — for OLED screens."),
    ;

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/**
 * One accent the user can put on any palette.
 *
 * [hex] is null for the first entry, which means "the palette's own accent" — the default, and the
 * only way to get Sage's green back after choosing a blue.
 */
data class AccentOption(
    val key: String,
    val label: String,
    val hex: String?,
)

object Accents {
    val all: List<AccentOption> =
        listOf(
            AccentOption("palette", "Palette", null),
            AccentOption("lime", "Lime", "#7FB53B"),
            AccentOption("teal", "Teal", "#2F8F86"),
            AccentOption("blue", "Blue", "#3C6FD1"),
            AccentOption("violet", "Violet", "#7A5AF8"),
            AccentOption("rose", "Rose", "#D4526E"),
            AccentOption("amber", "Amber", "#D08A2C"),
            AccentOption("slate", "Slate", "#5B6B7A"),
        )

    fun fromKey(key: String?): AccentOption = all.firstOrNull { it.key == key } ?: all.first()

    fun hex(key: String?): String? = fromKey(key).hex
}

/** The face: OneGit Sans, bundled, so the app draws the same words on every phone. */
val UplixaFontFamily: FontFamily =
    FontFamily(
        listOf(400, 500, 600, 700, 800).map { weight ->
            Font(R.font.onegit_sans, FontWeight(weight))
        },
    )

/** Pebble's three radii, and nothing else. */
@Composable
fun pebbleShapes(): Shapes =
    remember {
        Shapes(
            extraSmall = RoundedCornerShape(14.dp),
            small = RoundedCornerShape(18.dp),
            medium = RoundedCornerShape(22.dp),
            large = RoundedCornerShape(28.dp),
            extraLarge = RoundedCornerShape(32.dp),
        )
    }

/**
 * Pebble's type scale, mapped onto Material's.
 *
 * Only the roles that Material draws with before a screen styles them are set: anything a Pebble
 * screen sets itself comes from [PebbleType]. The family is what matters here — it is the one
 * MaterialTheme.typography.bodyLarge.fontFamily lookup PebbleType reads.
 */
@Composable
private fun pebbleTypography(): Typography =
    remember {
        val base = Typography()
        base.copy(
            bodyLarge = TextStyle(fontFamily = UplixaFontFamily, fontSize = 15.sp, lineHeight = 21.sp),
            bodyMedium = TextStyle(fontFamily = UplixaFontFamily, fontSize = 14.sp, lineHeight = 19.sp),
            bodySmall = TextStyle(fontFamily = UplixaFontFamily, fontSize = 13.sp, lineHeight = 18.sp),
            titleLarge = TextStyle(
                fontFamily = UplixaFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 26.sp,
            ),
            titleMedium = TextStyle(
                fontFamily = UplixaFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp,
            ),
            titleSmall = TextStyle(
                fontFamily = UplixaFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 18.sp,
            ),
            labelLarge = TextStyle(
                fontFamily = UplixaFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 18.sp,
            ),
            labelMedium = TextStyle(
                fontFamily = UplixaFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp,
            ),
            headlineSmall = TextStyle(
                fontFamily = UplixaFontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 28.sp,
            ),
        )
    }

/**
 * A Pebble palette stated in Material's vocabulary, so every stock control agrees with the room.
 *
 * Not a composable: it reads nothing from the composition, and the theme has to be able to build it
 * inside a `remember` so a palette change does not allocate a scheme every frame.
 */
private fun schemeOf(pal: PebblePal): ColorScheme {
    val base = if (pal.dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = pal.accent,
        onPrimary = pal.onAccent,
        primaryContainer = pal.soft,
        onPrimaryContainer = pal.accentDeep,
        secondary = pal.accentDeep,
        onSecondary = pal.onAccent,
        secondaryContainer = pal.soft,
        onSecondaryContainer = pal.ink,
        tertiary = pal.ok,
        onTertiary = pal.onAccent,
        background = pal.bg,
        onBackground = pal.ink,
        surface = pal.card,
        onSurface = pal.ink,
        surfaceVariant = pal.panel,
        onSurfaceVariant = pal.muted,
        surfaceContainer = pal.card,
        surfaceContainerHigh = pal.panel,
        surfaceContainerHighest = pal.panel,
        surfaceContainerLow = pal.bg,
        surfaceContainerLowest = pal.bg,
        outline = pal.hair,
        outlineVariant = pal.hair,
        error = pal.danger,
        onError = pal.onAccent,
        scrim = pal.ink,
    )
}

/**
 * Keeps the window in step with the room.
 *
 * Three things have to follow the palette or the app looks broken at its edges: the status and
 * navigation bar icons (dark icons on a light page, light icons on a dark one), and the window
 * background behind the Compose tree — a light window showing for one frame before a dark page is
 * exactly the white flash a dark theme is supposed to avoid.
 */
@Composable
private fun SystemBars(
    pal: PebblePal,
    paintWindowBackground: Boolean = true,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val window = (context as? Activity)?.window
    SideEffect {
        if (window == null || view.isInEditMode) return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !pal.dark
        controller.isAppearanceLightNavigationBars = !pal.dark
        // A translucent window (the share panel) draws the app underneath it: painting the palette
        // here would fill that window solid and hide it. Every other window wants the colour, so a
        // cold start does not flash white before Compose draws.
        if (paintWindowBackground) {
            runCatching { window.setBackgroundDrawable(ColorDrawable(pal.bg.toArgb())) }
        } else {
            runCatching { window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT)) }
        }
    }
}

/**
 * The wallpaper's own palette, on Android 12 and up.
 *
 * Android derives a full colour scheme from the wallpaper and hands it over as a [ColorScheme]. The
 * mapping below is the only work: Pebble has nine roles and Material has about thirty, so each one
 * picks the nearest surface — the page from the background, cards from the surface, the inset panels
 * from the containers, and the accent from `primary`.
 *
 * Status colours stay semantic: a success is still green even if the wallpaper is red.
 */
@Composable
private fun dynamicPalette(
    dark: Boolean,
    pitchBlack: Boolean,
): PebblePal? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context = LocalContext.current
    val scheme =
        if (dark) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
    val background = if (pitchBlack) Color.Black else scheme.background
    val surface = if (pitchBlack) scheme.surface.copy(alpha = 1f).let { lerp(it, Color.Black, 0.55f) } else scheme.surface
    return PebblePal(
        dark = dark,
        bg = background,
        bgTop = lerp(background, surface, 0.35f),
        card = surface,
        panel = lerp(scheme.surfaceContainerHigh, background, 0.25f),
        ink = scheme.onSurface,
        muted = scheme.onSurfaceVariant,
        hair = scheme.outlineVariant,
        chip = scheme.surfaceContainerHigh,
        seg = scheme.surfaceVariant,
        accent = scheme.primary,
        accentDeep = if (dark) lerp(scheme.primary, Color.White, 0.25f) else lerp(scheme.primary, Color.Black, 0.2f),
        onAccent = scheme.onPrimary,
        soft = if (dark) lerp(surface, scheme.primary, 0.22f) else lerp(surface, scheme.primary, 0.12f),
        ok = if (dark) Color(0xFFA6D677) else Color(0xFF4C7A2B),
        warn = if (dark) Color(0xFFEFC670) else Color(0xFFC08A1E),
        danger = scheme.error,
    )
}

/**
 * The theme the whole app draws in.
 *
 * [palette] is the room, [mode] decides which of its three variants is used, and [accentKey] tints
 * that variant's accent without leaving the room.
 */
@Composable
fun UplixaTheme(
    palette: PaletteId = PaletteId.SAGE,
    mode: ThemeMode = ThemeMode.SYSTEM,
    accentKey: String? = "palette",
    /** False for a window that must stay see-through, such as the share panel. */
    paintWindowBackground: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark =
        when (mode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK, ThemeMode.OLED -> true
        }
    val pitchBlack = mode == ThemeMode.OLED
    // Dynamic is the wallpaper's scheme; everything else is one of the authored rooms. A device
    // without the system colour engine falls back to Sage rather than showing nothing.
    val fromWallpaper = if (palette == PaletteId.DYNAMIC) dynamicPalette(dark, pitchBlack) else null
    val pal =
        remember(palette, dark, pitchBlack, accentKey, fromWallpaper) {
            val base = fromWallpaper ?: UplixaPalettes.forPalette(palette, dark, pitchBlack)
            val hex = Accents.hex(accentKey)
            val tint = UplixaPalettes.hex(hex)
            // A wallpaper's own accent is the point of the dynamic room: an override would undo it.
            if (tint == null || fromWallpaper != null) base else UplixaPalettes.tinted(base, tint)
        }
    val scheme = remember(pal) { schemeOf(pal) }
    val typography = pebbleTypography()
    val shapes = pebbleShapes()

    // COUI's roles, filled from the room: the accent it draws, the surface it sits on, the hairline
    // it outlines with. Every COUI control then wears the app's own palette instead of its default.
    val couiScheme =
        remember(pal) {
            com.itos.coui.theme.CouiColorScheme(
                accent = pal.accent,
                onAccent = pal.onAccent,
                surface = pal.bg,
                container = pal.card,
                onSurface = pal.ink,
                onSurfaceVariant = pal.muted,
                outlineVariant = pal.hair,
                accentOnSurface = pal.accentDeep,
                background = pal.bg,
                card = pal.card,
                controlAccentOverride = pal.accent,
            )
        }

    SystemBars(pal, paintWindowBackground)

    CompositionLocalProvider(LocalPebblePal provides pal) {
      // COUI follows the same light/dark decision as the rest of the app.
      com.itos.coui.theme.CouiTheme(darkTheme = dark, colorScheme = couiScheme) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = shapes,
            // Material 3's expressive motion, the same scheme Pebble sets: springs for anything
            // that moves through space, shorter fades for anything that only changes appearance.
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
      }
    }
}
