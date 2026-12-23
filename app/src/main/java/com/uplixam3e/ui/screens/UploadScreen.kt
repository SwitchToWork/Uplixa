package com.uplixam3e.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.animateContentSize
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uplixam3e.core.Fmt
import com.uplixam3e.core.Prefs
import com.uplixam3e.engine.UploadEngine
import com.uplixam3e.engine.UploadJob
import com.uplixam3e.engine.UploadStatus
import com.uplixam3e.net.Host
import com.uplixam3e.net.Providers
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleDialog
import com.uplixam3e.ui.pebble.PebbleDivider
import com.uplixam3e.ui.pebble.PebbleEmptyState
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebbleNavRow
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebblePopIn
import com.uplixam3e.ui.pebble.PebblePrimaryButton
import com.uplixam3e.ui.pebble.PebbleProgressBar
import com.uplixam3e.ui.pebble.PebbleProgressRing
import com.uplixam3e.ui.pebble.PebbleRoundButton
import com.uplixam3e.ui.pebble.PebbleSectionLabel
import com.uplixam3e.ui.pebble.PebbleSheet
import com.uplixam3e.ui.pebble.PebbleSheetTitle
import com.uplixam3e.ui.pebble.PebbleSpinner
import com.uplixam3e.ui.pebble.PebbleTextField
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble

/**
 * The Upload page: the host that will take the file, one button to choose it, and the queue.
 *
 * The host is a card rather than a setting buried three taps away, because which host takes the
 * file decides its size limit, its lifetime and whether it needs a key — that is the first thing a
 * person wants to see on the page they upload from.
 */
@Composable
fun UploadScreen(toast: (String, ToastTone) -> Unit) {
    val context = LocalContext.current
    val jobs by UploadEngine.jobs.collectAsStateWithLifecycle()
    val tick by Prefs.version.collectAsStateWithLifecycle()
    val host = Providers.get(Prefs.provider) ?: Providers.all.first()

    var showHosts by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf(Prefs.token) }
    var serverDraft by remember { mutableStateOf(Prefs.server) }

    // Google Drive is written through Android's own picker, so the file is chosen first and the
    // destination second. Every other host takes the file straight from the picker.
    var pendingSource by remember { mutableStateOf<com.uplixam3e.engine.PickedFile?>(null) }
    val saveTo =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { destination ->
            val file = pendingSource
            pendingSource = null
            if (destination != null && file != null) {
                UploadEngine.add(listOf(file), destination)
                toast("Saving ${file.name} to Drive", ToastTone.Ok)
            }
        }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val file = context.pickedFile(uri)
                if (host.mode == com.uplixam3e.net.HostMode.GDRIVE) {
                    pendingSource = file
                    saveTo.launch(file.name)
                } else {
                    UploadEngine.add(listOf(file))
                    toast("Uploading ${file.name}", ToastTone.Plain)
                }
            }
        }

    val active = jobs.count { it.status == UploadStatus.UPLOADING || it.status == UploadStatus.QUEUED }
    val done = jobs.count { it.status == UploadStatus.DONE }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance + 104.dp),
    ) {
        item {
            PebbleTopBar(
                eyebrow = "${Providers.all.size} hosts",
                title = "Upload",
                actions = {
                    if (jobs.any { it.finished() }) {
                        PebbleRoundButton(
                            icon = PebbleIcons.Close,
                            description = "Clear finished",
                            onClick = { UploadEngine.clearFinished() },
                            iconSize = 18.dp,
                        )
                    }
                },
            )
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                HostCard(
                    host = host,
                    onChoose = { showHosts = true },
                    onKey = { showKey = true },
                )
                Spacer(Modifier.height(18.dp))
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PebbleDim.gutter),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatTile("$active", "In flight", Modifier.weight(1f))
                StatTile("$done", "Uploaded", Modifier.weight(1f))
                StatTile("${jobs.size}", "In queue", Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                PebbleSectionLabel("Queue")
            }
        }

        if (jobs.isEmpty()) {
            item {
                PebbleEmptyState(
                    icon = PebbleIcons.CloudUpload,
                    title = "Nothing uploading",
                    body = "Choose a file, or share one into Uplixa from any app. The link is copied the moment it lands.",
                    modifier = Modifier.padding(horizontal = PebbleDim.gutter),
                )
            }
        } else {
            itemsIndexed(jobs, key = { _, job -> job.id }) { index, job ->
                Box(Modifier.padding(horizontal = PebbleDim.gutter, vertical = 5.dp)) {
                    PebblePopIn(index = index) {
                    JobCard(
                        job = job,
                        onCancel = { UploadEngine.cancel(job.id) },
                        onRetry = { UploadEngine.retry(job.id) },
                        onCopy = {
                            copy(context, job.url)
                            toast("Link copied", ToastTone.Ok)
                        },
                        onShare = { share(context, job.url, job.name) },
                        onRemove = { UploadEngine.remove(job.id) },
                    )
                    }
                }
            }
        }
    }

    // Pinned to the foot of the page, above the nav bar: the one thing this page is for is always
    // under the thumb, however far the queue has been scrolled.
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(horizontal = PebbleDim.gutter)
            .padding(bottom = PebbleDim.navClearance),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.panel + 4.dp))
                .background(pebble.card)
                .border(1.dp, pebble.hair, RoundedCornerShape(PebbleDim.panel + 4.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            Text(
                text = when {
                    host.mode == com.uplixam3e.net.HostMode.GDRIVE ->
                        "Android's picker chooses the folder; Uplixa never sees your Google account."
                    host.needsKey && Prefs.token.isBlank() ->
                        "${host.name} needs an API key before it will take a file."
                    else -> "Streams straight to ${host.name} — nothing is copied first."
                },
                style = PebbleType.caption,
                color = pebble.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            PebblePrimaryButton(
                text = if (host.mode == com.uplixam3e.net.HostMode.GDRIVE) "Save to Drive" else "Choose a file",
                icon =
                    if (host.mode == com.uplixam3e.net.HostMode.GDRIVE) {
                        PebbleIcons.CloudDone
                    } else {
                        PebbleIcons.AddCircle
                    },
                onClick = { picker.launch(arrayOf("*/*")) },
            )
        }
    }
    }

    if (showHosts) {
        HostSheet(
            current = host.id,
            onPick = { picked ->
                Prefs.provider = picked.id
                showHosts = false
                toast("Uploads now go to ${picked.name}", ToastTone.Plain)
                if (picked.needsKey && Prefs.token.isBlank()) showKey = true
            },
            onDismiss = { showHosts = false },
        )
    }

    if (showKey) {
        PebbleDialog(
            title = when {
                host.mode == com.uplixam3e.net.HostMode.CUSTOM -> "Your server"
                host.needsKey -> "${host.name} API key"
                else -> "GoFile account token"
            },
            body = when {
                host.mode == com.uplixam3e.net.HostMode.CUSTOM ->
                    "The URL your own server accepts uploads on. A multipart POST with a field called file."
                host.needsKey -> "A free key from ${host.name}. Without it the host refuses every upload."
                else -> "Optional. An account token keeps uploads on your own GoFile account; empty uploads anonymously."
            },
            confirmText = "Save",
            onConfirm = {
                Prefs.token = keyDraft
                Prefs.server = serverDraft
                showKey = false
                toast("Saved", ToastTone.Ok)
            },
            onDismiss = { showKey = false },
        ) {
            if (host.mode == com.uplixam3e.net.HostMode.CUSTOM) {
                PebbleTextField(
                    value = serverDraft,
                    onValueChange = { serverDraft = it },
                    placeholder = "https://files.example.com/upload",
                )
            } else {
                PebbleTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    placeholder = if (host.needsKey) "Paste your API key" else "Leave empty for anonymous",
                )
            }
        }
    }
}

/** The host in force, its limit, and the one line that explains it. */
@Composable
private fun HostCard(
    host: Host,
    onChoose: () -> Unit,
    onKey: () -> Unit,
) {
    val pal = pebble
    PebbleCard(Modifier.clickable(onClick = onChoose)) {
        Column(Modifier.padding(horizontal = PebbleDim.cardPad, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(PebbleDim.tile))
                        .background(pal.soft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(PebbleIcons.CloudUpload, null, tint = pal.accentDeep, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Sending to", style = PebbleType.eyebrow, color = pal.muted)
                    Text(host.name, style = PebbleType.row, color = pal.ink, maxLines = 1)
                }
                Icon(PebbleIcons.ArrowDropDown, null, tint = pal.muted, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(host.note, style = PebbleType.body, color = pal.muted)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PebbleBadge(host.limit)
                if (host.needsKey) {
                    PebbleBadge(
                        text = if (Prefs.token.isBlank()) "Key needed" else "Key saved",
                        color = if (Prefs.token.isBlank()) pal.danger else pal.accentDeep,
                        background = if (Prefs.token.isBlank()) pal.hair else pal.soft,
                    )
                }
            }
        }
        PebbleDivider(startInset = PebbleDim.cardPad)
        PebbleNavRow(
            title = if (host.needsKey) "API key" else "Account and server",
            subtitle = when {
                host.needsKey && Prefs.token.isBlank() -> "Required by ${host.name}"
                host.mode == com.uplixam3e.net.HostMode.CUSTOM && Prefs.server.isBlank() -> "Set your server URL"
                else -> "Change it"
            },
            icon = PebbleIcons.Key,
            chevron = true,
            onClick = onKey,
        )
    }
}

/** The host picker: every host, grouped by how much it takes. */
@Composable
private fun HostSheet(
    current: String,
    onPick: (Host) -> Unit,
    onDismiss: () -> Unit,
) {
    PebbleSheet(onDismiss = onDismiss) {
        PebbleSheetTitle(
            title = "Upload host",
            subtitle = "Only hosts that take a gigabyte or more are here.",
        )
        LazyColumn(Modifier.height(440.dp)) {
            Providers.groups.forEach { (category, hosts) ->
                item {
                    PebbleSectionLabel(category)
                }
                items(hosts, key = { it.id }) { host ->
                    HostRow(host = host, selected = host.id == current, onClick = { onPick(host) })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun HostRow(
    host: Host,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val pal = pebble
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PebbleDim.panel))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (selected) pal.accent else pal.panel),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(PebbleIcons.Check, null, tint = pal.onAccent, modifier = Modifier.size(18.dp))
            } else {
                Text(
                    host.name.take(1).uppercase(),
                    style = PebbleType.pill,
                    color = pal.muted,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(host.name, style = PebbleType.row, color = pal.ink, maxLines = 1)
            Text(host.limit, style = PebbleType.body, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (host.needsKey) {
            Icon(PebbleIcons.Key, null, tint = pal.muted, modifier = Modifier.size(16.dp))
        }
    }
}

/** One queued or running upload. */
@Composable
private fun JobCard(
    job: UploadJob,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRemove: () -> Unit,
) {
    val pal = pebble
    PebbleCard {
        Column(
            Modifier
                .animateContentSize()
                .padding(horizontal = PebbleDim.cardPad, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KindTile(Fmt.kindOf(job.name, job.mime))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        job.name,
                        style = PebbleType.row,
                        color = pal.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle(job),
                        style = PebbleType.body,
                        color = if (job.status == UploadStatus.ERROR) pal.danger else pal.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                when (job.status) {
                    UploadStatus.UPLOADING -> PebbleProgressRing(job.fraction, size = 42.dp, stroke = 4.dp) {
                        Text("${(job.fraction * 100).toInt()}%", style = PebbleType.tab, color = pal.ink)
                    }
                    UploadStatus.QUEUED -> PebbleSpinner(size = 20.dp)
                    UploadStatus.DONE -> PebbleRoundButton(
                        icon = PebbleIcons.Check,
                        description = "Uploaded",
                        onClick = onCopy,
                        filled = true,
                        size = 38.dp,
                        iconSize = 18.dp,
                    )
                    UploadStatus.ERROR -> PebbleRoundButton(
                        icon = PebbleIcons.Refresh,
                        description = "Retry",
                        onClick = onRetry,
                        size = 38.dp,
                        iconSize = 18.dp,
                    )
                    UploadStatus.CANCELLED -> PebbleRoundButton(
                        icon = PebbleIcons.Refresh,
                        description = "Retry",
                        onClick = onRetry,
                        size = 38.dp,
                        iconSize = 18.dp,
                    )
                }
            }
            if (job.status == UploadStatus.UPLOADING) {
                Spacer(Modifier.height(12.dp))
                PebbleProgressBar(job.fraction)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (job.status) {
                    UploadStatus.UPLOADING, UploadStatus.QUEUED -> {
                        PebblePill("Cancel", onClick = onCancel, icon = PebbleIcons.Close)
                    }
                    UploadStatus.DONE -> {
                        // Weighted, so three actions always fit: content-sized pills left the last
                        // one with no room and its label collapsed to a bare glyph.
                        PebblePill(
                            text = "Copy link",
                            onClick = onCopy,
                            selected = true,
                            icon = PebbleIcons.ContentCopy,
                            modifier = Modifier.weight(1.2f),
                        )
                        PebblePill("Share", onClick = onShare, modifier = Modifier.weight(1f))
                        PebblePill("Clear", onClick = onRemove, modifier = Modifier.weight(1f))
                    }
                    UploadStatus.ERROR, UploadStatus.CANCELLED -> {
                        PebblePill(
                            text = "Retry",
                            onClick = onRetry,
                            icon = PebbleIcons.Refresh,
                            modifier = Modifier.weight(1f),
                        )
                        PebblePill("Clear", onClick = onRemove, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (job.status == UploadStatus.DONE && job.url.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    job.url,
                    style = PebbleType.caption,
                    color = pal.accentDeep,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun subtitle(job: UploadJob): String =
    when (job.status) {
        UploadStatus.QUEUED -> "Queued · ${Providers.nameOf(job.provider)} · ${Fmt.size(job.size)}"
        UploadStatus.UPLOADING ->
            "${Fmt.size(job.sent)} of ${Fmt.size(job.size)} · ${Fmt.speed(job.speed)}" +
                if (job.eta > 0) " · ${Fmt.eta(job.eta)}" else ""
        UploadStatus.DONE -> "Uploaded · ${Fmt.size(job.size)}"
        UploadStatus.ERROR -> job.error.ifBlank { "Upload failed" }
        UploadStatus.CANCELLED -> "Cancelled"
    }

private fun UploadJob.finished(): Boolean =
    status == UploadStatus.DONE || status == UploadStatus.ERROR || status == UploadStatus.CANCELLED

@Composable
private fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val pal = pebble
    Column(
        modifier
            .clip(RoundedCornerShape(PebbleDim.panel))
            .background(pal.card)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Text(value, style = PebbleType.stat, color = pal.ink)
        Text(label, style = PebbleType.statLabel, color = pal.muted, maxLines = 1)
    }
}

private fun copy(
    context: Context,
    text: String,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Uplixa link", text))
}

private fun share(
    context: Context,
    url: String,
    name: String,
) {
    if (url.isEmpty()) return
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            putExtra(Intent.EXTRA_SUBJECT, name)
        }
    context.startActivity(Intent.createChooser(intent, "Share link"))
}
