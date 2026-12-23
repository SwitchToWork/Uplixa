package com.uplixa.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.Properties
import java.util.concurrent.atomic.AtomicBoolean

/* ------------------------------------------------------------------ state */

enum class JobState { QUEUED, RUNNING, DONE, ERROR, CANCELLED }

class UploadRow(
    val file: File,
    val host: String,
) {
    var sent by mutableStateOf(0L)
    var state by mutableStateOf(JobState.QUEUED)
    var url by mutableStateOf("")
    var error by mutableStateOf("")
    val fraction: Float get() = if (file.length() > 0) sent.toFloat() / file.length() else 0f
}

class DownloadRow(
    val source: String,
    val target: File,
) {
    var done by mutableStateOf(0L)
    var total by mutableStateOf(0L)
    var state by mutableStateOf(JobState.QUEUED)
    var error by mutableStateOf("")
    val cancel = AtomicBoolean(false)
    val fraction: Float get() = if (total > 0) done.toFloat() / total else 0f
}

class LinkRow(
    val url: String,
    val name: String,
    val host: String,
    val at: Long = System.currentTimeMillis(),
)

class DesktopState {
    var room by mutableStateOf(Room.SAGE_LIGHT)
    var hostId by mutableStateOf("gofile")
    var token by mutableStateOf("")
    var server by mutableStateOf("")
    var folder by mutableStateOf(defaultFolder())
    var tab by mutableStateOf(0)
    var status by mutableStateOf("")

    val uploads = mutableStateListOf<UploadRow>()
    val downloads = mutableStateListOf<DownloadRow>()
    val links = mutableStateListOf<LinkRow>()

    val host: Host get() = Hosts.get(hostId)

    fun load() {
        val file = settingsFile()
        if (!file.exists()) return
        runCatching {
            val props = Properties()
            file.inputStream().use { props.load(it) }
            room = Room.entries.firstOrNull { it.name == props.getProperty("room") } ?: Room.SAGE_LIGHT
            hostId = props.getProperty("host", "gofile")
            token = props.getProperty("token", "")
            server = props.getProperty("server", "")
            folder = props.getProperty("folder", defaultFolder())
            props.getProperty("links", "").split('\n').filter { it.isNotBlank() }.take(200).forEach { line ->
                val parts = line.split('\t')
                if (parts.size >= 3) links += LinkRow(parts[0], parts[1], parts[2])
            }
        }
    }

    fun save() {
        runCatching {
            val file = settingsFile()
            file.parentFile?.mkdirs()
            val props = Properties()
            props.setProperty("room", room.name)
            props.setProperty("host", hostId)
            props.setProperty("token", token)
            props.setProperty("server", server)
            props.setProperty("folder", folder)
            props.setProperty("links", links.take(200).joinToString("\n") { "${it.url}\t${it.name}\t${it.host}" })
            file.outputStream().use { props.store(it, "Uplixa settings") }
        }
    }

    fun remember(url: String, name: String) {
        if (url.isBlank()) return
        links.add(0, LinkRow(url, name, Hosts.get(hostId).name))
        save()
    }
}

private fun home(): File = File(System.getProperty("user.home"))

private fun defaultFolder(): String = File(home(), "Downloads/Uplixa").absolutePath

private fun settingsFile(): File {
    val os = System.getProperty("os.name").lowercase()
    val dir =
        when {
            os.contains("win") -> File(System.getenv("APPDATA") ?: home().absolutePath, "Uplixa")
            os.contains("mac") -> File(home(), "Library/Application Support/Uplixa")
            else -> File(System.getenv("XDG_CONFIG_HOME") ?: File(home(), ".config").absolutePath, "uplixa")
        }
    return File(dir, "settings.properties")
}

/* -------------------------------------------------------------------- app */

fun main() =
    application {
        val state = remember { DesktopState().also { it.load() } }
        Window(
            onCloseRequest = {
                state.save()
                exitApplication()
            },
            title = "Uplixa",
            state = rememberWindowState(width = 1120.dp, height = 820.dp),
        ) {
            CompositionLocalProvider(LocalPal provides Palettes.of(state.room)) {
                PebblePage {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) {
                            when (state.tab) {
                                0 -> UploadScreen(state)
                                1 -> DownloadScreen(state)
                                2 -> LinksScreen(state)
                                else -> SettingsScreen(state)
                            }
                        }
                        PebbleNavBar(
                            tabs =
                                listOf(
                                    "Upload" to Icons.Rounded.Upload,
                                    "Download" to Icons.Rounded.Download,
                                    "Links" to Icons.Rounded.Link,
                                    "Settings" to Icons.Rounded.Settings,
                                ),
                            selected = state.tab,
                            onSelect = { state.tab = it },
                        )
                    }
                }
            }
        }
    }

/* ---------------------------------------------------------------- screens */

@Composable
private fun UploadScreen(state: DesktopState) {
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        PebbleTopBar(eyebrow = "${Hosts.all.size} hosts", title = "Upload") {
            PebbleBadge(if (state.uploads.any { it.state == JobState.RUNNING }) "working" else "ready")
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dim.gutter),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                PebbleCard {
                    Column(Modifier.padding(Dim.cardPad)) {
                        Text("Sending to", style = Type.eyebrow, color = pal.muted)
                        Text(state.host.name, style = Type.heading, color = pal.ink)
                        Spacer(Modifier.height(6.dp))
                        Text(state.host.note, style = Type.body, color = pal.muted)
                        Spacer(Modifier.height(10.dp))
                        PebbleBadge(state.host.limit)
                    }
                }
                Spacer(Modifier.height(12.dp))
                PebblePrimaryButton(
                    text = "Choose a file",
                    icon = Icons.Rounded.Upload,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val files = pickFiles()
                    if (files.isEmpty()) return@PebblePrimaryButton
                    files.forEach { file ->
                        val row = UploadRow(file, state.hostId)
                        state.uploads.add(0, row)
                        scope.launch {
                            row.state = JobState.RUNNING
                            val outcome =
                                withContext(Dispatchers.IO) {
                                    Uploader.upload(
                                        file = file,
                                        host = Hosts.get(row.host),
                                        token = state.token,
                                        serverUrl = state.server,
                                        send =
                                            Send(
                                                onProgress = { sent, _ -> row.sent = sent },
                                                cancelled = { row.state == JobState.CANCELLED },
                                            ),
                                    )
                                }
                            row.sent = file.length()
                            if (outcome.ok) {
                                row.state = JobState.DONE
                                row.url = outcome.url
                                state.remember(outcome.url, file.name)
                            } else {
                                row.state = JobState.ERROR
                                row.error = outcome.error
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Recent uploads", style = Type.eyebrow, color = pal.muted)
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.uploads.isEmpty()) {
                        PebbleEmpty(
                            icon = Icons.Rounded.Upload,
                            title = "Nothing uploading",
                            body = "Choose a file, or drop one on the window.",
                        )
                    }
                    state.uploads.forEach { row -> UploadCard(row, state) }
                }
            }
            Column(Modifier.width(280.dp)) {
                Text("Hosts", style = Type.eyebrow, color = pal.muted)
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Hosts.all.forEach { host ->
                        HostRow(host, selected = host.id == state.hostId) {
                            state.hostId = host.id
                            state.save()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostRow(
    host: Host,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val pal = LocalPal.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dim.panel))
            .background(if (selected) pal.soft else pal.card)
            .padding(12.dp)
            .clip(RoundedCornerShape(Dim.panel))
            .padding(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(host.name, style = Type.row, color = pal.ink, maxLines = 1, modifier = Modifier.weight(1f))
            if (selected) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(pal.accent))
            }
        }
        Text(host.limit, style = Type.caption, color = pal.muted, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        PebblePill(text = if (selected) "Selected" else "Use", onClick = onClick, selected = selected)
    }
}

@Composable
private fun UploadCard(
    row: UploadRow,
    state: DesktopState,
) {
    val pal = LocalPal.current
    PebbleCard {
        Column(Modifier.padding(Dim.cardPad)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(row.file.name, style = Type.row, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when (row.state) {
                            JobState.QUEUED -> "Queued · ${size(row.file.length())}"
                            JobState.RUNNING -> "${size(row.sent)} of ${size(row.file.length())}"
                            JobState.DONE -> "Uploaded · ${size(row.file.length())} · ${Hosts.get(row.host).name}"
                            JobState.ERROR -> row.error
                            JobState.CANCELLED -> "Cancelled"
                        },
                        style = Type.caption,
                        color = if (row.state == JobState.ERROR) pal.danger else pal.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                if (row.state == JobState.DONE) {
                    PebblePill("Copy link", onClick = { copy(row.url) }, selected = true, icon = Icons.Rounded.ContentCopy)
                } else if (row.state == JobState.RUNNING) {
                    PebblePill("Cancel", onClick = { row.state = JobState.CANCELLED })
                } else {
                    PebblePill("Remove", onClick = { state.uploads.remove(row) })
                }
            }
            if (row.state == JobState.RUNNING) {
                Spacer(Modifier.height(10.dp))
                PebbleBar(row.fraction)
            }
            if (row.state == JobState.DONE && row.url.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(row.url, style = Type.caption, color = pal.accentDeep, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun DownloadScreen(state: DesktopState) {
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }

    fun start() {
        val link = input.trim()
        if (link.isEmpty()) {
            state.status = "Paste a link first"
            return
        }
        val name = link.substringAfterLast('/').substringBefore('?').ifEmpty { "download-${System.currentTimeMillis()}" }
        val target = File(state.folder, name)
        val row = DownloadRow(link, target)
        state.downloads.add(0, row)
        input = ""
        scope.launch {
            row.state = JobState.RUNNING
            val outcome =
                withContext(Dispatchers.IO) {
                    Downloader.download(
                        url = link,
                        target = target,
                        send =
                            Send(onProgress = { done, total ->
                                row.done = done
                                if (total > 0) row.total = total
                            }),
                        cancel = row.cancel,
                    )
                }
            if (outcome.ok) {
                row.state = JobState.DONE
                if (row.total == 0L) row.total = target.length()
            } else {
                row.state = JobState.ERROR
                row.error = outcome.error
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        PebbleTopBar(eyebrow = state.folder, title = "Download") {
            PebblePill("Open folder", onClick = { openFolder(state.folder) }, icon = Icons.Rounded.Folder)
        }
        Column(Modifier.padding(horizontal = Dim.gutter)) {
            PebbleField(value = input, onValueChange = { input = it }, placeholder = "Paste a link (GoFile, Pixeldrain, temp.sh…)")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PebblePrimaryButton(text = "Download", icon = Icons.Rounded.Download, modifier = Modifier.weight(1f)) { start() }
            }
            if (state.status.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(state.status, style = Type.caption, color = pal.muted)
            }
            Spacer(Modifier.height(16.dp))
            Text("Downloads", style = Type.eyebrow, color = pal.muted)
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.downloads.isEmpty()) {
                    PebbleEmpty(Icons.Rounded.Download, "Nothing downloaded", "Paste a link above and it lands in ${state.folder}.")
                }
                state.downloads.forEach { row ->
                    PebbleCard {
                        Column(Modifier.padding(Dim.cardPad)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(row.target.name, style = Type.row, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        when (row.state) {
                                            JobState.RUNNING ->
                                                if (row.total > 0) {
                                                    "${size(row.done)} of ${size(row.total)} · ${percent(row.done, row.total)}%"
                                                } else {
                                                    "Downloading · ${size(row.done)}"
                                                }
                                            JobState.DONE -> "Saved · ${size(row.target.length())}"
                                            JobState.ERROR -> row.error
                                            else -> "Queued"
                                        },
                                        style = Type.caption,
                                        color = if (row.state == JobState.ERROR) pal.danger else pal.muted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                when (row.state) {
                                    JobState.RUNNING -> PebblePill("Cancel", onClick = { row.cancel.set(true) })
                                    JobState.DONE -> PebblePill(
                                        "Show",
                                        onClick = { reveal(row.target) },
                                        selected = true,
                                        icon = Icons.Rounded.Folder,
                                    )
                                    else -> PebblePill("Retry", onClick = { row.cancel.set(false) }, icon = Icons.Rounded.Refresh)
                                }
                            }
                            if (row.state == JobState.RUNNING) {
                                Spacer(Modifier.height(10.dp))
                                PebbleBar(row.fraction)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinksScreen(state: DesktopState) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxSize()) {
        PebbleTopBar(eyebrow = "${state.links.size} links", title = "Links")
        Column(Modifier.padding(horizontal = Dim.gutter)) {
            if (state.links.isEmpty()) {
                PebbleEmpty(Icons.Rounded.Link, "No links yet", "Every finished upload is kept here.")
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.links.forEach { link ->
                    PebbleCard {
                        Column(Modifier.padding(Dim.cardPad)) {
                            Text(link.name, style = Type.row, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(link.host, style = Type.caption, color = pal.muted)
                            Spacer(Modifier.height(6.dp))
                            Text(link.url, style = Type.caption, color = pal.accentDeep, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PebblePill("Copy", onClick = { copy(link.url) }, selected = true, icon = Icons.Rounded.ContentCopy)
                                PebblePill("Open", onClick = { browse(link.url) })
                                PebblePill("Forget", onClick = { state.links.remove(link); state.save() })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(state: DesktopState) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxSize()) {
        PebbleTopBar(eyebrow = "Uplixa · 1.0.0", title = "Settings")
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Dim.gutter).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Appearance", style = Type.eyebrow, color = pal.muted)
            PebbleCard {
                Column(Modifier.padding(Dim.cardPad)) {
                    Room.entries.chunked(3).forEach { rowRooms ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                            rowRooms.forEach { room ->
                                PebblePill(
                                    text = room.label,
                                    onClick = { state.room = room; state.save() },
                                    selected = room == state.room,
                                )
                            }
                        }
                    }
                }
            }

            Text("Uploads", style = Type.eyebrow, color = pal.muted)
            PebbleCard {
                Column(Modifier.padding(Dim.cardPad)) {
                    Text("API key (Pixeldrain)", style = Type.row, color = pal.ink)
                    Spacer(Modifier.height(8.dp))
                    PebbleField(value = state.token, onValueChange = { state.token = it; state.save() }, placeholder = "Paste a key")
                    Spacer(Modifier.height(14.dp))
                    Text("Your server's URL", style = Type.row, color = pal.ink)
                    Spacer(Modifier.height(8.dp))
                    PebbleField(value = state.server, onValueChange = { state.server = it; state.save() }, placeholder = "https://example.com/upload")
                }
            }

            Text("Downloads", style = Type.eyebrow, color = pal.muted)
            PebbleCard {
                Column(Modifier.padding(Dim.cardPad)) {
                    Text("Folder", style = Type.row, color = pal.ink)
                    Spacer(Modifier.height(8.dp))
                    PebbleField(value = state.folder, onValueChange = { state.folder = it; state.save() }, placeholder = defaultFolder())
                    Spacer(Modifier.height(10.dp))
                    PebbleSecondaryButton(text = "Choose a folder", icon = Icons.Rounded.Folder) {
                        val chosen = pickFolder()
                        if (chosen != null) {
                            state.folder = chosen
                            state.save()
                        }
                    }
                }
            }

            Text(
                "Wormhole and Google Drive are phone-only: Wormhole needs the encrypted chunk upload the " +
                    "phone app carries, and Drive is written through Android's own file picker.",
                style = Type.caption,
                color = pal.muted,
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

/* ---------------------------------------------------------------- helpers */

private fun pickFiles(): List<File> {
    val dialog = FileDialog(null as Frame?, "Choose files to upload", FileDialog.LOAD)
    dialog.isMultipleMode = true
    dialog.isVisible = true
    return dialog.files?.toList().orEmpty()
}

private fun pickFolder(): String? {
    val dialog = FileDialog(null as Frame?, "Choose a download folder", FileDialog.SAVE)
    dialog.isVisible = true
    val dir = dialog.directory ?: return null
    val file = dialog.file ?: return dir
    return File(dir, file).absolutePath
}

private fun copy(text: String) {
    val clipboard = java.awt.Toolkit.getDefaultToolkit().systemClipboard
    clipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
}

private fun browse(url: String) {
    runCatching { Desktop.getDesktop().browse(java.net.URI(url)) }
}

private fun reveal(file: File) {
    runCatching {
        val target = if (file.isDirectory) file else file.parentFile
        Desktop.getDesktop().open(target)
    }
}

private fun openFolder(path: String) {
    runCatching { Desktop.getDesktop().open(File(path).also { it.mkdirs() }) }
}

private fun size(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit += 1
    }
    return if (unit == 0) "${value.toInt()} ${units[unit]}" else String.format("%.1f %s", value, units[unit])
}

private fun percent(
    done: Long,
    total: Long,
): Int = if (total <= 0) 0 else ((done * 100) / total).toInt().coerceIn(0, 100)
