package com.uplixam3e.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uplixam3e.BuildConfig
import com.uplixam3e.R
import com.uplixam3e.core.Developer
import com.uplixam3e.core.LauncherIcon
import com.uplixam3e.core.Logs
import com.uplixam3e.core.applyLauncherIcon
import com.uplixam3e.core.Prefs
import com.uplixam3e.net.Providers
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.OverlayScope
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleDivider
import com.uplixam3e.ui.pebble.PebbleGroup
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebbleNavRow
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebblePopIn
import com.uplixam3e.ui.pebble.PebblePrimaryButton
import com.uplixam3e.ui.pebble.PebbleRoundButton
import com.uplixam3e.ui.pebble.PebbleSecondaryButton
import com.uplixam3e.ui.pebble.PebbleSegmented
import com.uplixam3e.ui.pebble.PebbleTextField
import com.uplixam3e.ui.pebble.PebbleToggleRow
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.Accents
import com.uplixam3e.ui.theme.PaletteId
import com.uplixam3e.ui.theme.NavigationMotion
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.ThemeMode
import com.uplixam3e.ui.theme.UplixaPalettes
import com.uplixam3e.ui.theme.pebble

/**
 * Settings: a hub of focused pages, Pebble's way.
 *
 * The hub is a search field over three groups, and every row says what the page it opens *does* —
 * "Sage · Dark" under Appearance, "GoFile · No fixed limit" under Uploads. A section is a page of
 * its own rather than a fold in one long scroll, and it slides in from the right while the hub
 * slides out, so going back is the same motion reversed.
 */
@Composable
fun SettingsScreen(toast: (String, ToastTone) -> Unit) {
    val context = LocalContext.current
    val tick by Prefs.version.collectAsStateWithLifecycle()
    var route by remember { mutableStateOf<Route>(Route.Hub) }
    var forward by remember { mutableStateOf(true) }

    val go: (Route, Boolean) -> Unit = { target, isForward ->
        forward = isForward
        route = target
    }

    // Back goes up one page, not out of the app: a section, About and Developer are all "inside".
    BackHandler(enabled = route != Route.Hub) {
        forward = false
        route = Route.Hub
    }

    AnimatedContent(
        targetState = route,
        transitionSpec = {
            val direction = if (forward) 1 else -1
            (
                slideInHorizontally(animationSpec = NavigationMotion.PageSlideOffset) { width -> direction * width / 3 } +
                    fadeIn(tween(180))
                ) togetherWith (
                slideOutHorizontally(animationSpec = NavigationMotion.PageSlideOffset) { width -> -direction * width / 8 } +
                    fadeOut(tween(140))
                )
        },
        label = "settingsRoute",
        modifier = Modifier.fillMaxSize(),
    ) { current ->
        when (current) {
            Route.Hub -> SettingsHub(
                context = context,
                onOpen = { go(it, true) },
            )
            is Route.Section -> SectionPage(
                id = current.id,
                toast = toast,
                onBack = { go(Route.Hub, false) },
            )
            Route.About -> AboutScreen(
                onBack = { go(Route.Hub, false) },
                onOpenDeveloper = { go(Route.Developer, true) },
                onOpenWhatsNew = { go(Route.WhatsNew, true) },
                onOpenChangelog = { go(Route.Changelog, true) },
                toast = toast,
            )
            Route.Developer -> DeveloperScreen(
                onBack = { go(Route.About, false) },
                toast = toast,
            )
            Route.Setup -> SetupScreen(
                onDone = { go(Route.Hub, false) },
                onSkip = { go(Route.Hub, false) },
            )
            Route.Server -> ServerScreen(
                onBack = { go(Route.Hub, false) },
                toast = toast,
            )
            Route.Changelog -> ChangelogScreen(
                onBack = { go(Route.Hub, false) },
                toast = toast,
            )
            Route.WhatsNew -> WhatsNewScreen(
                onDone = { go(Route.Hub, false) },
                toast = toast,
            )
            Route.Update -> UpdateScreen(
                onBack = { go(Route.Hub, false) },
                onOpenWhatsNew = { go(Route.WhatsNew, true) },
                toast = toast,
            )
        }
    }
}

/* ------------------------------------------------------------------ the routes */

private sealed interface Route {
    data object Hub : Route

    data class Section(
        val id: SectionId,
    ) : Route

    data object About : Route

    data object Developer : Route

    data object Setup : Route

    data object Server : Route

    data object Changelog : Route

    data object WhatsNew : Route

    data object Update : Route
}

/** The pages the hub opens, and the group each one sits in. */
private enum class SectionId(
    val label: String,
    val blurb: String,
    val icon: ImageVector,
    val group: String,
) {
    APPEARANCE("Appearance", "Palette, light or dark, accent colour", PebbleIcons.Palette, "Look"),
    UPLOADS("Uploads", "Host, API key, your own server", PebbleIcons.CloudUpload, "Transfers"),
    DOWNLOADS("Downloads", "Connections, speed cap, checksums", PebbleIcons.Download, "Transfers"),
    DRIVE("Google Drive", "Sign in once to upload into your own Drive", PebbleIcons.CloudDone, "Transfers"),
    LINKS("Opened links", "What happens when a link opens the app", PebbleIcons.Link, "App"),
    ACTIVITY("Activity", "Every request the app made, and what came back", PebbleIcons.Clock, "App"),
}

/* --------------------------------------------------------------------- the hub */

@Composable
private fun SettingsHub(
    context: Context,
    onOpen: (Route) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val groups = SectionId.entries.groupBy { it.group }

    val matches: (String, String) -> Boolean = { label, blurb ->
        query.isBlank() ||
            label.contains(query, ignoreCase = true) ||
            blurb.contains(query, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
    ) {
        item {
            PebbleTopBar(
                eyebrow = "Uplixa · v${BuildConfig.VERSION_NAME}",
                title = "Settings",
            )
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                PebbleTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search settings",
                    leading = PebbleIcons.Search,
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        groups.entries.forEachIndexed { groupIndex, (group, sections) ->
            val visible = sections.filter { matches(it.label, summary(it, context)) }
            if (visible.isEmpty()) return@forEachIndexed
            item(key = "group-$group") {
                PebblePopIn(index = groupIndex) {
                    Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                        PebbleGroup(header = group) {
                            visible.forEachIndexed { rowIndex, section ->
                                if (rowIndex > 0) PebbleDivider(startInset = PebbleDim.cardPad)
                                PebbleNavRow(
                                    title = section.label,
                                    subtitle = summary(section, context),
                                    icon = section.icon,
                                    chevron = true,
                                    onClick = { onOpen(Route.Section(section)) },
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }

        item {
            PebblePopIn(index = groups.size) {
                Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                    PebbleGroup(header = "About") {
                        PebbleNavRow(
                            title = "About ${Developer.APP}",
                            subtitle = "Version, licence, contributors",
                            icon = PebbleIcons.Info,
                            chevron = true,
                            onClick = { onOpen(Route.About) },
                        )
                        PebbleDivider(startInset = PebbleDim.cardPad)
                        PebbleNavRow(
                            title = "Run setup again",
                            subtitle = "The first-run pages: host, downloads, and how sharing works",
                            icon = PebbleIcons.Apps,
                            chevron = true,
                            onClick = { onOpen(Route.Setup) },
                        )
                        PebbleDivider(startInset = PebbleDim.cardPad)
                        PebbleNavRow(
                            title = "What's new",
                            subtitle = "Release notes for v${BuildConfig.VERSION_NAME}",
                            icon = PebbleIcons.RefreshClockwise,
                            chevron = true,
                            onClick = { onOpen(Route.WhatsNew) },
                        )
                        PebbleDivider(startInset = PebbleDim.cardPad)
                        PebbleNavRow(
                            title = "Build server (SSH)",
                            subtitle = "Pull a finished ROM build and send it to your host",
                            icon = PebbleIcons.Computer,
                            chevron = true,
                            onClick = { onOpen(Route.Server) },
                        )
                        PebbleDivider(startInset = PebbleDim.cardPad)
                        PebbleNavRow(
                            title = "Changelog",
                            subtitle = "Every release, newest first",
                            icon = PebbleIcons.Article,
                            chevron = true,
                            onClick = { onOpen(Route.Changelog) },
                        )
                        PebbleDivider(startInset = PebbleDim.cardPad)
                        PebbleNavRow(
                            title = "Check for updates",
                            subtitle =
                                if (Prefs.lastUpdateCheck > 0) {
                                    "Last checked ${com.uplixam3e.core.Fmt.ago(Prefs.lastUpdateCheck)}"
                                } else {
                                    "Reads the project's GitHub releases"
                                },
                            icon = PebbleIcons.Download,
                            chevron = true,
                            onClick = { onOpen(Route.Update) },
                        )
                        PebbleDivider(startInset = PebbleDim.cardPad)
                        PebbleNavRow(
                            title = "Developer",
                            subtitle = "${Developer.NAME} · @${Developer.CHANNEL}",
                            icon = PebbleIcons.Person,
                            chevron = true,
                            onClick = { onOpen(Route.Developer) },
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Made by ${Developer.NAME} · ${Developer.LICENSE}",
                        style = PebbleType.caption,
                        color = pebble.muted,
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private fun summary(
    section: SectionId,
    context: Context,
): String =
    when (section) {
        SectionId.APPEARANCE -> "${PaletteId.fromKey(Prefs.palette).label} · ${ThemeMode.fromKey(Prefs.themeMode).label}"
        SectionId.UPLOADS -> {
            val host = Providers.get(Prefs.provider)
            "${host?.name ?: "No host"} · ${host?.limit ?: ""}"
        }
        SectionId.DOWNLOADS ->
            "${Prefs.parts} connection(s) · ${Prefs.concurrent} at once" +
                if (Prefs.wifiOnly) " · Wi-Fi only" else ""
        SectionId.DRIVE -> "Through Android's picker — no sign-in"
        SectionId.LINKS -> if (Prefs.autoLink) "Download as soon as a link opens" else "Only fill the field in"
        SectionId.ACTIVITY -> "${Logs.lines.value.size} lines"
    }

/* ------------------------------------------------------------- a section page */

@Composable
private fun SectionPage(
    id: SectionId,
    toast: (String, ToastTone) -> Unit,
    onBack: () -> Unit,
) {
    // A section is a page over the hub: no bar under it.
    OverlayScope()

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
    ) {
        item {
            PebbleTopBar(
                eyebrow = id.group,
                title = id.label,
                onBack = onBack,
            )
        }
        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                when (id) {
                    SectionId.APPEARANCE -> AppearanceSection(toast)
                    SectionId.UPLOADS -> UploadsSection(toast)
                    SectionId.DOWNLOADS -> DownloadsSection()
                    SectionId.DRIVE -> DriveSection(toast)
                    SectionId.LINKS -> LinksSection()
                    SectionId.ACTIVITY -> ActivitySection(toast)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/* ------------------------------------------------------------------ appearance */

@Composable
private fun AppearanceSection(toast: (String, ToastTone) -> Unit) {
    val context = LocalContext.current
    val pal = pebble
    val modes = ThemeMode.entries
    Column {
        PebbleGroup(
            header = "Mode",
            footer = ThemeMode.fromKey(Prefs.themeMode).blurb,
        ) {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                PebbleSegmented(
                    options = modes.map { it.label },
                    selected = modes.indexOf(ThemeMode.fromKey(Prefs.themeMode)).coerceAtLeast(0),
                    onSelect = { Prefs.themeMode = modes[it].key },
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        PebbleGroup(
            header = "Palette",
            footer = "Every palette has a light, a dark and a true-black room; the mode above picks which one you see.",
        ) {
            Column(Modifier.padding(horizontal = PebbleDim.cardPad, vertical = 6.dp)) {
                PaletteId.entries.filter { it != PaletteId.DYNAMIC || android.os.Build.VERSION.SDK_INT >= 31 }.forEach { id ->
                    val preview = UplixaPalettes.forPalette(id, dark = pal.dark)
                    val selected = id == PaletteId.fromKey(Prefs.palette)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PebbleDim.panel))
                            .clickable { Prefs.palette = id.key }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Swatch(preview.accent)
                            Swatch(preview.card)
                            Swatch(preview.bg)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(id.label, style = PebbleType.row, color = pal.ink, maxLines = 1)
                            Text(
                                id.blurb,
                                style = PebbleType.body,
                                color = pal.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) PebbleBadge("In force")
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        PebbleGroup(header = "Accent") {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                // Equal shares of the row: eight dots at a fixed size overflowed, and the last one
                // was squeezed thin against the edge.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Accents.all.forEach { accent ->
                        val color =
                            if (accent.hex == null) {
                                pal.accent
                            } else {
                                UplixaPalettes.hex(accent.hex) ?: pal.accent
                            }
                        val chosen = accent.key == Prefs.accent
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(color)
                                .then(if (chosen) Modifier.border(2.dp, pal.ink, CircleShape) else Modifier)
                                .clickable { Prefs.accent = accent.key },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "The accent tints the page a little, not just the buttons.",
                    style = PebbleType.caption,
                    color = pal.muted,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        PebbleGroup(
            header = "Launcher icon",
            footer = "Six rooms for the same glyph. The launcher may take a moment to show the new one.",
        ) {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LauncherIcon.entries.forEach { icon ->
                        val chosen = icon.key == Prefs.iconStyle
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(46.dp)
                                    // The real thing, not a swatch: the field, the glyph, the squircle
                                    // the launcher will put on the home screen.
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color(android.graphics.Color.parseColor(icon.field)))
                                    .then(
                                        if (chosen) {
                                            Modifier.border(2.dp, pal.ink, RoundedCornerShape(13.dp))
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable {
                                        val ok = applyLauncherIcon(context, icon)
                                        toast(
                                            if (ok) "Icon set to ${icon.label}" else "Could not change the icon",
                                            if (ok) ToastTone.Ok else ToastTone.Bad,
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter =
                                        painterResource(
                                            if (icon.lightGlyph) {
                                                R.drawable.ic_launcher_foreground_light
                                            } else {
                                                R.drawable.ic_launcher_foreground
                                            },
                                        ),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                icon.label,
                                style = PebbleType.tab,
                                color = if (chosen) pal.ink else pal.muted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // A live preview: the same card, in the room the settings above just chose.
        PebbleGroup(header = "Preview") {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(PebbleDim.tile))
                            .background(pal.soft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(PebbleIcons.CloudUpload, null, tint = pal.accentDeep, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Uplixa-1.0.0.apk", style = PebbleType.row, color = pal.ink, maxLines = 1)
                        Text("2.4 MB of 6.1 MB · 1.8 MB/s", style = PebbleType.body, color = pal.muted, maxLines = 1)
                    }
                    PebbleBadge("39%")
                }
                Spacer(Modifier.height(12.dp))
                PebblePill(text = "Copy link", onClick = {}, selected = true, icon = PebbleIcons.ContentCopy)
            }
        }
    }
}

@Composable
private fun Swatch(color: Color) {
    Box(
        Modifier
            .size(width = 12.dp, height = 30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color),
    )
}

/* --------------------------------------------------------------------- uploads */

@Composable
private fun UploadsSection(toast: (String, ToastTone) -> Unit) {
    val pal = pebble
    var tokenDraft by remember { mutableStateOf(Prefs.token) }
    var serverDraft by remember { mutableStateOf(Prefs.server) }
    val host = Providers.get(Prefs.provider)

    Column {
        PebbleGroup(
            header = "Host",
            footer = "Only hosts that take a gigabyte or more are listed.",
        ) {
            Providers.groups.forEach { (category, hosts) ->
                Column(Modifier.padding(horizontal = PebbleDim.cardPad, vertical = 6.dp)) {
                    Text(category, style = PebbleType.label, color = pal.muted)
                }
                hosts.forEach { item ->
                    val selected = item.id == Prefs.provider
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { Prefs.provider = item.id }
                            .padding(horizontal = PebbleDim.cardPad, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (selected) pal.accent else pal.seg),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = PebbleType.row, color = pal.ink, maxLines = 1)
                            Text(item.limit, style = PebbleType.body, color = pal.muted, maxLines = 1)
                        }
                        if (item.needsKey) Icon(PebbleIcons.Key, null, tint = pal.muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        PebbleGroup(
            header = if (host?.needsKey == true) "API key" else "Token",
            footer =
                when {
                    host?.needsKey == true -> "${host.name} refuses every upload without a key."
                    host?.mode == com.uplixam3e.net.HostMode.CUSTOM -> "Your server takes a multipart POST with a field called file."
                    else -> "Optional. A token keeps uploads on your own account."
                },
        ) {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                PebbleTextField(
                    value = tokenDraft,
                    onValueChange = { tokenDraft = it },
                    placeholder = "Paste the key",
                    leading = PebbleIcons.Key,
                )
                Spacer(Modifier.height(10.dp))
                PebbleSecondaryButton(
                    text = "Save key",
                    icon = PebbleIcons.Check,
                    onClick = {
                        Prefs.token = tokenDraft
                        toast("Key saved", ToastTone.Ok)
                    },
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        PebbleGroup(header = "Your own server") {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                PebbleTextField(
                    value = serverDraft,
                    onValueChange = { serverDraft = it },
                    placeholder = "https://files.example.com/upload",
                    leading = PebbleIcons.Storage,
                )
                Spacer(Modifier.height(10.dp))
                PebbleSecondaryButton(
                    text = "Save server",
                    icon = PebbleIcons.Check,
                    onClick = {
                        Prefs.server = serverDraft
                        toast("Server saved", ToastTone.Ok)
                    },
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        PebbleGroup(
            header = "Share panel",
            footer = "The panel opens over whatever app you shared from. Its host row can sit at either end.",
        ) {
            PebbleToggleRow(
                icon = PebbleIcons.SwapVert,
                title = "Host row at the foot of the panel",
                subtitle = "On puts every host under your thumb; off puts it under the title.",
                checked = Prefs.panelHostsBottom,
                onCheckedChange = { Prefs.panelHostsBottom = it },
            )
        }
        Spacer(Modifier.height(16.dp))

        PebbleGroup(header = "Behaviour") {
            PebbleToggleRow(
                icon = PebbleIcons.ContentCopy,
                title = "Copy the link when an upload finishes",
                subtitle = "The link is on the clipboard before you switch apps.",
                checked = Prefs.autoCopy,
                onCheckedChange = { Prefs.autoCopy = it },
            )
        }
    }
}

/* --------------------------------------------------------------------- downloads */

@Composable
private fun DownloadsSection() {
    val pal = pebble
    val partOptions = listOf(1, 4, 8, 16)
    val concurrentOptions = listOf(1, 2, 3, 5)
    val speedOptions = listOf(0, 512, 1024, 2048)

    Column {
        PebbleGroup(
            header = "Connections",
            footer = "One connection is the most reliable path. Several beat a host that throttles a single stream; hosts that refuse parts fall back on their own.",
        ) {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Text("Parts per file", style = PebbleType.row, color = pal.ink)
                Spacer(Modifier.height(10.dp))
                PebbleSegmented(
                    options = partOptions.map { if (it == 1) "1 (off)" else "$it" },
                    selected = partOptions.indexOf(Prefs.parts).coerceAtLeast(0),
                    onSelect = { Prefs.parts = partOptions[it] },
                )
                Spacer(Modifier.height(16.dp))
                Text("Downloads at once", style = PebbleType.row, color = pal.ink)
                Spacer(Modifier.height(10.dp))
                PebbleSegmented(
                    options = concurrentOptions.map { "$it" },
                    selected = concurrentOptions.indexOf(Prefs.concurrent).coerceAtLeast(0),
                    onSelect = { Prefs.concurrent = concurrentOptions[it] },
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        PebbleGroup(
            header = "Limits",
            footer = "The speed cap is shared by every part of every download, so the total is what you set.",
        ) {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Text("Speed cap", style = PebbleType.row, color = pal.ink)
                Spacer(Modifier.height(10.dp))
                PebbleSegmented(
                    options = speedOptions.map {
                        when (it) {
                            0 -> "Off"
                            512 -> "512 KB"
                            1024 -> "1 MB"
                            else -> "2 MB"
                        }
                    },
                    selected = speedOptions.indexOf(Prefs.speedKb).coerceAtLeast(0),
                    onSelect = { Prefs.speedKb = speedOptions[it] },
                )
            }
            PebbleDivider()
            PebbleToggleRow(
                icon = PebbleIcons.Wifi,
                title = "Wi-Fi only",
                subtitle = "Refuses to download over mobile data, and says so on the row.",
                checked = Prefs.wifiOnly,
                onCheckedChange = { Prefs.wifiOnly = it },
            )
            PebbleDivider()
            PebbleToggleRow(
                icon = PebbleIcons.CheckCircle,
                title = "Verify with SHA-256",
                subtitle = "Hashes the finished file, so a corrupt download is provable.",
                checked = Prefs.checksum,
                onCheckedChange = { Prefs.checksum = it },
            )
        }
    }
}

/* ------------------------------------------------------------------------ links */

@Composable
private fun LinksSection() {
    val pal = pebble
    Column {
        PebbleGroup(
            header = "Opened links",
            footer = "Uplixa declares the VIEW filters without autoVerify, so it is only ever a candidate in Android's chooser — never the silent handler of every link.",
        ) {
            PebbleToggleRow(
                icon = PebbleIcons.Link,
                title = "Download as soon as a link opens Uplixa",
                subtitle = "Off means the link is only filled into the field, and you press Download.",
                checked = Prefs.autoLink,
                onCheckedChange = { Prefs.autoLink = it },
            )
        }
    }
}

/* --------------------------------------------------------------------- activity */

@Composable
private fun ActivitySection(toast: (String, ToastTone) -> Unit) {
    val context = LocalContext.current
    val lines by Logs.lines.collectAsStateWithLifecycle()
    val pal = pebble

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PebblePill(
                text = "Copy",
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Uplixa log", Logs.text()))
                    toast("Log copied", ToastTone.Ok)
                },
                icon = PebbleIcons.ContentCopy,
            )
            Spacer(Modifier.width(8.dp))
            PebblePill(text = "Clear", onClick = { Logs.clear() }, icon = PebbleIcons.Trash)
        }
        Spacer(Modifier.height(10.dp))
        PebbleCard {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                if (lines.isEmpty()) {
                    Text("Nothing yet.", style = PebbleType.body, color = pal.muted)
                } else {
                    lines.reversed().take(120).forEach { line ->
                        Text(
                            line,
                            style = PebbleType.caption,
                            color = pal.ink,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/* ----------------------------------------------------------------------- drive */

/**
 * Google Drive, without a Google sign-in.
 *
 * The upload is written into a document the user picks in Android's own file picker, so the Drive
 * app performs the write with the permission the user granted. Uplixa never receives a token, never
 * calls Google's API and has no client id to leak — which is also why nothing here can put an
 * account at risk.
 */
@Composable
private fun DriveSection(toast: (String, ToastTone) -> Unit) {
    val pal = pebble
    Column {
        PebbleGroup(
            header = "How it works",
            footer = "Nothing is signed in, so there is nothing to sign out of.",
        ) {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Text("Drive is written through Android's picker", style = PebbleType.row, color = pal.ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Choose Google Drive as the host, pick a file, and Android asks where in Drive to " +
                        "put it. The Drive app does the writing with the permission you gave it in that " +
                        "one dialog — Uplixa never sees your account, your token or your other files.",
                    style = PebbleType.body,
                    color = pal.muted,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PebbleBadge("No sign-in")
                    PebbleBadge("No client id")
                    PebbleBadge("Your own folder")
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        PebbleGroup(
            header = "Why not sign in",
            footer = "Google's OAuth policy for mobile apps asks that account access go through Play " +
                "Services sign-in. A sideloaded app that ships its own OAuth client would sit outside " +
                "that policy, and the risk of that falls on an account. The picker has no such risk.",
        ) {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Text(
                    "A token is a key to an account. A picked folder is a key to one file.",
                    style = PebbleType.row,
                    color = pal.ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "That is the whole reason this page looks different from the others: the safer " +
                        "path is also the shorter one.",
                    style = PebbleType.body,
                    color = pal.muted,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        PebbleSecondaryButton(
            text = "Set Drive as the host",
            icon = PebbleIcons.CloudDone,
            onClick = {
                Prefs.provider = "gdrive"
                toast("Uploads now go to Drive", ToastTone.Ok)
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
