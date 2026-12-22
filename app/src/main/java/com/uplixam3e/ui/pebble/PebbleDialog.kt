package com.uplixam3e.ui.pebble

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble

/**
 * The app's alert: a card in the middle of the screen with a name, a sentence and two pill buttons.
 *
 * Material's `AlertDialog` sets its own text buttons and its own gap above them, which left a band
 * of empty space over the actions; this draws the same dialog with the app's own pills, so a
 * destructive action can be red and the confirm button can be the accent, the way every other
 * button in the app is.
 */
@Composable
fun PebbleDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    body: String? = null,
    dismissText: String? = "Cancel",
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val pal = pebble
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier =
                modifier
                    .padding(horizontal = 28.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PebbleDim.card))
                    .background(pal.card)
                    .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            Text(title, style = PebbleType.sheetTitle, color = pal.ink)
            if (body != null) {
                Spacer(Modifier.height(6.dp))
                Text(body, style = PebbleType.body, color = pal.muted)
            }
            if (content != null) {
                Spacer(Modifier.height(14.dp))
                content()
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (dismissText != null) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(PebbleDim.pill))
                            .background(pal.chip)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(dismissText, style = PebbleType.pill, color = pal.ink, textAlign = TextAlign.Center)
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(PebbleDim.pill))
                        .background(
                            when {
                                !confirmEnabled -> pal.hair
                                destructive -> pal.danger
                                else -> pal.accent
                            },
                        )
                        .clickable(enabled = confirmEnabled, onClick = onConfirm),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        confirmText,
                        style = PebbleType.pill,
                        color = if (confirmEnabled) pal.onAccent else pal.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** The one-sentence dialog: a name, a question, and OK. */
@Composable
fun PebbleNotice(
    title: String,
    body: String,
    onDismiss: () -> Unit,
) {
    PebbleDialog(
        title = title,
        body = body,
        onDismiss = onDismiss,
        confirmText = "OK",
        onConfirm = onDismiss,
        dismissText = null,
    )
}
