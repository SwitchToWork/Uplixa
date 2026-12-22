package com.uplixam3e.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uplixam3e.BuildConfig
import com.uplixam3e.core.Changelog
import com.uplixam3e.core.ChangelogRelease
import com.uplixam3e.ui.pebble.OverlayScope
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebblePopIn
import com.uplixam3e.ui.pebble.PebbleTextField
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble

/**
 * The changelog: every release the app has had, newest first, with a search.
 *
 * The notes ship inside the app — one file per release — so this page is complete offline and
 * cannot disagree with the build that is running. What's New is the same notes for one build, shown
 * once; this is the whole history, available whenever someone asks.
 */
@Composable
fun ChangelogScreen(
    onBack: () -> Unit,
    toast: (String, ToastTone) -> Unit,
) {
    val context = LocalContext.current
    val pal = pebble
    val releases = remember { Changelog.load(context) }
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(setOf(BuildConfig.VERSION_NAME)) }

    val shown =
        remember(query, releases) {
            val needle = query.trim().lowercase()
            if (needle.isEmpty()) releases else releases.filter { it.text.contains(needle) }
        }

    OverlayScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
    ) {
        item {
            PebbleTopBar(
                eyebrow = "${releases.size} release(s)",
                title = "Changelog",
                onBack = onBack,
            )
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                PebbleTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search versions and changes",
                    leading = PebbleIcons.Search,
                )
                Spacer(Modifier.height(14.dp))
            }
        }

        if (shown.isEmpty()) {
            item {
                Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                    Text(
                        "Nothing in the changelog matches “${query.trim()}”.",
                        style = PebbleType.body,
                        color = pal.muted,
                    )
                }
            }
        }

        items(shown, key = { it.version }) { release ->
            val index = shown.indexOf(release)
            val current = release.version == BuildConfig.VERSION_NAME
            val open = expanded.contains(release.version)
            PebblePopIn(index = index) {
                Column(Modifier.padding(horizontal = PebbleDim.gutter, vertical = 6.dp)) {
                    ReleaseCard(
                        release = release,
                        current = current,
                        expanded = open,
                        onToggle = {
                            expanded =
                                if (open) {
                                    expanded - release.version
                                } else {
                                    expanded + release.version
                                }
                        },
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(12.dp))
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                Text(
                    "Every build is published on GitHub. The notes above are the ones bundled with " +
                        "v${BuildConfig.VERSION_NAME}.",
                    style = PebbleType.caption,
                    color = pal.muted,
                )
            }
        }
    }
}

@Composable
private fun ReleaseCard(
    release: ChangelogRelease,
    current: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val pal = pebble
    val sections = if (expanded) release.sections else release.sections.take(2)

    PebbleCard {
        Column(
            Modifier
                .animateContentSize()
                .padding(horizontal = PebbleDim.cardPad, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    release.version,
                    style = PebbleType.row,
                    color = pal.ink,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                if (current) PebbleBadge("Installed")
                if (release.preRelease) PebbleBadge("Pre-release")
                Spacer(Modifier.weight(1f))
                if (release.date.isNotEmpty()) {
                    Text(release.date, style = PebbleType.caption, color = pal.muted)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "${release.changeCount} change(s) across ${release.sections.size} section(s)",
                style = PebbleType.caption,
                color = pal.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            sections.forEach { section ->
                Spacer(Modifier.height(12.dp))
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

            val hidden = release.sections.size > sections.size
            if (hidden || expanded) {
                Spacer(Modifier.height(12.dp))
                PebblePill(
                    text = if (expanded) "Show less" else "Show all ${release.changeCount} changes",
                    onClick = onToggle,
                    icon = if (expanded) PebbleIcons.ArrowUpward else PebbleIcons.ArrowDownward,
                )
            }
        }
    }
}
