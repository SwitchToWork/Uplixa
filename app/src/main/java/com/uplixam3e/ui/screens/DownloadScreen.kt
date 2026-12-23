package com.uplixam3e.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uplixam3e.core.Fmt
import com.uplixam3e.core.Prefs
import com.uplixam3e.net.DownloadStatus
import com.uplixam3e.net.DownloadTask
import com.uplixam3e.net.Downloads
import com.uplixam3e.net.Http
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleEmptyState
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebblePopIn
import com.uplixam3e.ui.pebble.PebblePrimaryButton
import com.uplixam3e.ui.pebble.PebbleProgressBar
import com.uplixam3e.ui.pebble.PebbleProgressRing
import com.uplixam3e.ui.pebble.PebbleRoundButton
import com.uplixam3e.ui.pebble.PebbleSectionLabel
import com.uplixam3e.ui.pebble.PebbleSpinner
import com.uplixam3e.ui.pebble.PebbleTextField
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble

/**
 * The Download page: one field for a link, and the queue under it.
 *
 * A link from a host the app understands is resolved to the file behind it and fetched directly;
 * anything else is fetched as it is. The row shows what the engine knows — bytes, speed, time left,
 * how many connections — because a download that looks stuck and one that is merely slow need
 * different answers.
 */
@Composable
fun DownloadScreen(
    toast: (String, ToastTone) -> Unit,
    draftLink: String,
    onDraftConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val tasks by Downloads.tasks.collectAsStateWithLifecycle()
    val tick by Prefs.version.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }

    LaunchedEffect(draftLink) {
        if (draftLink.isNotBlank()) {
            input = draftLink
            onDraftConsumed()
        }
    }

    val running = tasks.filter { it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.QUEUED }
    // "Finished" means saved. A failed transfer is over, but calling it finished reads as success.
    val finished = tasks.filter { it.status == DownloadStatus.DONE }
    val failed = tasks.filter { it.status == DownloadStatus.ERROR }
    val speed = tasks.sumOf { if (it.status == DownloadStatus.RUNNING) it.speed else 0L }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance + 140.dp),
    ) {
        item {
            PebbleTopBar(
                eyebrow = when {
                    running.isNotEmpty() -> "${running.size} moving · ${Fmt.speed(speed)}"
                    finished.isNotEmpty() && failed.isNotEmpty() ->
                        "${finished.size} finished · ${failed.size} failed"
                    finished.isNotEmpty() -> "${finished.size} finished"
                    failed.isNotEmpty() -> "${failed.size} failed"
                    else -> "Paste any file link"
                },
                title = "Download",
                actions = {
                    if (finished.isNotEmpty()) {
                        PebbleRoundButton(
                            icon = PebbleIcons.Trash,
                            description = "Clear finished",
                            onClick = { Downloads.clearFinished() },
                            iconSize = 18.dp,
                        )
                    }
                },
            )
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PebbleDim.gutter),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatTile("${running.size}", "Moving", Modifier.weight(1f))
                StatTile(Fmt.speed(speed).removeSuffix("/s"), "Speed", Modifier.weight(1f))
                StatTile("${finished.size}", "Finished", Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                PebbleSectionLabel("Downloads")
            }
        }

        if (tasks.isEmpty()) {
            item {
                PebbleEmptyState(
                    icon = PebbleIcons.Download,
                    title = "Nothing downloaded",
                    body = "Paste a link above, or open a host link from another app and Uplixa takes it from there.",
                    modifier = Modifier.padding(horizontal = PebbleDim.gutter),
                )
            }
        } else {
            itemsIndexed(tasks, key = { _, task -> task.id }) { index, task ->
                Box(Modifier.padding(horizontal = PebbleDim.gutter, vertical = 5.dp)) {
                    PebblePopIn(index = index) {
                    TaskCard(
                        task = task,
                        onPause = { Downloads.pause(task.id) },
                        onResume = { Downloads.resume(task.id) },
                        onCancel = { Downloads.cancel(task.id) },
                        onRetry = { Downloads.retry(task.id) },
                        onRemove = { Downloads.remove(task.id) },
                        onOpen = {
                            val uri = task.localUri.takeIf { it.isNotEmpty() }?.let { Uri.parse(it) }
                            if (uri != null) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        },
                                    )
                                }
                            }
                        },
                    )
                    }
                }
            }
        }
    }

    // The field and the one button, at the foot of the page: pasting a link is a thumb job, not a
    // reach to the top of the screen.
    val start: () -> Unit = {
        val link = input.trim()
        if (link.isEmpty()) {
            toast("Paste a link first", ToastTone.Bad)
        } else {
            Downloads.add(link, Prefs.token)
            input = ""
            toast("Queued that link", ToastTone.Plain)
        }
    }
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(bottom = PebbleDim.navClearance)
            .background(pebble.bg)
            .padding(horizontal = PebbleDim.gutter)
            .imePadding(),
    ) {
        Text(
            text = "${Prefs.parts} connection(s) per file · ${Prefs.concurrent} at a time · " +
                if (Prefs.speedKb > 0) "capped at ${Prefs.speedKb} KB/s" else "no speed cap",
            style = PebbleType.caption,
            color = pebble.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        PebbleTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = "Paste a link (GoFile, Pixeldrain, temp.sh…)",
            leading = PebbleIcons.Link,
            onSubmit = start,
        )
        Spacer(Modifier.height(8.dp))
        PebblePrimaryButton(text = "Download", icon = PebbleIcons.Download, onClick = start)
    }
    }
}

@Composable
private fun TaskCard(
    task: DownloadTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
) {
    val pal = pebble
    PebbleCard {
        Column(
            Modifier
                .animateContentSize()
                .padding(horizontal = PebbleDim.cardPad, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KindTile(Fmt.kindOf(task.name, task.mime))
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
                        line(task),
                        style = PebbleType.body,
                        color = if (task.status == DownloadStatus.ERROR) pal.danger else pal.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                when (task.status) {
                    DownloadStatus.RUNNING -> PebbleProgressRing(task.fraction, size = 42.dp, stroke = 4.dp) {
                        Text("${(task.fraction * 100).toInt()}%", style = PebbleType.tab, color = pal.ink)
                    }
                    DownloadStatus.RESOLVING, DownloadStatus.QUEUED -> PebbleSpinner(size = 20.dp)
                    DownloadStatus.DONE -> PebbleRoundButton(
                        icon = PebbleIcons.Play,
                        description = "Open",
                        onClick = onOpen,
                        filled = true,
                        size = 38.dp,
                        iconSize = 16.dp,
                    )
                    else -> PebbleRoundButton(
                        icon = PebbleIcons.Refresh,
                        description = "Retry",
                        onClick = onRetry,
                        size = 38.dp,
                        iconSize = 18.dp,
                    )
                }
            }

            if (task.status == DownloadStatus.RUNNING || task.status == DownloadStatus.PAUSED) {
                Spacer(Modifier.height(12.dp))
                PebbleProgressBar(task.fraction)
            }

            if (task.status == DownloadStatus.RUNNING) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PebbleBadge("${Fmt.size(task.done)} / ${Fmt.size(task.total)}")
                    PebbleBadge(Fmt.speed(task.speed))
                    if (task.eta > 0) PebbleBadge(Fmt.eta(task.eta))
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (task.status) {
                    DownloadStatus.RUNNING -> {
                        PebblePill("Pause", onClick = onPause, icon = PebbleIcons.Pause)
                        PebblePill("Cancel", onClick = onCancel, icon = PebbleIcons.Close)
                    }
                    DownloadStatus.QUEUED, DownloadStatus.RESOLVING -> {
                        PebblePill("Cancel", onClick = onCancel, icon = PebbleIcons.Close)
                    }
                    DownloadStatus.PAUSED -> {
                        PebblePill("Resume", onClick = onResume, selected = true, icon = PebbleIcons.Play)
                        PebblePill("Cancel", onClick = onCancel, icon = PebbleIcons.Close)
                    }
                    DownloadStatus.ERROR, DownloadStatus.CANCELLED -> {
                        PebblePill("Retry", onClick = onRetry, selected = true, icon = PebbleIcons.Refresh)
                        PebblePill("Remove", onClick = onRemove, icon = PebbleIcons.Trash)
                    }
                    DownloadStatus.DONE -> {
                        PebblePill("Open", onClick = onOpen, selected = true, icon = PebbleIcons.ArrowForward)
                        PebblePill("Remove", onClick = onRemove, icon = PebbleIcons.Trash)
                    }
                }
            }

            if (task.sha256.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "SHA-256 ${task.sha256}",
                    style = PebbleType.caption,
                    color = pal.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun line(task: DownloadTask): String =
    when (task.status) {
        DownloadStatus.RESOLVING -> "Reading the link…"
        DownloadStatus.QUEUED -> "Queued · ${Fmt.size(task.total)}"
        DownloadStatus.RUNNING ->
            "${Http.hostOf(task.url).ifEmpty { "file" }} · ${Fmt.size(task.done)} of ${Fmt.size(task.total)} · ${Fmt.speed(task.speed)}"
        DownloadStatus.PAUSED -> "Paused at ${Fmt.percent(task.done, task.total)}% — resumes where it stopped"
        DownloadStatus.DONE -> "Saved · ${Fmt.size(task.total)}"
        DownloadStatus.ERROR -> task.error.ifBlank { "Download failed" }
        DownloadStatus.CANCELLED -> "Cancelled"
    }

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
        Text(value, style = PebbleType.stat, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = PebbleType.statLabel, color = pal.muted, maxLines = 1)
    }
}
