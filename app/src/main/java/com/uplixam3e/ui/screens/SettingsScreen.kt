package com.uplixam3e.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uplixam3e.BuildConfig
import com.uplixam3e.core.Fmt
import com.uplixam3e.core.Logs
import com.uplixam3e.core.Prefs
import com.uplixam3e.net.Drive
import com.uplixam3e.net.DriveAuth
import com.uplixam3e.net.Providers
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleDivider
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebbleNavRow
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebblePrimaryButton
import com.uplixam3e.ui.pebble.PebbleRoundButton
import com.uplixam3e.ui.pebble.PebbleSecondaryButton
import com.uplixam3e.ui.pebble.PebbleSectionLabel
import com.uplixam3e.ui.pebble.PebbleSegmented
import com.uplixam3e.ui.pebble.PebbleTextField
import com.uplixam3e.ui.pebble.PebbleToggleRow
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.Accents
import com.uplixam3e.ui.theme.PaletteId
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.ThemeMode
import com.uplixam3e.ui.theme.UplixaPalettes
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The settings hub's sections, each a page of its own. */
private enum class Section(
    val label: String,
    val blurb: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    APPEARANCE("Appearance", "Palette, light or dark, accent colour", PebbleIcons.Palette),
    UPLOADS("Uploads", "Host, API key, your own server", PebbleIcons.CloudUpload),
    DRIVE("Google Drive", "Sign in once to upload into your own Drive", PebbleIcons.CloudDone),
    DOWNLOADS("Downloads", "Connections, speed cap, checksums", PebbleIcons.Download),
    LINKS("Opened links", "What happens when a link opens the app", PebbleIcons.Link),
    ACTIVITY("Activity", "Every request the app made, and what came back", PebbleIcons.Clock),
    ABOUT("About", "Version, licence and credits", PebbleIcons.Info),
}

/**
 * Settings: a hub of seven focused pages rather than one long scroll.
 *
 * Each page is one subject, and its rows say what the setting *does*, not just what it is called —
 * "Wi-Fi only" without "refuses mobile data" leaves the user guessing at the one thing they came to
 * change.
 */
@Composable
fun SettingsScreen(toast: (String, ToastTone) -> Unit) {
    val context = LocalContext.current
    val tick by Prefs.version.collectAsStateWithLifecycle()
    var section by remember { mutableStateOf<Section?>(null) }

    val current = section
    if (current == null) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
        ) {
            item { PebbleTopBar(eyebrow = "Uplixa M3e", title = "Settings") }
            item {
                Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                    PebbleCard {
                        Section.entries.forEachIndexed { index, entry ->
                            if (index > 0) PebbleDivider(startInset = PebbleDim.cardPad)
                            PebbleNavRow(
                                title = entry.label,
                                subtitle = summary(entry, context),
                                icon = entry.icon,
                                chevron = true,
                                onClick = { section = entry },
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
        ) {
            item {
                PebbleTopBar(
                    eyebrow = "Settings",
                    title = current.label,
                    onBack = { section = null },
                )
            }
            item {
                Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                    when (current) {
                        Section.APPEARANCE -> AppearanceSection()
                        Section.UPLOADS -> UploadsSection(toast)
                        Section.DRIVE -> DriveSection(toast)
                        Section.DOWNLOADS -> DownloadsSection()
                        Section.LINKS -> LinksSection()
                        Section.ACTIVITY -> ActivitySection(toast)
                        Section.ABOUT -> AboutSection()
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

private fun summary(
    section: Section,
    context: Context,
): String =
    when (section) {
        Section.APPEARANCE ->
            "${PaletteId.fromKey(Prefs.palette).label} · ${ThemeMode.fromKey(Prefs.themeMode).label}"
        Section.UPLOADS -> {
            val host = Providers.get(Prefs.provider)
            "${host?.name ?: "No host"} · ${host?.limit ?: ""}"
        }
        Section.DRIVE ->
            if (Drive.connected(context)) {
                "Signed in as ${Drive.account(context).ifEmpty { "your account" }}"
            } else {
                "Not signed in"
            }
        Section.DOWNLOADS ->
            "${Prefs.parts} connection(s) · ${Prefs.concurrent} at once" +
                if (Prefs.wifiOnly) " · Wi-Fi only" else ""
        Section.LINKS -> if (Prefs.autoLink) "Download as soon as a link opens" else "Only fill the field in"
        Section.ACTIVITY -> "${Logs.lines.value.size} lines"
        Section.ABOUT -> "${BuildConfig.VERSION_NAME} · GPL-3.0"
    }

/* ------------------------------------------------------------------ appearance */

@Composable
private fun AppearanceSection() {
    val pal = pebble
    val modes = ThemeMode.entries
    Column {
        PebbleSectionLabel("Mode")
        PebbleCard {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                PebbleSegmented(
                    options = modes.map { it.label },
                    selected = modes.indexOf(ThemeMode.fromKey(Prefs.themeMode)),
                    onSelect = { Prefs.themeMode = modes[it].key },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    ThemeMode.fromKey(Prefs.themeMode).blurb,
                    style = PebbleType.caption,
                    color = pal.muted,
                )
            }
        }
        Spacer(Modifier.height(18.dp))

        PebbleSectionLabel("Palette")
        PebbleCard {
            Column(Modifier.padding(horizontal = PebbleDim.cardPad, vertical = 8.dp)) {
                PaletteId.entries.forEach { id ->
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
                        if (selected) {
                            PebbleBadge("In force")
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        PebbleSectionLabel("Accent")
        PebbleCard {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (chosen) {
                                        Modifier.border(2.dp, pal.ink, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { Prefs.accent = accent.key },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "The accent tints the page a little, not just the buttons: at 0% the room stops changing, at 18% every card takes the colour and stops being Pebble's.",
                    style = PebbleType.caption,
                    color = pal.muted,
                )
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
        PebbleSectionLabel("Host")
        PebbleCard {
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
                        if (item.needsKey) {
                            Icon(PebbleIcons.Key, null, tint = pal.muted)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        PebbleSectionLabel(if (host?.needsKey == true) "API key" else "Token")
        PebbleCard {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Text(
                    text =
                        when {
                            host?.needsKey == true -> "${host.name} refuses every upload without a key."
                            host?.mode == com.uplixam3e.net.HostMode.CUSTOM -> "Your server takes a multipart POST with a field called file."
                            else -> "Optional. A token keeps uploads on your own account."
                        },
                    style = PebbleType.body,
                    color = pal.muted,
                )
                Spacer(Modifier.height(10.dp))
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
        Spacer(Modifier.height(18.dp))

        PebbleSectionLabel("Your own server")
        PebbleCard {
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
        Spacer(Modifier.height(18.dp))

        PebbleSectionLabel("Behaviour")
        PebbleCard {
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

/* ----------------------------------------------------------------------- drive */

@Composable
private fun DriveSection(toast: (String, ToastTone) -> Unit) {
    val context = LocalContext.current
    val pal = pebble
    val scope = rememberCoroutineScope()
    var clientIdDraft by remember { mutableStateOf(Drive.clientId(context)) }
    var secretDraft by remember { mutableStateOf(Drive.clientSecret(context)) }
    var busy by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(Drive.connected(context)) }

    Column {
        PebbleSectionLabel("Account")
        PebbleCard {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                if (connected) {
                    Text("Signed in", style = PebbleType.row, color = pal.ink)
                    Text(
                        Drive.account(context).ifEmpty { "An account is connected." },
                        style = PebbleType.body,
                        color = pal.muted,
                    )
                    Spacer(Modifier.height(12.dp))
                    PebbleSecondaryButton(
                        text = "Sign out",
                        icon = PebbleIcons.Logout,
                        onClick = {
                            Drive.signOut(context)
                            connected = false
                            toast("Signed out of Drive", ToastTone.Plain)
                        },
                    )
                } else {
                    Text(
                        "Signing in uses a Desktop-app OAuth client, because Google no longer allows the loopback flow on Android clients. Create one in the Google Cloud console, add this redirect URI, then paste its id here.",
                        style = PebbleType.body,
                        color = pal.muted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "http://127.0.0.1:${DriveAuth.PRIMARY_PORT}",
                        style = PebbleType.caption,
                        color = pal.accentDeep,
                    )
                    Spacer(Modifier.height(12.dp))
                    PebbleTextField(
                        value = clientIdDraft,
                        onValueChange = { clientIdDraft = it },
                        placeholder = "OAuth client id",
                        leading = PebbleIcons.Key,
                    )
                    Spacer(Modifier.height(8.dp))
                    PebbleTextField(
                        value = secretDraft,
                        onValueChange = { secretDraft = it },
                        placeholder = "Client secret (if Google issued one)",
                        leading = PebbleIcons.Lock,
                    )
                    Spacer(Modifier.height(12.dp))
                    PebblePrimaryButton(
                        text = if (busy) "Waiting for the browser…" else "Sign in with Google",
                        icon = PebbleIcons.Person,
                        enabled = !busy && clientIdDraft.isNotBlank(),
                        onClick = {
                            val id = clientIdDraft.trim()
                            Drive.saveClient(context, id, secretDraft.trim())
                            busy = true
                            scope.launch {
                                val error =
                                    withContext(Dispatchers.IO) {
                                        val auth = DriveAuth()
                                        val redirect =
                                            runCatching { auth.start() }.getOrElse {
                                                return@withContext "Could not listen on the loopback port: ${it.message}"
                                            }
                                        val verifier = Drive.newVerifier()
                                        val state = java.util.UUID.randomUUID().toString()
                                        val url = Drive.authUrl(id, redirect, Drive.challenge(verifier), state)
                                        withContext(Dispatchers.Main) {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        }
                                        val code = auth.await(180_000)
                                        auth.stop()
                                        if (code.isEmpty()) {
                                            auth.error().ifEmpty { "No code came back from Google" }
                                        } else {
                                            Drive.exchangeCode(
                                                context = context,
                                                clientId = id,
                                                secret = secretDraft.trim(),
                                                code = code,
                                                verifier = verifier,
                                                redirectUri = redirect,
                                            )
                                        }
                                    }
                                busy = false
                                if (error.isEmpty()) {
                                    connected = true
                                    toast("Signed in to Drive", ToastTone.Ok)
                                } else {
                                    toast(error, ToastTone.Bad)
                                }
                            }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "Scope: drive.file — the app can only see and change files it created itself.",
            style = PebbleType.caption,
            color = pal.muted,
        )
    }
}

/* ------------------------------------------------------------------- downloads */

@Composable
private fun DownloadsSection() {
    val pal = pebble
    val partOptions = listOf(1, 4, 8, 16)
    val concurrentOptions = listOf(1, 2, 3, 5)
    val speedOptions = listOf(0, 512, 1024, 2048)

    Column {
        PebbleSectionLabel("Connections")
        PebbleCard {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Text(
                    "Parts per file",
                    style = PebbleType.row,
                    color = pal.ink,
                )
                Text(
                    "One connection is the most reliable path. Several beat a host that throttles a single stream; hosts that refuse parts fall back on their own.",
                    style = PebbleType.body,
                    color = pal.muted,
                )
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
        Spacer(Modifier.height(18.dp))

        PebbleSectionLabel("Limits")
        PebbleCard {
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
                Spacer(Modifier.height(6.dp))
                Text(
                    "Shared by every part of every download, so the total is what you set.",
                    style = PebbleType.caption,
                    color = pal.muted,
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

/* ----------------------------------------------------------------------- links */

@Composable
private fun LinksSection() {
    val pal = pebble
    Column {
        PebbleSectionLabel("Opened links")
        PebbleCard {
            PebbleToggleRow(
                icon = PebbleIcons.Link,
                title = "Download as soon as a link opens Uplixa",
                subtitle = "Off means the link is only filled into the field, and you press Download.",
                checked = Prefs.autoLink,
                onCheckedChange = { Prefs.autoLink = it },
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Uplixa declares the VIEW filters without autoVerify, so it is only ever a candidate in Android's chooser — never the silent handler of every link.",
            style = PebbleType.caption,
            color = pal.muted,
        )
    }
}

/* -------------------------------------------------------------------- activity */

@Composable
private fun ActivitySection(toast: (String, ToastTone) -> Unit) {
    val context = LocalContext.current
    val lines by Logs.lines.collectAsStateWithLifecycle()
    val pal = pebble

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PebbleSectionLabel("Log", Modifier.weight(1f))
            PebblePill(
                "Copy",
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Uplixa log", Logs.text()))
                    toast("Log copied", ToastTone.Ok)
                },
                icon = PebbleIcons.ContentCopy,
            )
            Spacer(Modifier.width(8.dp))
            PebblePill(
                "Clear",
                onClick = { Logs.clear() },
                icon = PebbleIcons.Trash,
            )
        }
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

/* ----------------------------------------------------------------------- about */

@Composable
private fun AboutSection() {
    val pal = pebble
    Column {
        PebbleSectionLabel("Uplixa M3e")
        PebbleCard {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Text("Version ${BuildConfig.VERSION_NAME}", style = PebbleType.row, color = pal.ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Upload to twelve free hosts, download straight from a link, and share from any app. " +
                        "Built natively in Kotlin, drawn in Pebble's design language.",
                    style = PebbleType.body,
                    color = pal.muted,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PebbleBadge("Kotlin")
                    PebbleBadge("Compose")
                    PebbleBadge("No SDKs")
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        PebbleSectionLabel("Credits")
        PebbleCard {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Text("Design language and icons: PebbleTube", style = PebbleType.body, color = pal.ink)
                Text("Typeface: OneGit Sans", style = PebbleType.body, color = pal.ink)
                Text("Icons: Material Symbols Rounded (Apache 2.0)", style = PebbleType.body, color = pal.ink)
                Text("Licence: GPL-3.0", style = PebbleType.body, color = pal.ink)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "Sizes shown are decimal-free: 1 KB is 1024 bytes, the way Android counts them.",
            style = PebbleType.caption,
            color = pal.muted,
        )
        Spacer(Modifier.height(6.dp))
        Text(Fmt.size(1_048_576), style = PebbleType.caption, color = pal.muted)
    }
}
