/**
 * Uplixa (C) 2026
 * Licensed under GPL-3.0
 *
 * The shared pieces every screen is built from, drawn the way Pebble draws them.
 */

package com.uplixam3e.ui.pebble

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uplixam3e.ui.theme.LocalPebblePal
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.POP_IN_STAGGER_MS
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.delay

/**
 * Pebble's shapes and spacing, in one place.
 *
 * Pebble draws with three radii and nothing else: a card (28), an inset panel inside a card (22),
 * and a pill (fully round). Everything else — a chip, a button, a switch, a nav bar — is a pill.
 * There is no small corner, no square corner, and no per-screen exception, which is why a page built
 * from these components lines up with one built later without either author measuring.
 */
object PebbleDim {
    val card = 28.dp
    val panel = 22.dp
    val tile = 18.dp
    val pill = 50.dp
    val gutter = 20.dp
    val cardPad = 18.dp
    val rowGap = 10.dp
    val groupGap = 14.dp

    /** Room a floating bar takes out of the page, so nothing ends up underneath it. */
    val navClearance = 108.dp
}

/** The page: a wash from the palette's top colour down to its page colour. */
@Composable
fun PebblePage(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pal = pebble
    // A theme change is a change of room, so the walls fade rather than flip.
    val top by animateColorAsState(pal.bgTop, tween(360), label = "pageTop")
    val bottom by animateColorAsState(pal.bg, tween(360), label = "pageBg")
    val wash = remember(top, bottom) { Brush.verticalGradient(listOf(top, bottom, bottom)) }
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(wash),
    ) { content() }
}

/**
 * A page's head: the small line, the name, and up to two round buttons.
 *
 * The eyebrow is what makes a Pebble screen readable at a glance — "12 hosts" over "Upload" says
 * which part of the app you are in without reading the list underneath.
 */
@Composable
fun PebbleTopBar(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    // The header is a card, not a line of text against the window edge: every page then starts with
    // a rounded surface, and the title has a body around it.
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = PebbleDim.gutter, vertical = 8.dp)
                .clip(RoundedCornerShape(PebbleDim.panel + 4.dp))
                .background(pebble.card)
                .border(1.dp, pebble.hair, RoundedCornerShape(PebbleDim.panel + 4.dp))
                .padding(start = if (onBack != null) 8.dp else 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            PebbleRoundButton(
                icon = PebbleIcons.ArrowBackIosNew,
                description = "Back",
                onClick = onBack,
                iconSize = 16.dp,
            )
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            if (eyebrow != null) {
                Text(
                    text = eyebrow,
                    style = PebbleType.eyebrow,
                    color = pebble.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = title,
                style = PebbleType.title,
                color = pebble.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), content = actions)
    }
}

/**
 * The circular button every page uses.
 *
 * It is a *white disc* with a soft shadow, not a tinted icon button: on a tinted page a disc reads
 * as a physical thing to press, and it keeps the icon legible whatever colour the palette made the
 * page. [filled] flips it to the accent for the one primary action a page is allowed.
 */
@Composable
fun PebbleRoundButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    size: Dp = 46.dp,
    iconSize: Dp = 20.dp,
    enabled: Boolean = true,
) {
    val pal = pebble
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(if (filled) pal.accent else pal.card, tween(180), label = "roundBg")
    Box(
        modifier =
            modifier
                .size(size)
                .shadow(if (filled) 0.dp else 2.dp, CircleShape)
                .clip(CircleShape)
                .background(bg)
                .alpha(if (enabled) 1f else 0.45f)
                .pressScale(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (filled) pal.onAccent else pal.ink,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** A flat slab. No shadow: the page's tint is what makes a card read as raised. */
@Composable
fun PebbleCard(
    modifier: Modifier = Modifier,
    radius: Dp = PebbleDim.card,
    color: Color = pebble.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fill by animateColorAsState(color, tween(360), label = "cardFill")
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
        color = fill,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) { Column(content = content) }
}

/** The group inside a card — rows that belong together, on their own slightly different grey. */
@Composable
fun PebblePanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fill by animateColorAsState(pebble.panel, tween(360), label = "panelFill")
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.panel))
                .background(fill),
        content = content,
    )
}

/** The heading over a group. Sits outside the card, on the page, the way Pebble sets it. */
@Composable
fun PebbleSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = PebbleType.section,
            color = pebble.muted,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/**
 * A card with a heading over it — the unit every settings page is built from.
 *
 * [header] sits on the page rather than inside the card, because a heading inside the slab would
 * have to share the slab's grey and lose the contrast that makes it a heading. [footer] does the
 * same underneath, for the sentence that explains the group rather than belonging to it.
 */
@Composable
fun PebbleGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (header != null) PebbleSectionLabel(header)
        PebbleCard { content() }
        if (footer != null) {
            Text(
                text = footer,
                style = PebbleType.caption,
                color = pebble.muted,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp),
            )
        }
    }
}

@Composable
fun PebbleDivider(
    modifier: Modifier = Modifier,
    startInset: Dp = 0.dp,
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(1.dp)
            .background(pebble.hair),
    )
}

/**
 * A segmented control, Pebble's way: one pill track, and the chosen segment filled.
 *
 * Pebble fills the segment with the accent and sets its label in the on-accent colour, rather than
 * floating a white thumb over a grey track. It is a heavier read, which is the point — the control
 * is a choice being *made*, not a toggle sitting idle.
 */
@Composable
fun PebbleSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    even: Boolean = true,
) {
    val pal = pebble
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(pal.seg)
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val on = index == selected
            val bg by animateColorAsState(if (on) pal.accent else Color.Transparent, tween(220), label = "segBg")
            val fg by animateColorAsState(if (on) pal.onAccent else pal.muted, tween(220), label = "segFg")
            Box(
                modifier =
                    Modifier
                        .then(if (even) Modifier.weight(1f) else Modifier)
                        .clip(RoundedCornerShape(PebbleDim.pill))
                        .background(bg)
                        .clickable { onSelect(index) }
                        .padding(horizontal = if (even) 10.dp else 18.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = PebbleType.pill,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A chip. [selected] fills it with the accent, which is how a filter says it is in force. */
@Composable
fun PebblePill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
) {
    val pal = pebble
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(if (selected) pal.accent else pal.chip, tween(180), label = "pillBg")
    val fg by animateColorAsState(if (selected) pal.onAccent else pal.ink, tween(180), label = "pillFg")
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(bg)
                .pressScale(interaction, pressed = 0.94f)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        // Centred, not start-aligned: a pill that is given a width (a row of four actions) should
        // look deliberate rather than like a label with a gap after it.
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Text(text, style = PebbleType.pill, color = fg, maxLines = 1)
    }
}

/** A read-only label in the accent's wash: "Queued", "2 of 4 parts". */
@Composable
fun PebbleBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = pebble.accentDeep,
    background: Color = pebble.soft,
) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(background)
                .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(text, style = PebbleType.label, color = color, maxLines = 1)
    }
}

/** Pebble's switch: accent track, white thumb, no border. */
@Composable
fun PebbleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val pal = pebble
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors =
            SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = pal.accent,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = if (pal.dark) pal.hair else Color(0xFFDDE2D2),
                uncheckedBorderColor = Color.Transparent,
            ),
    )
}

/**
 * The row Pebble uses everywhere: an icon, a name, a line explaining it, and a switch.
 *
 * The explanation is not optional decoration. A row that says "Wi-Fi only" and nothing else leaves
 * the user guessing at what happens on mobile data, and that is the only thing they came to change.
 */
@Composable
fun PebbleToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val pal = pebble
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = PebbleDim.cardPad, vertical = 15.dp)
                .alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = pal.ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = PebbleType.row, color = pal.ink)
            if (subtitle != null) {
                Text(subtitle, style = PebbleType.body, color = pal.muted)
            }
        }
        Spacer(Modifier.width(10.dp))
        PebbleSwitch(checked, onCheckedChange, enabled)
    }
}

/**
 * A tappable row: icon, name, optional second line, optional trailing content.
 *
 * This is the workhorse. Pebble has almost no bespoke list items — an upload, a download, a setting
 * and a link are all this row with different trailing content, which is why the app reads as one
 * surface rather than four.
 */
@Composable
fun PebbleNavRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val pal = pebble
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .pressScale(interaction, pressed = 0.985f)
                .then(
                    if (onClick != null || onLongClick != null) {
                        Modifier.combinedClickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onClick?.invoke() },
                            onLongClick = onLongClick,
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = PebbleDim.cardPad, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            leading != null -> {
                leading()
                Spacer(Modifier.width(14.dp))
            }
            icon != null -> {
                Icon(icon, null, tint = pal.ink, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = PebbleType.row,
                color = pal.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = PebbleType.body,
                    color = pal.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
        if (chevron) {
            Spacer(Modifier.width(6.dp))
            Icon(PebbleIcons.ChevronRight, null, tint = pal.muted, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * A number with its unit and its name — the small stat tile.
 *
 * The unit is set smaller and raised to sit against the number's shoulder, so "7.6 MB/s" reads as
 * one value rather than two words. The name goes underneath in muted ink, never beside the number.
 */
@Composable
fun PebbleStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    valueColor: Color = pebble.ink,
) {
    PebbleCard(modifier, radius = PebbleDim.panel) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 13.dp)) {
            Text(
                text =
                    buildAnnotatedString {
                        append(value)
                        if (unit != null) {
                            withStyle(
                                SpanStyle(
                                    fontSize = PebbleType.unit.fontSize,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            ) { append(unit) }
                        }
                    },
                style = PebbleType.stat,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(label, style = PebbleType.statLabel, color = pebble.muted, maxLines = 1)
        }
    }
}

/** The filled button at the foot of a sheet, and anywhere a page has one thing to press. */
@Composable
fun PebblePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val pal = pebble
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(if (enabled) pal.accent else pal.hair)
                .pressScale(interaction, pressed = 0.975f)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (enabled) pal.onAccent else pal.muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text = text,
            style = PebbleType.pill.copy(fontSize = 15.sp),
            color = if (enabled) pal.onAccent else pal.muted,
            maxLines = 1,
        )
    }
}

/** The second button: a wash, no fill, for the choice that is not the main one. */
@Composable
fun PebbleSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val pal = pebble
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier =
            modifier
                .height(52.dp)
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(pal.chip)
                .pressScale(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                )
                .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = pal.ink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = PebbleType.pill, color = pal.ink, maxLines = 1)
    }
}

/** The field a page asks a question in: a pill, an icon, and the placeholder in muted ink. */
@Composable
fun PebbleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    onSubmit: (() -> Unit)? = null,
    leading: ImageVector? = null,
    singleLine: Boolean = true,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
) {
    val pal = pebble
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(pal.chip)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Icon(leading, null, tint = pal.muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
        }
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, style = PebbleType.body, color = pal.muted, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                textStyle = PebbleType.body.copy(color = pal.ink),
                cursorBrush = Brush.verticalGradient(listOf(pal.accent, pal.accent)),
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = keyboardType,
                        imeAction = if (onSubmit != null) ImeAction.Go else ImeAction.Default,
                    ),
                keyboardActions = KeyboardActions(onGo = { onSubmit?.invoke() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** A pill-shaped progress track, filled with the accent. */
@Composable
fun PebbleProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = pebble.accent,
    track: Color = pebble.seg,
    height: Dp = 8.dp,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(height))
                .background(track),
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(height)
                .clip(RoundedCornerShape(height))
                .background(color),
        )
    }
}

/** A ring of progress with whatever the page wants in the middle of it. */
@Composable
fun PebbleProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    stroke: Dp = 5.dp,
    color: Color = pebble.accent,
    track: Color = pebble.seg,
    content: (@Composable () -> Unit)? = null,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessLow,
        ),
        label = "ring",
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val inset = w / 2f
            val arcSize = androidx.compose.ui.geometry.Size(
                this.size.width - w,
                this.size.height - w,
            )
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = w, cap = StrokeCap.Round),
            )
            if (animated > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = w, cap = StrokeCap.Round),
                )
            }
        }
        content?.invoke()
    }
}

/** Pebble's spinner: a ring with a gap, turning. Not a Material progress circle. */
@Composable
fun PebbleSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = pebble.accent,
    stroke: Dp = 2.5.dp,
) {
    val transition = rememberInfiniteTransition(label = "spinner")
    val turn by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "turn",
    )
    androidx.compose.foundation.Canvas(modifier.size(size).rotate(turn)) {
        val w = stroke.toPx()
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 280f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(w / 2f, w / 2f),
            size = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w),
            style = Stroke(width = w, cap = StrokeCap.Round),
        )
    }
}

/**
 * The empty state: one glyph, a name, a sentence, and the one action that fixes it.
 *
 * Pebble never shows a bare "No items" — an empty list is a page with nothing on it, and the
 * sentence is what tells the user how the page fills up.
 */
@Composable
fun PebbleEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val pal = pebble
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(pal.soft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = pal.accentDeep, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = PebbleType.row, color = pal.ink)
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = PebbleType.body,
            color = pal.muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

/** Content that springs in after [index] siblings, for lists that should land one by one. */
@Composable
fun PebblePopIn(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pop = remember { Animatable(0f) }
    // The scheme's own spatial spring, and Pebble's 70 ms between rows.
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        delay(index.coerceAtMost(12) * POP_IN_STAGGER_MS)
        pop.animateTo(1f, spec)
    }
    Box(
        modifier
            .alpha(pop.value.coerceIn(0f, 1f))
            .scaleBy(pop.value),
    ) { content() }
}

/** A scale wrapper, kept private so no screen has to remember the graphicsLayer dance. */
private fun Modifier.scaleBy(scale: Float): Modifier =
    this.graphicsLayer {
        scaleX = 0.92f + 0.08f * scale
        scaleY = 0.92f + 0.08f * scale
    }

/**
 * A tap that answers back: the control shrinks a little under the finger and springs back.
 *
 * It is one modifier rather than a state per screen, so a button, a chip and a row all press the
 * same way — which is most of what makes a set of controls feel like one app.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressed: Float = 0.965f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressed else 1f,
        animationSpec =
            androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
            ),
        label = "press",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** The transparent interaction source used by rows that draw their own press state. */
@Composable
fun rememberPlainInteraction(): MutableInteractionSource = remember { MutableInteractionSource() }

/** The palette in force, re-exported so screens import one package for everything they draw. */
val LocalPalette = LocalPebblePal

/** A thin rule that fades at both ends, used between sections of a page rather than inside a card. */
@Composable
fun PebbleSoftRule(modifier: Modifier = Modifier) {
    val pal = pebble
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, pal.hair, Color.Transparent),
                ),
            ),
    )
}

/** Text that carries a unit after it, for "12 MB" / "8 MB/s" inside a sentence. */
@Composable
fun PebbleValueWithUnit(
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    color: Color = pebble.ink,
) {
    Text(
        text =
            buildAnnotatedString {
                append(value)
                withStyle(SpanStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)) { append(unit) }
            },
        style = PebbleType.row,
        color = color,
        modifier = modifier,
    )
}

/** A surface that draws a hairline instead of a shadow, for rows inside a panel. */
@Composable
fun PebbleHairBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .border(1.dp, pebble.hair, RoundedCornerShape(PebbleDim.panel))
            .padding(1.dp),
    ) { content() }
}
