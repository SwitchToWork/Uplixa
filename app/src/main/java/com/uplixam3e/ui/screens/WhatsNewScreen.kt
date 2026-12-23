package com.uplixam3e.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uplixam3e.BuildConfig
import com.uplixam3e.core.ChangelogSection
import com.uplixam3e.core.ChangelogRelease
import com.uplixam3e.core.Changelog
import androidx.compose.ui.platform.LocalContext
import com.uplixam3e.core.Prefs
import com.uplixam3e.ui.pebble.CookieTile
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.OverlayScope
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebblePopIn
import com.uplixam3e.ui.pebble.PebblePrimaryButton
import com.uplixam3e.ui.pebble.PebbleRoundButton
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble

/**
 * What changed, newest first.
 *
 * Built like Pebble's: one statement at the top with the mark in a cookie tile, then a card per
 * release, then one large button at the foot. The build in the user's hand is always first and
 * always present — the older ones come from GitHub and may not load at all on a bad connection,
 * which is exactly when a changelog is least useful empty.
 */
@Composable
fun WhatsNewScreen(
    onDone: () -> Unit,
    toast: (String, ToastTone) -> Unit,
) {
    val pal = pebble
    val context = LocalContext.current
    // This page is a component over the tabs: the bar steps aside while it is open.
    OverlayScope()
    var expanded by remember { mutableStateOf(setOf(BuildConfig.VERSION_NAME)) }

    // Opening the page is seeing it: a build should not announce itself twice.
    LaunchedEffect(Unit) { Prefs.lastSeenWhatsNew = BuildConfig.VERSION_NAME }

    // The notes for this build, read from the changelog file that shipped with it — the same real
    // files the Changelog page reads, not a block of text compiled into the app.
    val notes =
        remember {
            val all = Changelog.load(context)
            all.firstOrNull { it.version == BuildConfig.VERSION_NAME }
                ?: ChangelogRelease(
                    version = BuildConfig.VERSION_NAME,
                    date = "",
                    preRelease = false,
                    sections =
                        listOf(
                            ChangelogSection(
                                title = "This build",
                                items = listOf("No notes were bundled with this build."),
                            ),
                        ),
                )
        }

    // The page is a full-screen overlay, so nothing above it has added the inset: without this the
    // back button sits under the clock.
    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = PebbleDim.gutter, end = PebbleDim.gutter, bottom = 120.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PebbleRoundButton(
                            icon = PebbleIcons.ArrowBackIosNew,
                            description = "Close",
                            onClick = onDone,
                            iconSize = 16.dp,
                        )
                        Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    CookieTile(
                        icon = PebbleIcons.RefreshClockwise,
                        size = 76.dp,
                        color = pal.accent,
                        tint = pal.onAccent,
                        iconSize = 34.dp,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "What's new",
                        style = PebbleType.title,
                        color = pal.ink,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = PebbleType.body,
                        color = pal.muted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Everything that changed in this build, and every build before it.",
                        style = PebbleType.caption,
                        color = pal.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))
                }
            }

            item {
                val open = expanded.contains(notes.version)
                PebblePopIn(index = 0) {
                    Column(Modifier.padding(bottom = 12.dp)) {
                        NotesCard(
                            notes = notes,
                            expanded = open,
                            onToggle = {
                                expanded =
                                    if (open) {
                                        expanded - notes.version
                                    } else {
                                        expanded + notes.version
                                    }
                            },
                        )
                    }
                }
            }
        }

        // The footer has a floor: a fade into the page, then a solid band under the button, so the
        // notes scrolling behind it are not read through the button.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, pal.bg, pal.bg),
                    ),
                )
                .navigationBarsPadding()
                .padding(horizontal = PebbleDim.gutter)
                .padding(top = 24.dp, bottom = 16.dp),
        ) {
            PebblePrimaryButton(
                text = "Got it",
                icon = PebbleIcons.Check,
                onClick = {
                    Prefs.lastSeenWhatsNew = BuildConfig.VERSION_NAME
                    onDone()
                },
            )
        }
    }
}

/** This build's notes, from the changelog file that shipped with it. */
@Composable
private fun NotesCard(
    notes: ChangelogRelease,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val pal = pebble
    val sections = if (expanded) notes.sections else notes.sections.take(2)
    val hidden = notes.sections.size > sections.size

    PebbleCard {
        Column(
            Modifier
                .animateContentSize()
                .padding(horizontal = PebbleDim.cardPad, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(notes.version, style = PebbleType.row, color = pal.ink, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                PebbleBadge("Installed")
                Spacer(Modifier.weight(1f))
                if (notes.date.isNotEmpty()) {
                    Text(notes.date, style = PebbleType.caption, color = pal.muted)
                }
            }
            sections.forEach { section ->
                Spacer(Modifier.height(10.dp))
                if (section.title.isNotEmpty()) {
                    Text(section.title, style = PebbleType.label, color = pal.accentDeep)
                    Spacer(Modifier.height(4.dp))
                }
                section.items.forEach { item ->
                    Text(
                        "· $item",
                        style = PebbleType.body,
                        color = pal.ink,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
            if (hidden || expanded) {
                Spacer(Modifier.height(10.dp))
                PebblePill(
                    text = if (expanded) "Show less" else "Show all ${notes.changeCount} changes",
                    onClick = onToggle,
                    icon = if (expanded) PebbleIcons.ArrowUpward else PebbleIcons.ArrowDownward,
                )
            }
        }
    }
}
