@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uplixam3e.ui.pebble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.uplixam3e.ui.theme.PebbleType
import kotlinx.coroutines.delay

/**
 * Material 3's expressive shapes, as Pebble uses them.
 *
 * A "cookie" is one of Material's nine-lobed polygons. Two things are done with it here: a square
 * tile that arrives as a circle and settles into its cookie, and a clip that any square element can
 * wear. Both are the same morph — a circle and a cookie, interpolated — so every shape in the app
 * that changes shape changes it the same way.
 */
object Cookies {
    /** Circle at 0, the nine-sided cookie at 1. */
    val morph: Morph by lazy {
        Morph(MaterialShapes.Circle.normalized(), MaterialShapes.Cookie9Sided.normalized())
    }
}

/** This path, scaled to a box — so one unit-square path can fill any tile. */
private fun Path.scaledTo(
    width: Float,
    height: Float,
): Path {
    transform(Matrix().apply { scale(width, height) })
    return this
}

/**
 * Clips what it is applied to into the cookie, at [progress] between a circle and the full shape.
 *
 * A card's shape is part of what it says: a row that has finished can settle into a fuller shape
 * than one still moving, and the change is read as the row arriving rather than as a redraw.
 */
@Composable
fun Modifier.cookieClip(progress: Float): Modifier {
    val amount = progress.coerceIn(0f, 1f)
    return this.drawWithCache {
        val path = Path()
        onDrawWithContent {
            Cookies.morph.toPath(amount, path)
            clipPath(path.scaledTo(size.width, size.height)) { this@onDrawWithContent.drawContent() }
        }
    }
}

/**
 * A square tile in the cookie shape, springing from a circle as it lands.
 *
 * [delayMs] staggers a row of them, which is how a list of finished files arrives one after another
 * instead of all at once.
 */
@Composable
fun CookieTile(
    icon: ImageVector? = null,
    text: String? = null,
    size: Dp = 52.dp,
    color: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    delayMs: Long = 0L,
    /** How far into the cookie the tile sits: 0 is a circle, 1 the full nine-lobed shape. */
    shapeProgress: Float = 1f,
    /** Drawn instead of the icon: a portrait, say. The content is clipped to the cookie. */
    content: (@Composable BoxScope.() -> Unit)? = null,
) {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMs > 0) delay(delayMs)
        pop.animateTo(
            targetValue = 1f,
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
        )
    }
    // The shape itself can move between compositions — a setup page whose tile grows rounder as the
    // steps go by — and it does it on the same spring as everything else.
    val shape by androidx.compose.animation.core.animateFloatAsState(
        targetValue = shapeProgress.coerceIn(0f, 1f),
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        label = "cookieShape",
    )
    Box(
        modifier =
            modifier
                .size(size)
                .graphicsLayer {
                    val scale = 0.6f + 0.4f * pop.value
                    scaleX = scale
                    scaleY = scale
                }
                .cookieClip(pop.value * shape)
                .background(color),
        contentAlignment = Alignment.Center,
    ) {
        when {
            content != null -> content()
            icon != null -> Icon(icon, null, tint = tint, modifier = Modifier.size(iconSize))
            text != null -> Text(text, style = PebbleType.pill, color = tint)
        }
    }
}

/**
 * A card whose corner radius moves with its state.
 *
 * A row that is queued is a quiet rectangle; the one that has finished sits a little rounder, and
 * the change is a spring rather than a jump. The radius is a parameter so a caller can pick what
 * "done" means for the row it is drawing.
 */
@Composable
fun cookieRadius(
    progress: Float,
    from: Dp = 22.dp,
    to: Dp = 30.dp,
): Dp {
    val value =
        androidx.compose.animation.core.animateDpAsState(
            targetValue = from + (to - from) * progress.coerceIn(0f, 1f),
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            label = "cookieRadius",
        )
    return value.value
}
