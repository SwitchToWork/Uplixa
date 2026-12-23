package com.uplixam3e.ui.panel

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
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
import com.uplixam3e.ui.pebble.CookieTile
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePrimaryButton
import com.uplixam3e.ui.pebble.PebbleProgressBar
import com.uplixam3e.ui.pebble.PebbleProgressRing
import com.uplixam3e.ui.pebble.PebbleRoundButton
import com.uplixam3e.ui.pebble.PebbleSecondaryButton
import com.uplixam3e.ui.pebble.PebbleSheet
import com.uplixam3e.ui.pebble.PebbleSpinner
import com.uplixam3e.ui.pebble.PebbleToast
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.pebble.cookieRadius
import com.uplixam3e.ui.screens.kindIcon
import com.uplixam3e.ui.theme.PaletteId
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.ThemeMode
import com.uplixam3e.ui.theme.UplixaTheme
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.delay

/**
 * The share panel, in Material 3's expressive register.
 *
 * It is the app's one surface that is *about* a single file, so it is drawn as one: a cookie-shaped
 * tile that springs in, a title at page size, and then the file itself as a card whose shape and
 * colour answer its state — a quiet rectangle while it is queued, a rounder card with the link and
 * two large buttons once it lands.
 *
 * Everything here is one-handed: the hosts are a scrolling row, the actions are 56 dp, and the way
 * out is a full-width button at the foot.
 */
@Composable
fun PanelScreen(
    request: PanelRequest,
    onIds: (List<String>) -> Unit,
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
        // The sheet is drawn over whatever app the user shared from: this window must not be painted.
        paintWindowBackground = false,
    ) {
        Box(Modifier.fillMaxSize()) {
            PebbleSheet(onDismiss = onDismiss) {
                val driveHost = Prefs.provider == "gdrive"
                val title =
                    when {
                        uploads.isNotEmpty() -> if (uploads.size == 1) "Upload" else "${uploads.size} files"
                        task != null || link != null -> "Download"
                        driveHost -> "Save to Drive"
                        else -> "Nothing shared"
                    }
                Header(title = title, onDismiss = onDismiss)
                Spacer(Modifier.height(16.dp))

                // The hosts, at the top when the panel is read from the top.
                if (!Prefs.panelHostsBottom && uploads.isNotEmpty()) {
                    HostStrip(
                        selected = Prefs.provider,
                        onPick = { host -> pickHost(host, uploads, say, onIds) },
                        onFlip = { Prefs.panelHostsBottom = true },
                    )
                    Spacer(Modifier.height(14.dp))
                }

                when {
                    uploads.isNotEmpty() -> UploadBody(
                        uploads = uploads,
                        onCopy = { url ->
                            copyLink(context, url)
                            say("Link copied", ToastTone.Ok)
                        },
                        onShare = { job -> shareLink(context, job.url, job.name) },
                    )
                    task != null -> DownloadBody(
                        task = task,
                        onPause = { Downloads.pause(task.id) },
                        onResume = { Downloads.resume(task.id) },
                        onCopy = {
                            copyLink(context, task.source)
                            say("Link copied", ToastTone.Ok)
                        },
                        onOpen = { openSaved(context, task) },
                    )
                    link != null -> LinkBody(link = link, onStart = { onStartDownload(link) })
                    driveHost -> DriveNote(onOpenApp = onOpenApp)
                    else -> Text(
                        "Share a file into Uplixa, or open a link from a supported host.",
                        style = PebbleType.body,
                        color = pebble.muted,
                    )
                }

                if (Prefs.panelHostsBottom && uploads.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    HostStrip(
                        selected = Prefs.provider,
                        onPick = { host -> pickHost(host, uploads, say, onIds) },
                        onFlip = { Prefs.panelHostsBottom = false },
                    )
                }

                Spacer(Modifier.height(16.dp))
                PebbleSecondaryButton(
                    text = "Open Uplixa",
                    icon = PebbleIcons.ArrowForward,
                    onClick = onOpenApp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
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
                    // The sheet owns the foot of the screen; a confirmation belongs above it, where
                    // it cannot cover the button the user is about to press.
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = PebbleDim.gutter)
                            .padding(top = 64.dp),
                )
            }
        }
    }
}

/* --------------------------------------------------------------------- header */

@Composable
private fun Header(
    title: String,
    onDismiss: () -> Unit,
) {
    val pal = pebble
    Row(verticalAlignment = Alignment.CenterVertically) {
        CookieTile(
            icon = PebbleIcons.CloudUpload,
            size = 52.dp,
            color = pal.accent,
            tint = pal.onAccent,
            iconSize = 26.dp,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Uplixa", style = PebbleType.eyebrow, color = pal.muted)
            Text(title, style = PebbleType.title, color = pal.ink, maxLines = 1)
        }
        PebbleRoundButton(
            icon = PebbleIcons.Close,
            description = "Close the panel",
            onClick = onDismiss,
            size = 46.dp,
            iconSize = 20.dp,
        )
    }
}

/**
 * The one host a sheet cannot serve.
 *
 * Drive is written into a folder the user picks in Android's own picker, and that picker belongs to
 * an activity — so the panel hands over to the app instead of failing quietly.
 */
@Composable
private fun DriveNote(onOpenApp: () -> Unit) {
    val pal = pebble
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(pal.panel)
            .padding(16.dp),
    ) {
        Text("Drive needs a folder", style = PebbleType.row, color = pal.ink)
        Spacer(Modifier.height(6.dp))
        Text(
            "Open Uplixa, tap Save to Drive, and Android asks where in your Drive to put the file. " +
                "Nothing is signed in, so nothing of yours is shared with the app.",
            style = PebbleType.body,
            color = pal.muted,
        )
        Spacer(Modifier.height(14.dp))
        PebblePrimaryButton(
            text = "Open Uplixa",
            icon = PebbleIcons.ArrowForward,
            onClick = onOpenApp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/* --------------------------------------------------------------------- hosts */

/**
 * Every host, in one scrolling row, in the order the user arranged.
 *
 * The row is live: the chosen host is filled with the accent, long-pressing any chip and dragging it
 * moves it past its neighbour, and the order is stored, so the host someone uses most is the one
 * under their thumb next time.
 *
 * Choosing a host does three different things depending on what is in flight, because those are
 * three different situations: a queued file is moved, a finished one is sent again to the new host
 * (its old link belongs to the old host and cannot change), and a file already uploading is left
 * alone.
 */
@Composable
private fun HostStrip(
    selected: String,
    onPick: (Host) -> Unit,
    onFlip: () -> Unit,
) {
    val pal = pebble
    val hosts = Providers.ordered()
    val density = LocalDensity.current
    val swapDistance = with(density) { 76.dp.toPx() }

    Row(verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(hosts, key = { _, host -> host.id }) { _, host ->
                val on = host.id == selected
                var dragX by remember(host.id) { mutableFloatStateOf(0f) }
                var dragging by remember(host.id) { mutableStateOf(false) }
                val scale by animateFloatAsState(
                    targetValue = if (dragging) 1.08f else if (on) 1f else 0.96f,
                    animationSpec =
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    label = "chipScale",
                )
                Row(
                    modifier =
                        Modifier
                            .offset { IntOffset(dragX.roundToInt(), 0) }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                shadowElevation = if (dragging) 12f else 0f
                            }
                            .height(46.dp)
                            .clip(RoundedCornerShape(PebbleDim.pill))
                            .background(if (on) pal.accent else pal.chip)
                            .clickable { onPick(host) }
                            // Long-press and drag. The chip follows the finger; the move is
                            // committed once, on release, against the order that is on screen.
                            // Mutating the list mid-gesture restarted this gesture (the list was a
                            // key of pointerInput), so the chip snapped back and nothing changed.
                            .pointerInput(host.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragging = true },
                                    onDragEnd = {
                                        commitHostMove(host.id, dragX, swapDistance)
                                        dragging = false
                                        dragX = 0f
                                    },
                                    onDragCancel = {
                                        dragging = false
                                        dragX = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragX += amount.x
                                    },
                                )
                            }
                            .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (on) {
                        Icon(PebbleIcons.Check, null, tint = pal.onAccent, modifier = Modifier.size(16.dp))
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
            size = 46.dp,
            iconSize = 20.dp,
        )
    }
}

/**
 * Applies a finished drag: how many slots the chip travelled, and where it lands.
 *
 * The order is re-read at commit time rather than trusted from the composition that started the
 * drag, so the move is always computed against what is actually on screen.
 */
private fun commitHostMove(
    hostId: String,
    travelled: Float,
    slotWidth: Float,
) {
    if (kotlin.math.abs(travelled) < slotWidth * 0.6f) return
    val hosts = Providers.ordered()
    val from = hosts.indexOfFirst { it.id == hostId }
    if (from < 0) return
    val slots = (travelled / slotWidth).roundToInt()
    val to = (from + slots).coerceIn(0, hosts.lastIndex)
    if (to != from) Providers.moveHost(from, to)
}

/**
 * Choosing a host in the panel.
 *
 * A queued upload is re-targeted; one that has finished is sent again, because its link belongs to
 * the host that produced it and cannot be rewritten; one already uploading keeps its host.
 */
private fun pickHost(
    host: Host,
    uploads: List<UploadJob>,
    toast: (String, ToastTone) -> Unit,
    onIds: (List<String>) -> Unit,
) {
    Prefs.provider = host.id
    UploadEngine.retargetQueued(host.id)

    val finished = uploads.filter { it.status == UploadStatus.DONE }
    if (finished.isEmpty()) {
        toast("Sending to ${host.name}", ToastTone.Ok)
        return
    }
    val again =
        UploadEngine.add(
            finished.map { job ->
                com.uplixam3e.engine.PickedFile(job.uri, job.name, job.size, job.mime)
            },
        )
    onIds(again.map { it.id })
    toast("Sending ${again.size} file(s) again to ${host.name}", ToastTone.Ok)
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
                else -> "Sending to ${Providers.nameOf(uploads.first().provider)} · $done of ${uploads.size} done"
            },
        style = PebbleType.body,
        color = pal.muted,
    )
    Spacer(Modifier.height(12.dp))

    LazyColumn(
        modifier = Modifier.heightIn(max = 300.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(uploads, key = { it.id }) { job ->
            val finished = job.status == UploadStatus.DONE
            val failed = job.status == UploadStatus.ERROR || job.status == UploadStatus.CANCELLED
            val radius = cookieRadius(progress = if (finished) 1f else 0.25f)
            val fill by androidx.compose.animation.animateColorAsState(
                targetValue = if (finished) pal.soft else pal.panel,
                animationSpec = androidx.compose.animation.core.tween(280),
                label = "jobFill",
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(radius))
                    .background(fill)
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CookieTile(
                        icon = kindIcon(Fmt.kindOf(job.name, job.mime)),
                        size = 44.dp,
                        color = if (finished) pal.accent else pal.card,
                        tint = if (finished) pal.onAccent else pal.accentDeep,
                        iconSize = 20.dp,
                    )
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
                            color = if (failed) pal.danger else pal.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    when (job.status) {
                        UploadStatus.UPLOADING -> {
                            val animated by animateFloatAsState(
                                targetValue = job.fraction,
                                animationSpec = spring(stiffness = Spring.StiffnessLow),
                                label = "jobRing",
                            )
                            PebbleProgressRing(animated, size = 46.dp, stroke = 5.dp) {
                                Text("${(animated * 100).toInt()}", style = PebbleType.tab, color = pal.ink)
                            }
                        }
                        UploadStatus.QUEUED -> PebbleSpinner(size = 20.dp)
                        UploadStatus.DONE -> CookieTile(
                            icon = PebbleIcons.Check,
                            size = 40.dp,
                            color = pal.accent,
                            tint = pal.onAccent,
                            iconSize = 18.dp,
                        )
                        UploadStatus.ERROR, UploadStatus.CANCELLED -> PebbleRoundButton(
                            icon = PebbleIcons.Refresh,
                            description = "Retry",
                            onClick = { UploadEngine.retry(job.id) },
                            size = 40.dp,
                            iconSize = 18.dp,
                        )
                    }
                }

                if (job.status == UploadStatus.UPLOADING) {
                    val animated by animateFloatAsState(
                        targetValue = job.fraction,
                        animationSpec = spring(stiffness = Spring.StiffnessLow),
                        label = "jobBar",
                    )
                    Spacer(Modifier.height(12.dp))
                    PebbleProgressBar(animated, height = 12.dp)
                }

                if (finished && job.url.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        job.url,
                        style = PebbleType.caption,
                        color = pal.accentDeep,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PebblePrimaryButton(
                            text = "Copy link",
                            icon = PebbleIcons.ContentCopy,
                            onClick = { onCopy(job.url) },
                            modifier = Modifier.weight(1f),
                        )
                        PebbleSecondaryButton(
                            text = "Share",
                            icon = PebbleIcons.Share,
                            onClick = { onShare(job) },
                            modifier = Modifier.weight(1f),
                        )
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
    val finished = task.status == DownloadStatus.DONE
    val radius = cookieRadius(progress = if (finished) 1f else 0.25f)
    val animated by animateFloatAsState(
        targetValue = task.fraction,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "downloadBar",
    )

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(if (finished) pal.soft else pal.panel)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CookieTile(
                icon = kindIcon(Fmt.kindOf(task.name, task.mime)),
                size = 48.dp,
                color = if (finished) pal.accent else pal.card,
                tint = if (finished) pal.onAccent else pal.accentDeep,
                iconSize = 22.dp,
            )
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
            Spacer(Modifier.width(10.dp))
            if (task.status == DownloadStatus.RUNNING || task.status == DownloadStatus.PAUSED) {
                PebbleProgressRing(animated, size = 46.dp, stroke = 5.dp) {
                    Text("${(animated * 100).toInt()}", style = PebbleType.tab, color = pal.ink)
                }
            } else if (finished) {
                CookieTile(
                    icon = PebbleIcons.Check,
                    size = 40.dp,
                    color = pal.accent,
                    tint = pal.onAccent,
                    iconSize = 18.dp,
                )
            }
        }

        if (task.status == DownloadStatus.RUNNING || task.status == DownloadStatus.PAUSED) {
            Spacer(Modifier.height(14.dp))
            PebbleProgressBar(animated, height = 12.dp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PebbleBadge("${Fmt.size(task.done)} / ${Fmt.size(task.total)}")
                if (task.speed > 0) PebbleBadge(Fmt.speed(task.speed))
                if (task.eta > 0) PebbleBadge(Fmt.eta(task.eta))
            }
        }

        Spacer(Modifier.height(14.dp))
        when (task.status) {
            DownloadStatus.DONE -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PebblePrimaryButton(
                    text = "Open file",
                    icon = PebbleIcons.ArrowForward,
                    onClick = onOpen,
                    modifier = Modifier.weight(1f),
                )
                PebbleSecondaryButton(
                    text = "Copy link",
                    icon = PebbleIcons.ContentCopy,
                    onClick = onCopy,
                    modifier = Modifier.weight(1f),
                )
            }
            DownloadStatus.PAUSED -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PebblePrimaryButton(
                    text = "Resume",
                    icon = PebbleIcons.Play,
                    onClick = onResume,
                    modifier = Modifier.weight(1f),
                )
                PebbleSecondaryButton(
                    text = "Cancel",
                    icon = PebbleIcons.Close,
                    onClick = { Downloads.cancel(task.id) },
                    modifier = Modifier.weight(1f),
                )
            }
            DownloadStatus.ERROR, DownloadStatus.CANCELLED -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PebblePrimaryButton(
                    text = "Retry",
                    icon = PebbleIcons.Refresh,
                    onClick = { Downloads.retry(task.id) },
                    modifier = Modifier.weight(1f),
                )
                PebbleSecondaryButton(
                    text = "Copy link",
                    icon = PebbleIcons.ContentCopy,
                    onClick = onCopy,
                    modifier = Modifier.weight(1f),
                )
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PebblePrimaryButton(
                    text = "Pause",
                    icon = PebbleIcons.Pause,
                    onClick = onPause,
                    modifier = Modifier.weight(1f),
                )
                PebbleSecondaryButton(
                    text = "Cancel",
                    icon = PebbleIcons.Close,
                    onClick = { Downloads.cancel(task.id) },
                    modifier = Modifier.weight(1f),
                )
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
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(pal.panel)
            .padding(16.dp),
    ) {
        Text(
            link,
            style = PebbleType.body,
            color = pal.accentDeep,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Downloading it here keeps the file in Downloads/Uplixa.",
            style = PebbleType.caption,
            color = pal.muted,
        )
        Spacer(Modifier.height(14.dp))
        PebblePrimaryButton(
            text = "Download now",
            icon = PebbleIcons.Download,
            onClick = onStart,
            modifier = Modifier.fillMaxWidth(),
        )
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
