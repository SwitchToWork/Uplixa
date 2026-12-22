package com.uplixam3e.ui.screens

import android.content.ClipData
import android.graphics.BitmapFactory
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uplixam3e.BuildConfig
import com.uplixam3e.R
import com.uplixam3e.core.Developer
import com.uplixam3e.core.TelegramDirectory
import com.uplixam3e.core.TelegramInfo
import com.uplixam3e.ui.pebble.CookieTile
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.OverlayScope
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDialog
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleDivider
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebbleNavRow
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebbleSectionLabel
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

/**
 * About: what this app is, who made it, and every way to reach them.
 *
 * The order is deliberate and follows Pebble's: the app first (a name and a version you can
 * quote in a bug report), then the two Telegram rooms, then the person, then the project, then the
 * licence and the device. Nothing here needs the app to be online — every line is already in it.
 */
@Composable
fun AboutScreen(
    onBack: (() -> Unit)?,
    onOpenDeveloper: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenChangelog: () -> Unit,
    toast: (String, ToastTone) -> Unit,
) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    var dialog by remember { mutableStateOf<AboutDialog?>(null) }
    val open: (String) -> Unit = { link -> runCatching { uri.openUri(link) } }

    // A page over the tabs: the bar steps aside while it is open.
    OverlayScope()

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
    ) {
        item {
            PebbleTopBar(
                eyebrow = "Settings",
                title = "About",
                onBack = onBack,
                actions = {
                    PebblePill(
                        text = "Copy",
                        onClick = {
                            copyToClipboard(context, Developer.details())
                            toast("Developer details copied", ToastTone.Ok)
                        },
                        icon = PebbleIcons.ContentCopy,
                    )
                },
            )
        }

        item { AboutHeader() }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                TelegramCard(
                    handle = Developer.CHANNEL,
                    label = "Channel",
                    blurb = "Releases, screenshots and what is next.",
                    onJoin = { open(Developer.CHANNEL_URL) },
                )
                Spacer(Modifier.height(10.dp))
                TelegramCard(
                    handle = Developer.GROUP,
                    label = "Support group",
                    blurb = "Ask a question, report a broken host.",
                    onJoin = { open(Developer.GROUP_URL) },
                )
                Spacer(Modifier.height(18.dp))
            }
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                PebbleSectionLabel("Creator")
                PebbleCard {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { open(Developer.GROUP_URL) }
                            .padding(horizontal = PebbleDim.cardPad, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar()
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Developer.NAME, style = PebbleType.row, color = pebble.ink, maxLines = 1)
                            Text(
                                Developer.ROLE,
                                style = PebbleType.body,
                                color = pebble.muted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(PebbleIcons.ChatBubble, null, tint = pebble.muted, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(18.dp))

                PebbleSectionLabel("App")
                PebbleCard {
                    PebbleNavRow(
                        title = "Developer",
                        subtitle = "The person behind it, and every way to reach them",
                        icon = PebbleIcons.Person,
                        chevron = true,
                        onClick = onOpenDeveloper,
                    )
                    PebbleDivider(startInset = PebbleDim.cardPad)
                    PebbleNavRow(
                        title = "Changelog",
                        subtitle = "Every release the app has had",
                        icon = PebbleIcons.Article,
                        chevron = true,
                        onClick = onOpenChangelog,
                    )
                    PebbleDivider(startInset = PebbleDim.cardPad)
                    PebbleNavRow(
                        title = "What's new",
                        subtitle = "Release notes for ${BuildConfig.VERSION_NAME}",
                        icon = PebbleIcons.RefreshClockwise,
                        chevron = true,
                        onClick = onOpenWhatsNew,
                    )
                    PebbleDivider(startInset = PebbleDim.cardPad)
                    PebbleNavRow(
                        title = "Device",
                        subtitle = "${Build.MANUFACTURER} ${Build.MODEL}",
                        icon = PebbleIcons.Apps,
                        chevron = true,
                        onClick = { dialog = AboutDialog.DEVICE },
                    )
                }
                Spacer(Modifier.height(18.dp))

                PebbleSectionLabel("Contact")
                PebbleCard {
                    PebbleNavRow(
                        title = "Telegram",
                        subtitle = "@${Developer.CHANNEL}",
                        icon = PebbleIcons.ChatBubble,
                        chevron = true,
                        onClick = { open(Developer.CHANNEL_URL) },
                    )
                    PebbleDivider(startInset = PebbleDim.cardPad)
                    PebbleNavRow(
                        title = "Owned by",
                        subtitle = Developer.OWNER,
                        icon = PebbleIcons.Person,
                        chevron = true,
                        onClick = { open(Developer.GITHUB) },
                    )
                    PebbleDivider(startInset = PebbleDim.cardPad)
                    PebbleNavRow(
                        title = "Website",
                        subtitle = Developer.WEBSITE_LABEL,
                        icon = PebbleIcons.Globe,
                        chevron = true,
                        onClick = { open(Developer.WEBSITE) },
                    )
                    PebbleDivider(startInset = PebbleDim.cardPad)
                    PebbleNavRow(
                        title = "GitHub",
                        subtitle = "Source, issues and pull requests",
                        icon = PebbleIcons.Code,
                        chevron = true,
                        onClick = { open(Developer.GITHUB) },
                    )
                }
                Spacer(Modifier.height(18.dp))

                PebbleSectionLabel("Legal")
                PebbleCard {
                    PebbleNavRow(
                        title = "Licence",
                        subtitle = Developer.LICENSE,
                        icon = PebbleIcons.Article,
                        chevron = true,
                        onClick = { open(Developer.LICENSE_URL) },
                    )
                    PebbleDivider(startInset = PebbleDim.cardPad)
                    PebbleNavRow(
                        title = "Notices",
                        subtitle = "What this app is built on",
                        icon = PebbleIcons.Info,
                        chevron = true,
                        onClick = { dialog = AboutDialog.NOTICES },
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "${Developer.APP} · v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${Developer.LICENSE}",
                    style = PebbleType.caption,
                    color = pebble.muted,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    when (dialog) {
        AboutDialog.NOTICES -> PebbleDialog(
            title = "Notices",
            body = NOTICES,
            confirmText = "Close",
            onConfirm = { dialog = null },
            onDismiss = { dialog = null },
            dismissText = null,
        )
        AboutDialog.DEVICE -> PebbleDialog(
            title = "Device",
            body = deviceLine(context),
            confirmText = "Copy",
            onConfirm = {
                copyToClipboard(context, deviceLine(context))
                toast("Device details copied", ToastTone.Ok)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }
}

/**
 * Developer: the person, their rooms, and what the app is made of — with one button that copies all
 * of it, because the first thing anyone asks in a support chat is "which build, and where do I find
 * you".
 */
@Composable
fun DeveloperScreen(
    onBack: () -> Unit,
    toast: (String, ToastTone) -> Unit,
) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val open: (String) -> Unit = { link -> runCatching { uri.openUri(link) } }

    OverlayScope()

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
    ) {
        item {
            PebbleTopBar(
                eyebrow = "About",
                title = "Developer",
                onBack = onBack,
                actions = {
                    PebblePill(
                        text = "Copy",
                        onClick = {
                            copyToClipboard(context, Developer.details())
                            toast("Details copied", ToastTone.Ok)
                        },
                        icon = PebbleIcons.ContentCopy,
                    )
                },
            )
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                PebbleCard {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PebbleDim.cardPad, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Avatar(size = 64.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(Developer.NAME, style = PebbleType.title, color = pebble.ink)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            Developer.ROLE,
                            style = PebbleType.body,
                            color = pebble.muted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PebbleBadge("Owner · ${Developer.OWNER}")
                            PebbleBadge("v${BuildConfig.VERSION_NAME}")
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))

                PebbleSectionLabel("Rooms")
                PebbleCard {
                    PebbleNavRow(
                        title = "Channel",
                        subtitle = "@${Developer.CHANNEL} · releases and screenshots",
                        icon = PebbleIcons.ChatBubble,
                        chevron = true,
                        onClick = { open(Developer.CHANNEL_URL) },
                    )
                    PebbleDivider(startInset = PebbleDim.cardPad)
                    PebbleNavRow(
                        title = "Support group",
                        subtitle = "@${Developer.GROUP} · questions and bug reports",
                        icon = PebbleIcons.Chat,
                        chevron = true,
                        onClick = { open(Developer.GROUP_URL) },
                    )
                    PebbleDivider(startInset = PebbleDim.cardPad)
                    PebbleNavRow(
                        title = "GitHub",
                        subtitle = Developer.WEBSITE_LABEL,
                        icon = PebbleIcons.Code,
                        chevron = true,
                        onClick = { open(Developer.GITHUB) },
                    )
                }
                Spacer(Modifier.height(18.dp))

                PebbleSectionLabel("Built with")
                PebbleCard {
                    Developer.stack.forEachIndexed { index, (label, value) ->
                        if (index > 0) PebbleDivider(startInset = PebbleDim.cardPad)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PebbleDim.cardPad, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, style = PebbleType.body, color = pebble.muted, modifier = Modifier.weight(1f))
                            Text(value, style = PebbleType.row, color = pebble.ink, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))

                PebblePill(
                    text = "Copy all details",
                    onClick = {
                        copyToClipboard(context, Developer.details())
                        toast("Developer details copied", ToastTone.Ok)
                    },
                    selected = true,
                    icon = PebbleIcons.ContentCopy,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "Bugs and host breakages are best reported in the support group, with the build number above.",
                    style = PebbleType.caption,
                    color = pebble.muted,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/* ---------------------------------------------------------------------- parts */

private enum class AboutDialog { DEVICE, NOTICES }

@Composable
private fun AboutHeader() {
    val pal = pebble
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CookieTile(
            icon = PebbleIcons.CloudUpload,
            size = 76.dp,
            color = pal.accent,
            tint = pal.onAccent,
            iconSize = 36.dp,
        )
        Spacer(Modifier.height(10.dp))
        Text(Developer.APP, style = PebbleType.title, color = pal.ink)
        Spacer(Modifier.height(2.dp))
        Text(
            "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            style = PebbleType.body,
            color = pal.muted,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Upload to twelve free hosts, download straight from a link, and share from any app.",
            style = PebbleType.caption,
            color = pal.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

/**
 * A Telegram room: its real picture and title from Telegram's own preview page, the handle, what it
 * is for, and one way in.
 *
 * The name, the photograph and the member count are fetched once and cached; until they arrive —
 * or if the network is down — the card says the handle, which is all it needs to be useful.
 */
@Composable
private fun TelegramCard(
    handle: String,
    label: String,
    blurb: String,
    onJoin: () -> Unit,
) {
    val pal = pebble
    var info by remember(handle) { mutableStateOf(TelegramDirectory.cached(handle)) }
    LaunchedEffect(handle) { info = TelegramDirectory.fetch(handle) }

    PebbleCard(Modifier.clickable(onClick = onJoin)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PebbleDim.cardPad, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelPhoto(url = info?.photoUrl, size = 46.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = PebbleType.eyebrow, color = pal.muted)
                Text(
                    text = info?.title ?: "@$handle",
                    style = PebbleType.row,
                    color = pal.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("@$handle", style = PebbleType.caption, color = pal.accentDeep, maxLines = 1)
                if (info?.members != null) {
                    Text(info?.members ?: "", style = PebbleType.caption, color = pal.muted, maxLines = 1)
                } else {
                    Text(blurb, style = PebbleType.body, color = pal.muted, maxLines = 2)
                }
            }
            Spacer(Modifier.width(8.dp))
            PebblePill(text = "Join", onClick = onJoin, selected = true)
        }
    }
}

/**
 * The creator's own portrait, bundled.
 *
 * It ships in the app rather than being fetched: a page about a person should not show a grey
 * circle because a server is slow, and the picture is 16 KB.
 */
@Composable
private fun Avatar(size: androidx.compose.ui.unit.Dp = 48.dp) {
    val pal = pebble
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(pal.soft),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.dev_avatar),
            contentDescription = "BonkerUnkil (Bonki)",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** A Telegram channel's picture, decoded at the size the card draws it. */
@Composable
private fun ChannelPhoto(
    url: String?,
    size: androidx.compose.ui.unit.Dp,
) {
    val pal = pebble
    // Seeded from memory, so a card that scrolls back into view draws its picture on the first
    // frame instead of flashing the placeholder while the network answers again.
    val bitmap by produceState<ImageBitmap?>(
        initialValue = url?.let { ImageMemory.get(it) },
        url,
    ) {
        if (value != null) return@produceState
        val loaded =
            withContext(Dispatchers.IO) {
                url?.let { link ->
                    runCatching {
                        URL(link).openStream().use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    }.getOrNull()
                }
            }
        if (loaded != null && url != null) ImageMemory.put(url, loaded)
        value = loaded
    }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(pal.soft),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(PebbleIcons.ChatBubble, null, tint = pal.accentDeep, modifier = Modifier.size(size * 0.45f))
        }
    }
}

private fun copyToClipboard(
    context: Context,
    text: String,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Uplixa", text))
}

private fun deviceLine(context: Context): String =
    buildString {
        appendLine("${Developer.APP} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        append("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
    }

private const val CHANGELOG =
    "1.1.0\n" +
        "· The share panel: sharing a file, or opening a host link, now opens a sheet over the app " +
        "you were in instead of the whole app.\n" +
        "· Status bar and navigation bar insets fixed: no page starts under the clock.\n" +
        "· Theme switching rebuilt: light, dark and true black, and every palette, apply at once " +
        "and the system bars follow.\n" +
        "· About and Developer pages, with the creator, the channel and the support group.\n" +
        "· Smoother pages: sections slide, lists pop in one by one, and the theme cross-fades.\n\n" +
        "1.0.0\n" +
        "· First native build: twelve upload hosts, segmented downloads with resume, Wormhole, " +
        "Google Drive, the share sheet and the notification."

private const val NOTICES =
    "Uplixa — Copyright (C) 2026 SwitchToWork. Licensed under GPL-3.0.\n\n" +
        "Design language: Pebble, carried over from PebbleTube (GPL-3.0) — palette roles, " +
        "type scale, three radii, component vocabulary and motion.\n\n" +
        "Typeface: OneGit Sans, bundled with Pebble.\n\n" +
        "Icons: Material Symbols Rounded (Apache 2.0), from google/material-design-icons.\n\n" +
        "Transfer engines: a Kotlin port of Uplixa 3.6.1 — the hosts, the segmented downloader, " +
        "Wormhole's RFC 8188 encryption and the Drive upload."
