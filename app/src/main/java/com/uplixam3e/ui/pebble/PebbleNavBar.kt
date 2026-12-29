package com.uplixam3e.ui.pebble

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble

/** One tab: the glyph and the name under it. */
data class PebbleTab(
    val icon: ImageVector,
    val label: String,
)

/**
 * The glass the floating bars are made of.
 *
 * A real backdrop blur needs a render effect and a frozen frame of what is behind it, which the
 * platform only offers from API 31; a bar that blurs on one phone and not another reads as two
 * different bars. So the glass is drawn instead of filtered: the card colour at four-fifths, a
 * lighter top edge and a hairline rim. It sits over the page the way a sheet of glass does, and it
 * looks the same on every phone.
 */

/**
 * The floating bar at the foot of the page: a glass pill, five tabs, and a wash under the one in
 * force.
 *
 * The chosen tab takes the wash and the deeper accent for its glyph and name, exactly as Pebble's
 * nav bar does. It is the app's one floating thing: everything else scrolls under it, and
 * [PebbleDim.navClearance] is the room it needs.
 */
@Composable
fun PebbleNavBar(
    tabs: List<PebbleTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = pebble
    val motion = MaterialTheme.motionScheme
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PebbleDim.gutter, vertical = 8.dp)
                .height(70.dp)
                // A flat slab: no glass, no blur, no shadow. The hairline is what separates it from
                // the page — a shadow over a dark room only reads as a smudge around the bar.
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(com.itos.coui.theme.CouiTheme.colorScheme.container)
                .border(1.dp, com.itos.coui.theme.CouiTheme.colorScheme.outlineVariant, RoundedCornerShape(PebbleDim.pill))
                .padding(horizontal = 6.dp),
    ) {
        // Read outside the draw block: a @Composable cannot be called from inside drawBehind.
        val highlight = com.itos.coui.theme.CouiTheme.colorScheme.accent.copy(alpha = 0.18f)
        val slot = maxWidth / tabs.size.coerceAtLeast(1)
        val slotPx = with(LocalDensity.current) { slot.toPx() }
        val rest = slotPx * selected

        // One highlight, not five. It travels: the edge leading the way runs on the fast spatial
        // spring and the trailing edge on the default one, so the pill stretches as it goes and
        // settles into the slot — PebbleTube's bar, which is what makes a switch read as movement
        // rather than as one square going out and another coming on.
        val leading = remember { Animatable(rest) }
        val trailing = remember { Animatable(rest + slotPx) }
        LaunchedEffect(selected, slotPx) {
            if (slotPx <= 0f) return@LaunchedEffect
            val forward = rest > leading.value
            launch {
                leading.animateTo(rest, if (forward) motion.defaultSpatialSpec() else motion.fastSpatialSpec())
            }
            launch {
                trailing.animateTo(rest + slotPx, if (forward) motion.fastSpatialSpec() else motion.defaultSpatialSpec())
            }
        }

        Row(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    // Nothing to draw before the first measurement, and nothing on a bar with no tabs.
                    if (slotPx <= 0f) return@drawBehind
                    // Inset from the slab: drawn at the row's full height the pill was as tall as the
                    // bar itself, which read as the highlight overflowing the navigation.
                    val inset = 6.dp.toPx()
                    val height = (size.height - inset * 2).coerceAtLeast(1f)
                    val start = leading.value
                    val end = maxOf(trailing.value, start + height)
                    drawRoundRect(
                        color = highlight,
                        topLeft = Offset(start, inset),
                        size = Size(end - start, height),
                        cornerRadius = CornerRadius(height / 2f),
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                PebbleNavItem(
                    tab = tab,
                    selected = index == selected,
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

@Composable
private fun RowScope.PebbleNavItem(
    tab: PebbleTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val pal = pebble
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val motion = MaterialTheme.motionScheme
    val tint by animateColorAsState(
        targetValue = if (selected) com.itos.coui.theme.CouiTheme.colorScheme.accent else pal.muted,
        animationSpec = motion.fastEffectsSpec(),
        label = "navTint",
    )
    val glyph by animateFloatAsState(
        targetValue = if (selected) 1f else 0.92f,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        label = "navGlyph",
    )
    val labelScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.96f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "navLabelScale",
    )
    Box(
        modifier =
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(PebbleDim.pill))
                .pressScale(interaction, pressed = 0.94f)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                scaleX = labelScale
                scaleY = labelScale
            },
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier =
                    Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            scaleX = glyph
                            scaleY = glyph
                        },
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = tab.label,
                style = PebbleType.tab,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The small bar that appears over the nav bar when there is something to say: "Link copied",
 * "Upload failed — try another host". It is not a Material snackbar: those arrive with an action
 * and a shadow and a corner of their own, and this app has one voice.
 */
@Composable
fun PebbleToast(
    text: String,
    modifier: Modifier = Modifier,
    tone: ToastTone = ToastTone.Plain,
) {
    val pal = pebble
    val bg =
        when (tone) {
            ToastTone.Plain -> pal.ink
            // The room's own accent, not a fixed green: a success that clashes with the palette is
            // read as a bug, which is exactly what it was.
            ToastTone.Ok -> pal.accent
            ToastTone.Bad -> pal.danger
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = PebbleDim.gutter)
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(bg)
                .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = PebbleType.pill,
            color =
                when (tone) {
                    ToastTone.Plain -> pal.bg
                    ToastTone.Ok -> pal.onAccent
                    ToastTone.Bad -> Color.White
                },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

enum class ToastTone { Plain, Ok, Bad }
