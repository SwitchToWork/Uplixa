package com.uplixam3e.ui.screens

import android.net.Uri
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uplixam3e.core.Fmt
import com.uplixam3e.core.LinkStore
import com.uplixam3e.core.Prefs
import com.uplixam3e.net.Providers
import com.uplixam3e.net.RemoteFile
import com.uplixam3e.net.SendIo
import com.uplixam3e.net.SshParser
import com.uplixam3e.net.SshServer
import com.uplixam3e.net.Uploader
import com.uplixam3e.ui.pebble.OverlayScope
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.PebbleProgressBar
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleTextField
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebblePrimaryButton
import com.uplixam3e.ui.pebble.PebbleSecondaryButton
import com.uplixam3e.ui.pebble.PebbleToggleRow
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Copies a link without leaving the page. */
private fun copyToClipboard(
    context: android.content.Context,
    url: String,
) {
    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Uplixa", url))
}

/**
 * A Linux build server, over SSH.
 *
 * The shape of the problem: a ROM is compiled on a Linux box, and when it finishes the zip sits in
 * `out/target/product/<codename>/`. Moving it to a host is a terminal job — `curl -T` or rclone —
 * which is exactly the job this page does without a terminal: connect, look, and when a zip stops
 * growing, pull it and send it on to the host already chosen in Upload.
 */
@Composable
fun ServerScreen(
    onBack: () -> Unit,
    toast: (String, ToastTone) -> Unit,
) {
    val pal = pebble
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    var host by remember { mutableStateOf(Prefs.sshHost) }
    var port by remember { mutableStateOf(Prefs.sshPort.toString()) }
    var user by remember { mutableStateOf(Prefs.sshUser) }
    var password by remember { mutableStateOf(Prefs.sshPassword) }
    var folder by remember { mutableStateOf(Prefs.sshDir) }
    var watching by remember { mutableStateOf(false) }

    var session by remember { mutableStateOf<SshServer?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Not connected") }
    var files by remember { mutableStateOf(listOf<RemoteFile>()) }
    var progress by remember { mutableStateOf(0f) }
    var progressText by remember { mutableStateOf("") }
    var lastLink by remember { mutableStateOf("") }
    var pasted by remember { mutableStateOf("") }

    OverlayScope()

    fun saveSettings() {
        Prefs.sshHost = host
        Prefs.sshPort = port.toIntOrNull() ?: 22
        Prefs.sshUser = user
        Prefs.sshPassword = password
        Prefs.sshDir = folder
    }

    fun connect(then: () -> Unit = {}) {
        saveSettings()
        busy = true
        status = "Connecting to $host…"
        scope.launch {
            // No user name given? A server hands over an address and a password, so try the accounts
            // one of those is almost always for, and remember whichever answers.
            val candidates =
                if (user.trim().isEmpty()) {
                    listOf("root", "ubuntu", "user", "admin", "debian")
                } else {
                    listOf(user.trim())
                }
            var made: SshServer? = null
            var failure: String? = null
            for (candidate in candidates) {
                val attempt = SshServer(host.trim(), port.toIntOrNull() ?: 22, candidate, password)
                status = "Connecting as $candidate…"
                failure = withContext(Dispatchers.IO) { attempt.connect() }
                if (failure == null) {
                    made = attempt
                    user = candidate
                    Prefs.sshUser = candidate
                    break
                }
                // Only a refused login is worth another name; a bad address or port is the same
                // answer for every account.
                val retryable =
                    failure.contains("refused that user name", true) ||
                        failure.contains("Auth fail", true)
                if (!retryable) break
            }
            val server = made
            busy = false
            if (failure == null && server != null) {
                session = server
                status = "Connected as $user"
                val listed = withContext(Dispatchers.IO) { server.findBuilds(folder) }
                files = listed
                status =
                    if (listed.isEmpty()) {
                        "Connected — no zip in ${folder.ifBlank { "the home folder" }} yet"
                    } else {
                        "Connected — ${listed.size} build(s)"
                    }
                then()
            } else {
                session = null
                status = failure ?: "Could not connect."
                toast(status, ToastTone.Bad)
            }
        }
    }

    /** Pulls one build and sends it to the host chosen in Upload. */
    fun pullAndUpload(remote: RemoteFile) {
        val current = session ?: return
        busy = true
        progress = 0f
        progressText = "Pulling ${remote.name}…"
        scope.launch {
            val target = File(context.cacheDir, "builds/${remote.name}")
            val pullError =
                withContext(Dispatchers.IO) {
                    current.download(
                        remote = remote,
                        local = target,
                        onProgress = { done, total ->
                            progress = if (total > 0) done.toFloat() / total else 0f
                            progressText = "Pulling ${Fmt.size(done)} of ${Fmt.size(total)}"
                        },
                    )
                }
            if (pullError != null) {
                busy = false
                progressText = ""
                status = pullError
                toast(pullError, ToastTone.Bad)
                return@launch
            }

            progressText = "Uploading to ${Providers.get(Prefs.provider)?.name ?: "the chosen host"}…"
            progress = 0f
            val result =
                withContext(Dispatchers.IO) {
                    Uploader.upload(
                        context = context,
                        uri = Uri.fromFile(target),
                        name = remote.name,
                        size = target.length(),
                        mime = "application/zip",
                        host = Providers.get(Prefs.provider) ?: Providers.ordered().first(),
                        token = Prefs.token,
                        server = Prefs.server,
                        io =
                            SendIo(
                                onProgress = { done, total ->
                                    progress = if (total > 0) done.toFloat() / total else 0f
                                    progressText = "Uploading ${Fmt.size(done)} of ${Fmt.size(total)}"
                                },
                            ),
                    )
                }
            busy = false
            progressText = ""
            if (result.ok && result.url.isNotEmpty()) {
                lastLink = result.url
                status = "Uploaded ${remote.name}"
                LinkStore.add(
                    url = result.url,
                    name = remote.name,
                    size = target.length(),
                    provider = Providers.get(Prefs.provider)?.name ?: "Upload",
                )
                toast("${remote.name} uploaded", ToastTone.Ok)
                runCatching { target.delete() }
            } else {
                status = result.error.ifEmpty { "The upload failed." }
                toast(status, ToastTone.Bad)
            }
        }
    }

    // The watcher: every twenty seconds, look again. A zip whose size has stopped changing is a zip
    // the build has finished writing.
    LaunchedEffect(watching, session) {
        if (!watching) return@LaunchedEffect
        var previous = mutableMapOf<String, Long>()
        while (watching) {
            val current = session ?: break
            val listed = withContext(Dispatchers.IO) { current.findBuilds(Prefs.sshDir) }
            if (listed.isNotEmpty()) {
                files = listed
                val candidate =
                    listed.firstOrNull { remote ->
                        val before = previous[remote.path]
                        before != null && before == remote.size && remote.size > 0
                    }
                if (candidate != null && Prefs.sshAutoUpload && !busy) {
                    previous.remove(candidate.path)
                    pullAndUpload(candidate)
                }
                previous = listed.associate { it.path to it.size }.toMutableMap()
            }
            delay(20_000)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
    ) {
        item {
            PebbleTopBar(
                eyebrow = if (session != null) host else "SSH",
                title = "Build server",
                onBack = onBack,
                actions = { PebbleBadge(if (session != null) "connected" else "offline") },
            )
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                PebbleCard {
                    Column(Modifier.padding(PebbleDim.cardPad)) {
                        Text("Paste the server details", style = PebbleType.eyebrow, color = pal.muted)
                        Spacer(Modifier.height(8.dp))
                        // Servers hand out a line, not a form — "ssh user@host -p5156", or the
                        // three lines with the password. Either fills the fields below.
                        PebbleTextField(
                            value = pasted,
                            onValueChange = { pasted = it },
                            placeholder = "ssh user@host -p5156",
                            singleLine = false,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PebblePill(
                                text = "Use it",
                                onClick = {
                                    val found = SshParser.parse(pasted)
                                    if (found.isEmpty) {
                                        toast("Nothing in that looked like a server", ToastTone.Bad)
                                    } else {
                                        if (found.user.isNotEmpty()) user = found.user
                                        if (found.host.isNotEmpty()) host = found.host
                                        port = found.port.toString()
                                        if (found.password.isNotEmpty()) password = found.password
                                        status =
                                            "Read ${found.user.ifEmpty { "?" }}@${found.host.ifEmpty { "?" }}:" +
                                                "${found.port}"
                                        saveSettings()
                                    }
                                },
                                selected = true,
                                icon = PebbleIcons.ContentPaste,
                            )
                            if (pasted.isNotEmpty()) {
                                PebblePill("Clear", onClick = { pasted = "" })
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Text("Server", style = PebbleType.eyebrow, color = pal.muted)
                        Spacer(Modifier.height(8.dp))
                        PebbleTextField(
                            value = host,
                            onValueChange = { host = it },
                            placeholder = "build.example.in",
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PebbleTextField(
                                value = port,
                                onValueChange = { port = it.filter { c -> c.isDigit() }.take(5) },
                                placeholder = "22",
                                modifier = Modifier.weight(0.35f),
                                keyboardType = KeyboardType.Number,
                            )
                            PebbleTextField(
                                value = user,
                                onValueChange = { user = it },
                                placeholder = "user (optional)",
                                modifier = Modifier.weight(0.65f),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        // Masked here rather than by the field: the field is used everywhere else
                        // for links and tokens, which are meant to be read back.
                        PebbleTextField(
                            value = password,
                            onValueChange = { password = it },
                            placeholder = "password",
                        )
                        if (password.isNotEmpty()) {
                            Text(
                                "•".repeat(password.length.coerceAtMost(24)),
                                style = PebbleType.caption,
                                color = pal.muted,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        PebbleTextField(
                            value = folder,
                            onValueChange = { folder = it },
                            placeholder = "out/target/product",
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Address and password are enough: with the user name left empty the app " +
                                "tries root, ubuntu, user, admin and debian, and keeps the one that " +
                                "answers. The password stays in this app's private storage on this " +
                                "phone and is sent only to the server typed here.",
                            style = PebbleType.caption,
                            color = pal.muted,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PebblePrimaryButton(
                        text = if (session == null) "Connect" else "Refresh",
                        icon = if (session == null) PebbleIcons.Computer else PebbleIcons.Refresh,
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                        onClick = {
                            if (session == null) {
                                connect()
                            } else {
                                saveSettings()
                                scope.launch {
                                    val listed = withContext(Dispatchers.IO) { session?.findBuilds(folder) }
                                    files = listed.orEmpty()
                                    status = "Connected — ${files.size} build(s)"
                                }
                            }
                        },
                    )
                    if (session != null) {
                        PebbleSecondaryButton(text = "Disconnect", onClick = {
                            watching = false
                            session?.close()
                            session = null
                            files = emptyList()
                            status = "Not connected"
                        })
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(status, style = PebbleType.body, color = pal.muted)

                if (progressText.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(progressText, style = PebbleType.caption, color = pal.accentDeep)
                    Spacer(Modifier.height(6.dp))
                    PebbleProgressBar(progress = progress)
                }

                Spacer(Modifier.height(14.dp))
                PebbleCard {
                    PebbleToggleRow(
                        icon = PebbleIcons.CloudUpload,
                        title = "Send every finished build",
                        subtitle =
                            "While the app is open, a zip whose size has stopped changing is pulled " +
                                "and uploaded to ${Providers.get(Prefs.provider)?.name ?: "the chosen host"} on its own.",
                        checked = Prefs.sshAutoUpload,
                        onCheckedChange = { Prefs.sshAutoUpload = it },
                    )
                }

                Spacer(Modifier.height(10.dp))
                PebbleToggleRow(
                    icon = PebbleIcons.Refresh,
                    title = "Watch the build folder",
                    subtitle = "Look again every twenty seconds.",
                    checked = watching,
                    onCheckedChange = {
                        watching = it
                        if (it && session == null) connect()
                    },
                )

                if (lastLink.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    PebbleCard {
                        Column(Modifier.padding(PebbleDim.cardPad)) {
                            Text("Last upload", style = PebbleType.eyebrow, color = pal.muted)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                lastLink,
                                style = PebbleType.caption,
                                color = pal.accentDeep,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PebblePill(
                                    "Copy",
                                    onClick = {
                                        copyToClipboard(context, lastLink)
                                        toast("Link copied", ToastTone.Ok)
                                    },
                                    selected = true,
                                    icon = PebbleIcons.ContentCopy,
                                )
                                PebblePill("Open", onClick = {
                                    runCatching { uriHandler.openUri(lastLink) }
                                })
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    "Builds in ${folder.ifBlank { "the home folder" }}",
                    style = PebbleType.eyebrow,
                    color = pal.muted,
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        if (files.isEmpty()) {
            item {
                Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                    Text(
                        if (session == null) {
                            "Connect to see the zips in the build folder."
                        } else {
                            "No zip yet. Start the build on the server; this page will find it."
                        },
                        style = PebbleType.body,
                        color = pal.muted,
                    )
                }
            }
        }

        items(files, key = { it.path }) { remote ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = PebbleDim.gutter, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PebbleCard {
                    Column(Modifier.padding(PebbleDim.cardPad)) {
                        Text(
                            remote.name,
                            style = PebbleType.row,
                            color = pal.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${Fmt.size(remote.size)} · ${Fmt.ago(remote.modified)}",
                            style = PebbleType.caption,
                            color = pal.muted,
                        )
                        Spacer(Modifier.height(10.dp))
                        PebblePill(
                            text = "Pull & upload",
                            onClick = { pullAndUpload(remote) },
                            selected = true,
                            icon = PebbleIcons.CloudUpload,
                        )
                    }
                }
            }
        }
    }
}
