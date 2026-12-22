package com.uplixam3e.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.uplixam3e.core.BuiltInNotes
import com.uplixam3e.core.Prefs
import com.uplixam3e.core.Release
import com.uplixam3e.core.Releases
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
import com.uplixam3e.ui.pebble.PebbleSpinner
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
    var releases by remember { mutableStateOf(listOf(BuiltInNotes.current)) }
    // This page is a component over the tabs: the bar steps aside while it is open.
    OverlayScope()
    var loading by remember { mutableStateOf(true) }
    var expanded by remember { mutableStateOf(setOf<String>()) }

    // Opening the page is seeing it: a build should not announce itself twice.
    LaunchedEffect(Unit) { Prefs.lastSeenWhatsNew = BuildConfig.VERSION_NAME }

    LaunchedEffect(Unit) {
        val fetched = Releases.fetch().getOrDefault(emptyList())
        // The running build is already here; the rest are history.
        val older = fetched.filter { it.version != BuildConfig.VERSION_NAME }
        releases = listOf(BuiltInNotes.current) + older
        loading = false
    }

    Box(Modifier.fillMaxSize()) {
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

            items(releases, key = { it.tag }) { release ->
                val index = releases.indexOf(release)
                val open = expanded.contains(release.tag)
                PebblePopIn(index = index) {
                    Column(Modifier.padding(bottom = 12.dp)) {
                        ReleaseCard(
                            release = release,
                            current = release.tag == "v${BuildConfig.VERSION_NAME}",
                            expanded = open,
                            onToggle = {
                                expanded = if (open) expanded - release.tag else expanded + release.tag
                            },
                        )
                    }
                }
            }

            if (loading) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PebbleSpinner(size = 20.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Reading the releases…", style = PebbleType.body, color = pal.muted)
                    }
                }
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = PebbleDim.navClearance)
                .padding(horizontal = PebbleDim.gutter),
        ) {
            PebblePrimaryButton(
                text = "Got it",
                icon = PebbleIcons.Check,
                onClick = {
                    Prefs.lastSeenWhatsNew = BuildConfig.VERSION_NAME
                    toast("Notes marked as read", ToastTone.Ok)
                    onDone()
                },
            )
        }
    }
}

/** One release: its tag, when it went out, and its notes, collapsed to a readable height. */
@Composable
private fun ReleaseCard(
    release: Release,
    current: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val pal = pebble
    val lines = release.notes.lines().filter { it.isNotBlank() }
    val visible = if (expanded) lines else lines.take(6)
    val hidden = lines.size > visible.size

    PebbleCard {
        Column(
            Modifier
                .animateContentSize()
                .padding(horizontal = PebbleDim.cardPad, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    release.version.ifEmpty { release.tag },
                    style = PebbleType.row,
                    color = pal.ink,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                if (current) PebbleBadge("Installed")
                Spacer(Modifier.weight(1f))
                if (release.published.isNotEmpty()) {
                    Text(release.published, style = PebbleType.caption, color = pal.muted)
                }
            }
            if (release.title.isNotEmpty() && release.title != release.version) {
                Spacer(Modifier.height(4.dp))
                Text(
                    release.title,
                    style = PebbleType.body,
                    color = pal.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            visible.forEach { line ->
                Text(
                    text = line.trim(),
                    style = PebbleType.body,
                    color = pal.ink,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
            if (hidden || expanded) {
                Spacer(Modifier.height(10.dp))
                PebblePill(
                    text = if (expanded) "Show less" else "Show all ${lines.size} changes",
                    onClick = onToggle,
                    icon = if (expanded) PebbleIcons.ArrowUpward else PebbleIcons.ArrowDownward,
                )
            }
        }
    }
}
