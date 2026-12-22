package com.uplixam3e.ui.panel

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uplixam3e.core.Fmt
import com.uplixam3e.core.Prefs
import com.uplixam3e.engine.UploadEngine
import com.uplixam3e.engine.UploadJob
import com.uplixam3e.engine.UploadStatus
import com.uplixam3e.net.DownloadStatus
import com.uplixam3e.net.DownloadTask
import com.uplixam3e.net.Downloads
import com.uplixam3e.net.Host
import com.uplixam3e.net.Providers
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebbleProgressBar
import com.uplixam3e.ui.pebble.PebbleProgressRing
import com.uplixam3e.ui.pebble.PebbleRoundButton
import com.uplixam3e.ui.pebble.PebbleSecondaryButton
import com.uplixam3e.ui.pebble.PebbleSheet
import com.uplixam3e.ui.pebble.PebbleSpinner
import com.uplixam3e.ui.pebble.PebbleToast
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.screens.KindTile
import com.uplixam3e.ui.theme.PaletteId
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.ThemeMode
import com.uplixam3e.ui.theme.UplixaTheme
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.delay

/**
 * The sheet the share panel draws.
 *
 * It is the same panel the app's own screens open — a card at the foot of the window with a handle,
 * a name, and the work underneath — but here the page behind it is another app, so the window
 * itself is transparent and the scrim is the only thing this app paints.
 *
 * Two shapes of work arrive here: files that were shared in (each a row with its own progress), or
 * a host link that was opened (one row with pause, resume and the saved file). Both end the same
 * way — a link to copy, or a file to open.
 */
@Composable
fun PanelScreen(
    request: PanelRequest,
    onStartDownload: (String) -> Unit,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val tick by Prefs.version.collectAsStateWithLifecycle()
    val jobs by UploadEngine.jobs.collectAsStateWithLifecycle()
    val tasks by Downloads.tasks.collectAsStateWithLifecycle()

    var toast by remember { mutableStateOf<Pair<String, ToastTone>?>(null) }
    val say: (String, ToastTone) -> Unit = { text, tone -> toast = text to tone }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2_200)
            toast = null
        }
    }

    val uploads = request.uploadIds.mapNotNull { id -> jobs.firstOrNull { it.id == id } }
    val task = request.downloadId?.let { id -> tasks.firstOrNull { it.id == id } }
    val link = request.link

    UplixaTheme(
        palette = PaletteId.fromKey(Prefs.palette),
        mode = ThemeMode.fromKey(Prefs.themeMode),
        accentKey = Prefs.accent,
    ) {
        Box(Modifier.fillMaxSize()) {
            PebbleSheet(onDismiss = onDismiss) {
                val title =
                    when {
                        uploads.isNotEmpty() -> if (uploads.size == 1) "Upload" else "Upload ${uploads.size} files"
                        task != null || link != null -> "Download"
                        else -> "Nothing shared"
                    }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Uplixa M3e", style = PebbleType.eyebrow, color = pebble.muted)
                        Text(title, style = PebbleType.sheetTitle, color = pebble.ink)
                    }
                    PebbleRoundButton(
                        icon = PebbleIcons.Close,
                        description = "Close the panel",
                        onClick = onDismiss,
                        size = 40.dp,
                        iconSize = 18.dp,
                    )
                }
                Spacer(Modifier.height(10.dp))

                // The hosts, always one thumb away: at the top when the panel is read from the top,
                // at the foot when it is used one-handed (the default).
                if (!Prefs.panelHostsBottom && uploads.isNotEmpty()) {
                    HostStrip(
                        selected = uploads.first().provider,
                        onPick = { host -> pickHost(host, say) },
                        onFlip = { Prefs.panelHostsBottom = true },
                    )
                    Spacer(Modifier.height(10.dp))
                }

                when {
                    uploads.isNotEmpty() -> UploadBody(
                        uploads = uploads,
                        onCopy = { url ->
                            copyLink(context, url)
                            toast = "Link copied" to ToastTone.Ok
                        },
                        onShare = { job -> shareLink(context, job.url, job.name) },
                    )
                    task != null -> DownloadBody(
                        task = task,
                        onPause = { Downloads.pause(task.id) },
                        onResume = { Downloads.resume(task.id) },
                        onCopy = {
                            copyLink(context, task.source)
                            toast = "Link copied" to ToastTone.Ok
                        },
                        onOpen = { openSaved(context, task) },
                    )
                    link != null -> LinkBody(
                        link = link,
                        onStart = { onStartDownload(link) },
                    )
                    else -> Text(
                        "Share a file into Uplixa, or open a link from a supported host.",
                        style = PebbleType.body,
                        color = pebble.muted,
                    )
                }

                if (Prefs.panelHostsBottom && uploads.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    HostStrip(
                        selected = uploads.first().provider,
                        onPick = { host -> pickHost(host, say) },
                        onFlip = { Prefs.panelHostsBottom = false },
                    )
                }

                Spacer(Modifier.height(14.dp))
                PebbleSecondaryButton(
                    text = "Open Uplixa",
                    icon = PebbleIcons.ArrowForward,
                    onClick = onOpenApp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Closing this panel does not stop the transfer.",
                    style = PebbleType.caption,
                    color = pebble.muted,
                )
            }

            toast?.let { message ->
                PebbleToast(
                    text = message.first,
                    tone = message.second,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = PebbleDim.gutter, vertical = 24.dp),
                )
            }
        }
    }
}

/* --------------------------------------------------------------------- hosts */

/**
 * Every host, in one scrolling row.
 *
 * The panel used to be a dead end: whatever host was chosen in Settings took the file, and changing
 * it meant leaving the sheet. Now the whole catalogue is here, one tap each, and the row can be
 * flipped to the foot of the panel for a thumb.
 */
@Composable
private fun HostStrip(
    selected: String,
    onPick: (Host) -> Unit,
    onFlip: () -> Unit,
) {
    val pal = pebble
    Row(verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(Providers.all, key = { it.id }) { host ->
                val on = host.id == selected
                Row(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(PebbleDim.pill))
                            .background(if (on) pal.accent else pal.chip)
                            .clickable { onPick(host) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (on) {
                        Icon(PebbleIcons.Check, null, tint = pal.onAccent, modifier = Modifier.size(15.dp))
                    }
                    Text(
                        host.name,
                        style = PebbleType.pill,
                        color = if (on) pal.onAccent else pal.ink,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        PebbleRoundButton(
            icon = PebbleIcons.SwapVert,
            description = "Move the host row to the other end of the panel",
            onClick = onFlip,
            size = 40.dp,
            iconSize = 18.dp,
        )
    }
}

/** Choosing a host in the panel changes it for the app too, and moves anything still queued. */
private fun pickHost(
    host: Host,
    toast: (String, ToastTone) -> Unit,
) {
    Prefs.provider = host.id
    UploadEngine.retargetQueued(host.id)
    toast("Sending to ${host.name}", ToastTone.Ok)
}

/* -------------------------------------------------------------------- uploads */

@Composable
private fun UploadBody(
    uploads: List<UploadJob>,
    onCopy: (String) -> Unit,
    onShare: (UploadJob) -> Unit,
) {
    val pal = pebble
    val done = uploads.count { it.status == UploadStatus.DONE }
    Text(
        text =
            when {
                done == uploads.size -> "Sent to ${Providers.nameOf(uploads.first().provider)}. The link is ready."
                else -> "Sending to ${Providers.nameOf(uploads.first().provider)} · ${done} of ${uploads.size} done"
            },
        style = PebbleType.body,
        color = pal.muted,
    )
    Spacer(Modifier.height(10.dp))
    LazyColumn(Modifier.heightIn(max = 268.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(uploads, key = { it.id }) { job ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KindTile(Fmt.kindOf(job.name, job.mime), size = 40.dp)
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
                            line(job),
                            style = PebbleType.body,
                            color = if (job.status == UploadStatus.ERROR) pal.danger else pal.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    when (job.status) {
                        UploadStatus.UPLOADING -> PebbleProgressRing(job.fraction, size = 38.dp, stroke = 4.dp) {
                            Text("${(job.fraction * 100).toInt()}", style = PebbleType.tab, color = pal.ink)
                        }
                        UploadStatus.QUEUED -> PebbleSpinner(size = 18.dp)
                        UploadStatus.DONE -> PebbleRoundButton(
                            icon = PebbleIcons.Check,
                            description = "Copy the link",
                            onClick = { onCopy(job.url) },
                            filled = true,
                            size = 34.dp,
                            iconSize = 16.dp,
                        )
                        UploadStatus.ERROR, UploadStatus.CANCELLED -> PebbleRoundButton(
                            icon = PebbleIcons.Refresh,
                            description = "Retry",
                            onClick = { UploadEngine.retry(job.id) },
                            size = 34.dp,
                            iconSize = 16.dp,
                        )
                    }
                }
                if (job.status == UploadStatus.UPLOADING) {
                    Spacer(Modifier.height(10.dp))
                    PebbleProgressBar(job.fraction)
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
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PebblePill(
                            text = "Copy link",
                            onClick = { onCopy(job.url) },
                            selected = true,
                            icon = PebbleIcons.ContentCopy,
                        )
                        PebblePill(text = "Share", onClick = { onShare(job) }, icon = PebbleIcons.Share)
                    }
                }
            }
        }
    }
}

private fun line(job: UploadJob): String =
    when (job.status) {
        UploadStatus.QUEUED -> "Queued · ${Fmt.size(job.size)}"
        UploadStatus.UPLOADING ->
            "${Fmt.size(job.sent)} of ${Fmt.size(job.size)} · ${Fmt.speed(job.speed)}" +
                if (job.eta > 0) " · ${Fmt.eta(job.eta)}" else ""
        UploadStatus.DONE -> "Uploaded · ${Fmt.size(job.size)}"
        UploadStatus.ERROR -> job.error.ifBlank { "Upload failed" }
        UploadStatus.CANCELLED -> "Cancelled"
    }

/* ------------------------------------------------------------------- download */

@Composable
private fun DownloadBody(
    task: DownloadTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCopy: () -> Unit,
    onOpen: () -> Unit,
) {
    val pal = pebble
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KindTile(Fmt.kindOf(task.name, task.mime), size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    task.name,
                    style = PebbleType.row,
                    color = pal.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    downloadLine(task),
                    style = PebbleType.body,
                    color = if (task.status == DownloadStatus.ERROR) pal.danger else pal.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            when (task.status) {
                DownloadStatus.RUNNING -> PebbleProgressRing(task.fraction, size = 38.dp, stroke = 4.dp) {
                    Text("${(task.fraction * 100).toInt()}", style = PebbleType.tab, color = pal.ink)
                }
                DownloadStatus.RESOLVING, DownloadStatus.QUEUED -> PebbleSpinner(size = 18.dp)
                DownloadStatus.DONE -> PebbleRoundButton(
                    icon = PebbleIcons.Play,
                    description = "Open the file",
                    onClick = onOpen,
                    filled = true,
                    size = 34.dp,
                    iconSize = 14.dp,
                )
                else -> PebbleRoundButton(
                    icon = PebbleIcons.Refresh,
                    description = "Retry",
                    onClick = { Downloads.retry(task.id) },
                    size = 34.dp,
                    iconSize = 16.dp,
                )
            }
        }

        if (task.status == DownloadStatus.RUNNING || task.status == DownloadStatus.PAUSED) {
            Spacer(Modifier.height(12.dp))
            PebbleProgressBar(task.fraction)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PebbleBadge("${Fmt.size(task.done)} / ${Fmt.size(task.total)}")
                if (task.speed > 0) PebbleBadge(Fmt.speed(task.speed))
                if (task.eta > 0) PebbleBadge(Fmt.eta(task.eta))
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (task.status) {
                DownloadStatus.RUNNING -> {
                    PebblePill(text = "Pause", onClick = onPause, icon = PebbleIcons.Pause)
                    PebblePill(text = "Cancel", onClick = { Downloads.cancel(task.id) }, icon = PebbleIcons.Close)
                }
                DownloadStatus.PAUSED -> {
                    PebblePill(text = "Resume", onClick = onResume, selected = true, icon = PebbleIcons.Play)
                    PebblePill(text = "Cancel", onClick = { Downloads.cancel(task.id) }, icon = PebbleIcons.Close)
                }
                DownloadStatus.DONE -> {
                    PebblePill(text = "Open file", onClick = onOpen, selected = true, icon = PebbleIcons.ArrowForward)
                    PebblePill(text = "Copy link", onClick = onCopy, icon = PebbleIcons.ContentCopy)
                }
                else -> {
                    PebblePill(text = "Retry", onClick = { Downloads.retry(task.id) }, icon = PebbleIcons.Refresh)
                }
            }
        }
    }
}

private fun downloadLine(task: DownloadTask): String =
    when (task.status) {
        DownloadStatus.RESOLVING -> "Resolving the link…"
        DownloadStatus.QUEUED -> "Waiting to start…"
        DownloadStatus.RUNNING ->
            if (task.total > 0) {
                "Downloading · ${Fmt.percent(task.done, task.total)}% · ${Fmt.speed(task.speed)}"
            } else {
                "Downloading · ${Fmt.size(task.done)}"
            }
        DownloadStatus.PAUSED -> "Paused at ${Fmt.percent(task.done, task.total)}%"
        DownloadStatus.DONE -> "Saved · ${Fmt.size(task.total)}"
        DownloadStatus.ERROR -> task.error.ifBlank { "Download failed" }
        DownloadStatus.CANCELLED -> "Cancelled"
    }

/* ----------------------------------------------------------------------- link */

@Composable
private fun LinkBody(
    link: String,
    onStart: () -> Unit,
) {
    val pal = pebble
    Column {
        Text(link, style = PebbleType.body, color = pal.accentDeep, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(
            "This link was opened in Uplixa. Downloading it here keeps the file in Downloads/UplixaM3e.",
            style = PebbleType.caption,
            color = pal.muted,
        )
        Spacer(Modifier.height(14.dp))
        PebblePill(text = "Download now", onClick = onStart, selected = true, icon = PebbleIcons.Download)
    }
}

/* -------------------------------------------------------------------- helpers */

private fun openSaved(
    context: android.content.Context,
    task: DownloadTask,
) {
    val uri = task.localUri.takeIf { it.isNotEmpty() }?.let { Uri.parse(it) } ?: return
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }
}

private fun shareLink(
    context: android.content.Context,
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
