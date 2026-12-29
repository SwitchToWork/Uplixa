package com.uplixam3e.ui.pebble

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.uplixam3e.ui.theme.NavigationMotion
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.launch

/**
 * The app's one panel: a card that rises from the foot of the screen, drags down to dismiss, and
 * carries a handle so it is obvious it can.
 *
 * Hand-rolled rather than Material's `ModalBottomSheet`, because that one owns its own window and
 * its own scrim alpha, and neither can be made to match a page drawn from a palette. This is the
 * platform's own gesture detection and one animation, so the panel looks the same as the rest of
 * the app in all eighteen rooms.
 */
@Composable
fun PebbleSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pal = pebble
    val scope = rememberCoroutineScope()
    // 0 is up and open, 1 is down and gone; the panel is translated by this much of its own height.
    val progress = remember { Animatable(1f) }
    var sheetHeightPx by remember { mutableIntStateOf(1) }
    var dragPx by remember { mutableFloatStateOf(0f) }

    fun close() {
        scope.launch {
            progress.animateTo(1f, androidx.compose.animation.core.tween(200))
            onDismiss()
        }
    }

    // The nav bar is part of the page, not of the sheet: while this is on screen the bar slides away.
    OverlayScope()

    LaunchedEffect(Unit) { progress.animateTo(0f, NavigationMotion.Sheet) }
    BackHandler(enabled = true) { close() }

    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize()) {
        // The scrim darkens; it does not lighten. Using ink here turned a black page grey in dark
        // palettes, which read as the theme not applying at all.
        val scrimAlpha = (1f - progress.value) * if (pal.dark) 0.62f else 0.45f
        Box(
            Modifier
                .fillMaxSize()
                .background((if (pal.dark) Color.Black else pal.ink).copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { close() },
                ),
        )
        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { sheetHeightPx = it.height.coerceAtLeast(1) }
                    .graphicsLayer {
                        translationY = progress.value * sheetHeightPx + dragPx
                    }
                    .pointerInput(sheetHeightPx) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dy ->
                                change.consume()
                                dragPx = (dragPx + dy).coerceAtLeast(0f)
                            },
                            onDragEnd = {
                                if (dragPx > sheetHeightPx * DISMISS_FRACTION) close() else dragPx = 0f
                            },
                            onDragCancel = { dragPx = 0f },
                        )
                    }
                    .heightIn(max = maxHeight * 0.92f)
                    .clip(RoundedCornerShape(topStart = PebbleDim.card + 6.dp, topEnd = PebbleDim.card + 6.dp))
                    // COUI's container colour: the sheet is the same surface as every COUI card.
                    .background(com.itos.coui.theme.CouiTheme.colorScheme.container)
                    .padding(bottom = 10.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(pal.hair),
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = PebbleDim.gutter),
                content = content,
            )
        }
    }
}

/** How far the panel has to travel, as a share of its own height, before letting go dismisses it. */
private const val DISMISS_FRACTION = 0.22f

/** A panel's name, and the line under it that says what the panel is for. */
@Composable
fun PebbleSheetTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(top = 2.dp, bottom = 12.dp)) {
        Text(title, style = PebbleType.sheetTitle, color = pebble.ink)
        if (subtitle != null) {
            Text(subtitle, style = PebbleType.body, color = pebble.muted)
        }
    }
}

/** A hairline between rows inside a panel, inset to the panel's own padding. */
@Composable
fun SheetDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(pebble.hair),
    )
}
