package com.uplixa.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Pebble's palette, on the desktop.
 *
 * The same roles as the phone: a page wash, cards a step above it, an accent for the one action that
 * matters, and a hairline where two surfaces meet. Six rooms are enough here — the point is that the
 * desktop app and the phone look like the same app, not that every palette is ported.
 */
@Immutable
data class Pal(
    val dark: Boolean,
    val bg: Color,
    val bgTop: Color,
    val card: Color,
    val panel: Color,
    val ink: Color,
    val muted: Color,
    val hair: Color,
    val chip: Color,
    val seg: Color,
    val accent: Color,
    val accentDeep: Color,
    val onAccent: Color,
    val soft: Color,
    val ok: Color,
    val warn: Color,
    val danger: Color,
)

enum class Room(
    val label: String,
) {
    SAGE_LIGHT("Sage light"),
    SAGE_DARK("Sage dark"),
    SAGE_BLACK("Sage black"),
    CATPPUCCIN("Catppuccin"),
    TOKYO_NIGHT("Tokyo Night"),
    CREAM("Cream paper"),
}

private fun hex(value: Long) = Color(value)

object Palettes {
    private val sageLight =
        Pal(
            dark = false,
            bg = hex(0xFFE9EDE2), bgTop = hex(0xFFEFF2E8), card = hex(0xFFFFFFFF),
            panel = hex(0xFFF2F5EA), ink = hex(0xFF1D2A17), muted = hex(0xFF5C6B55),
            hair = hex(0xFFE2E7D8), chip = hex(0xFFEFF2E8), seg = hex(0xFFE2E7D8),
            accent = hex(0xFF4C6B2F), accentDeep = hex(0xFF3F5A22), onAccent = hex(0xFFFFFFFF),
            soft = hex(0xFFE3EAD6), ok = hex(0xFF4C7A2B), warn = hex(0xFFC08A1E), danger = hex(0xFFB4402C),
        )

    private val sageDark =
        Pal(
            dark = true,
            bg = hex(0xFF191C17), bgTop = hex(0xFF1E221B), card = hex(0xFF23271F),
            panel = hex(0xFF2B3026), ink = hex(0xFFF1F3EC), muted = hex(0xFFA9B29F),
            hair = hex(0xFF343A2E), chip = hex(0xFF2B3026), seg = hex(0xFF343A2E),
            accent = hex(0xFFA8C97D), accentDeep = hex(0xFFC3DE9C), onAccent = hex(0xFF1D2A17),
            soft = hex(0xFF2F3A24), ok = hex(0xFFA6D677), warn = hex(0xFFEFC670), danger = hex(0xFFEE8C71),
        )

    private val sageBlack =
        sageDark.copy(
            bg = hex(0xFF000000), bgTop = hex(0xFF050505), card = hex(0xFF12140F),
            panel = hex(0xFF181B14), hair = hex(0xFF262A20), chip = hex(0xFF181B14), seg = hex(0xFF23271F),
        )

    private val catppuccin =
        sageDark.copy(
            bg = hex(0xFF1E1E2E), bgTop = hex(0xFF232336), card = hex(0xFF2A2A3C),
            panel = hex(0xFF313244), ink = hex(0xFFCDD6F4), muted = hex(0xFFA6ADC8),
            hair = hex(0xFF45475A), chip = hex(0xFF313244), seg = hex(0xFF45475A),
            accent = hex(0xFFCBA6F7), accentDeep = hex(0xFFDCC0FA), onAccent = hex(0xFF1E1E2E),
            soft = hex(0xFF3A3352), danger = hex(0xFFF38BA8), ok = hex(0xFFA6E3A1), warn = hex(0xFFF9E2AF),
        )

    private val tokyoNight =
        sageDark.copy(
            bg = hex(0xFF1A1B26), bgTop = hex(0xFF1F2130), card = hex(0xFF24283B),
            panel = hex(0xFF2A2F45), ink = hex(0xFFC0CAF5), muted = hex(0xFF9AA5CE),
            hair = hex(0xFF3B4261), chip = hex(0xFF2A2F45), seg = hex(0xFF3B4261),
            accent = hex(0xFF7AA2F7), accentDeep = hex(0xFF9AB8FF), onAccent = hex(0xFF1A1B26),
            soft = hex(0xFF2C3557), danger = hex(0xFFF7768E), ok = hex(0xFF9ECE6A), warn = hex(0xFFE0AF68),
        )

    private val cream =
        sageLight.copy(
            bg = hex(0xFFF7F3E9), bgTop = hex(0xFFFBF8F1), card = hex(0xFFFFFFFF),
            panel = hex(0xFFF2ECDF), ink = hex(0xFF2B2318), muted = hex(0xFF6E6250),
            hair = hex(0xFFE7DFCE), chip = hex(0xFFF2ECDF), seg = hex(0xFFE7DFCE),
            accent = hex(0xFF8A5A2B), accentDeep = hex(0xFF6E4520), onAccent = hex(0xFFFFFFFF),
            soft = hex(0xFFF0E4D2),
        )

    fun of(room: Room): Pal =
        when (room) {
            Room.SAGE_LIGHT -> sageLight
            Room.SAGE_DARK -> sageDark
            Room.SAGE_BLACK -> sageBlack
            Room.CATPPUCCIN -> catppuccin
            Room.TOKYO_NIGHT -> tokyoNight
            Room.CREAM -> cream
        }
}

val LocalPal = staticCompositionLocalOf { Palettes.of(Room.SAGE_LIGHT) }

/** Pebble's type scale, in OneGit Sans, loaded from the jar. */
object Type {
    private val oneGit: FontFamily by lazy {
        val stream = object {}.javaClass.getResourceAsStream("/font/onegit_sans.ttf")
        val bytes = stream?.use { it.readBytes() }
        if (bytes == null) {
            FontFamily.SansSerif
        } else {
            FontFamily(
                listOf(
                    androidx.compose.ui.text.platform.Font("OneGitSans", bytes, FontWeight.Normal),
                    androidx.compose.ui.text.platform.Font("OneGitSans", bytes, FontWeight.Medium),
                    androidx.compose.ui.text.platform.Font("OneGitSans", bytes, FontWeight.SemiBold),
                    androidx.compose.ui.text.platform.Font("OneGitSans", bytes, FontWeight.Bold),
                ),
            )
        }
    }

    val title = TextStyle(fontFamily = oneGit, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp)
    val heading = TextStyle(fontFamily = oneGit, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
    val row = TextStyle(fontFamily = oneGit, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontFamily = oneGit, fontSize = 13.5.sp, fontWeight = FontWeight.Normal)
    val caption = TextStyle(fontFamily = oneGit, fontSize = 12.sp, fontWeight = FontWeight.Normal)
    val eyebrow = TextStyle(fontFamily = oneGit, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)
    val pill = TextStyle(fontFamily = oneGit, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
    val tab = TextStyle(fontFamily = oneGit, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    val number = TextStyle(fontFamily = oneGit, fontSize = 24.sp, fontWeight = FontWeight.Bold)
}

object Dim {
    val gutter = 20.dp
    val cardPad = 16.dp
    val card = 22.dp
    val panel = 16.dp
    val pill = 50.dp
}

@Composable
fun PebblePage(content: @Composable () -> Unit) {
    val pal = LocalPal.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(pal.bgTop, pal.bg, pal.bg))),
    ) { content() }
}

@Composable
fun PebbleCard(
    modifier: Modifier = Modifier,
    radius: Dp = Dim.card,
    color: Color = LocalPal.current.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(color)
            .border(1.dp, LocalPal.current.hair, RoundedCornerShape(radius)),
        content = content,
    )
}

@Composable
fun PebblePrimaryButton(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val pal = LocalPal.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier =
            modifier
                .height(52.dp)
                .graphicsLayer {
                    val scale = if (pressed) 0.985f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(Dim.pill))
                .background(if (enabled) pal.accent else pal.hair)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
                .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (enabled) pal.onAccent else pal.muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Type.pill.copy(fontSize = 14.5.sp), color = if (enabled) pal.onAccent else pal.muted, maxLines = 1)
    }
}

@Composable
fun PebbleSecondaryButton(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val pal = LocalPal.current
    Row(
        modifier =
            modifier
                .height(48.dp)
                .clip(RoundedCornerShape(Dim.pill))
                .background(pal.chip)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = pal.ink, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Type.pill, color = pal.ink, maxLines = 1)
    }
}

@Composable
fun PebblePill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
) {
    val pal = LocalPal.current
    Row(
        modifier =
            modifier
                .height(40.dp)
                .clip(RoundedCornerShape(Dim.pill))
                .background(if (selected) pal.accent else pal.chip)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) pal.onAccent else pal.ink, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = Type.pill, color = if (selected) pal.onAccent else pal.ink, maxLines = 1)
    }
}

@Composable
fun PebbleBadge(text: String) {
    val pal = LocalPal.current
    Box(
        Modifier
            .clip(RoundedCornerShape(Dim.pill))
            .background(pal.chip)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, style = Type.caption.copy(fontWeight = FontWeight.SemiBold), color = pal.muted)
    }
}

@Composable
fun PebbleBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val pal = LocalPal.current
    Box(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(pal.seg),
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(pal.accent),
        )
    }
}

@Composable
fun PebbleTopBar(
    eyebrow: String,
    title: String,
    actions: @Composable () -> Unit = {},
) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Dim.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(eyebrow, style = Type.eyebrow, color = pal.muted, maxLines = 1)
            Text(title, style = Type.title, color = pal.ink, maxLines = 1)
        }
        actions()
    }
}

@Composable
fun PebbleNavBar(
    tabs: List<Pair<String, ImageVector>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val pal = LocalPal.current
    Row(
        Modifier
            .padding(horizontal = Dim.gutter, vertical = 12.dp)
            .height(64.dp)
            .shadow(6.dp, RoundedCornerShape(Dim.pill), clip = false)
            .clip(RoundedCornerShape(Dim.pill))
            .background(pal.card)
            .border(1.dp, pal.hair, RoundedCornerShape(Dim.pill))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        tabs.forEachIndexed { index, (label, icon) ->
            val on = index == selected
            Column(
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(Dim.pill))
                    .background(if (on) pal.soft else Color.Transparent)
                    .clickable { onSelect(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, null, tint = if (on) pal.accentDeep else pal.muted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(3.dp))
                Text(label, style = Type.tab, color = if (on) pal.accentDeep else pal.muted, maxLines = 1)
            }
        }
    }
}

@Composable
fun PebbleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = Dim.cardPad, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.row, color = pal.ink)
            Text(subtitle, style = Type.caption, color = pal.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .width(44.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(if (checked) pal.accent else pal.seg),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .padding(3.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (checked) pal.onAccent else pal.card),
            )
        }
    }
}

@Composable
fun PebbleSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dim.pill))
            .background(pal.seg)
            .padding(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            val on = index == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(Dim.pill))
                    .background(if (on) pal.card else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(option, style = Type.pill, color = if (on) pal.ink else pal.muted, maxLines = 1)
            }
        }
    }
}

@Composable
fun PebbleEmpty(
    icon: ImageVector,
    title: String,
    body: String,
    padding: PaddingValues = PaddingValues(vertical = 40.dp),
) {
    val pal = LocalPal.current
    Column(
        Modifier.fillMaxWidth().padding(padding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(pal.soft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = pal.accentDeep, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = Type.heading.copy(fontSize = 18.sp), color = pal.ink)
        Spacer(Modifier.height(6.dp))
        Text(body, style = Type.body, color = pal.muted)
    }
}

@Composable
fun PebbleField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val pal = LocalPal.current
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = Type.body.copy(color = pal.ink),
        cursorBrush = Brush.verticalGradient(listOf(pal.accent, pal.accent)),
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dim.pill))
                .background(pal.chip)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) {
                    Text(placeholder, style = Type.body, color = pal.muted)
                }
                inner()
            }
        },
    )
}
