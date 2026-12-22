package com.uplixam3e.net

import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.uplixam3e.core.Fmt
import com.uplixam3e.core.Logs
import com.uplixam3e.core.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class DownloadStatus { RESOLVING, QUEUED, RUNNING, DONE, ERROR, CANCELLED, PAUSED }

data class DownloadTask(
    val id: String,
    val source: String,
    val name: String = "file",
    val url: String = "",
    val mime: String = "application/octet-stream",
    val cookie: String = "",
    val localUri: String = "",
    val total: Long = 0,
    val done: Long = 0,
    val speed: Long = 0,
    val eta: Long = 0,
    val status: DownloadStatus = DownloadStatus.RESOLVING,
    val error: String = "",
    val sha256: String = "",
    val segments: List<Long> = emptyList(),
    val startedAt: Long = 0,
) {
    val fraction: Float get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
    val finished: Boolean get() = status == DownloadStatus.DONE || status == DownloadStatus.ERROR || status == DownloadStatus.CANCELLED
}

/**
 * The download engine. Streams a pasted link straight to the Downloads folder, showing progress,
 * size, speed and time left, with a progress notification. Several downloads run at once, each in
 * up to sixteen connections.
 *
 * It keeps the same promises as the original Uplixa: a host that answers 403 or 429 to parallel
 * parts is remembered for the rest of the run and falls back to one connection; a paused download
 * keeps the bytes it already has; Wi-Fi-only is a hard stop with a reason on the row.
 */
object Downloads {
    private const val SEGMENT_MIN = 2L * 1024 * 1024
    private const val PERSIST_KEY = "downloads_json"

    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks

    /** Called whenever something starts or stops, so the service can be held open or let go. */
    var onActivityChanged: (() -> Unit)? = null

    private val jobs = mutableMapOf<String, Job>()
    private val flags = mutableMapOf<String, Flags>()
    private val hostsWithoutParts = mutableSetOf<String>()

    private class Flags {
        val cancel = AtomicBoolean(false)
        val pause = AtomicBoolean(false)
    }

    private var initialised = false

    fun init(context: Context) {
        if (initialised) return
        app = context.applicationContext
        initialised = true
        restore()
    }

    /* ------------------------------------------------------------------- queue */

    fun add(
        link: String,
        token: String,
    ): DownloadTask {
        val task =
            DownloadTask(
                id = "d" + UUID.randomUUID().toString().take(8),
                source = link.trim(),
                status = DownloadStatus.RESOLVING,
            )
        publish(_tasks.value + task)
        val job =
            scope.launch {
                resolveThenRun(task.id, token)
            }
        jobs[task.id] = job
        Logs.add("download", "added ${task.source}")
        return task
    }

    fun pause(id: String) {
        flags[id]?.pause?.set(true)
        update(id) { it.copy(status = DownloadStatus.PAUSED, speed = 0, eta = 0) }
        Logs.add("download", "pause requested $id")
    }

    fun resume(id: String) {
        val task = find(id) ?: return
        if (task.status != DownloadStatus.PAUSED && task.status != DownloadStatus.ERROR) return
        flags[id] = Flags()
        update(id) { it.copy(status = DownloadStatus.QUEUED, error = "") }
        val job = scope.launch { runTask(id) }
        jobs[id] = job
    }

    fun cancel(id: String) {
        flags[id]?.cancel?.set(true)
        jobs[id]?.cancel()
        update(id) { it.copy(status = DownloadStatus.CANCELLED, speed = 0, eta = 0, error = "Cancelled") }
        Logs.add("download", "cancelled $id")
        notifyActivity()
    }

    fun retry(id: String) {
        val task = find(id) ?: return
        update(id) {
            it.copy(
                status = DownloadStatus.QUEUED,
                done = 0,
                speed = 0,
                eta = 0,
                error = "",
                segments = emptyList(),
            )
        }
        flags[id] = Flags()
        jobs[id] = scope.launch { runTask(id) }
    }

    fun remove(id: String) {
        flags[id]?.cancel?.set(true)
        jobs[id]?.cancel()
        jobs.remove(id)
        flags.remove(id)
        publish(_tasks.value.filterNot { it.id == id })
        Logs.add("download", "removed $id")
    }

    fun clearFinished() {
        publish(_tasks.value.filterNot { it.finished })
    }

    fun hasActive(): Boolean = _tasks.value.any { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.RESOLVING }

    private fun find(id: String): DownloadTask? = _tasks.value.firstOrNull { it.id == id }

    private fun update(
        id: String,
        change: (DownloadTask) -> DownloadTask,
    ) {
        publish(_tasks.value.map { if (it.id == id) change(it) else it })
    }

    private fun publish(list: List<DownloadTask>) {
        _tasks.value = list
        persist()
        notifyActivity()
    }

    private fun notifyActivity() {
        onActivityChanged?.invoke()
    }

    /* ------------------------------------------------------------------ resolve */

    private suspend fun resolveThenRun(
        id: String,
        token: String,
    ) {
        val task = find(id) ?: return
        val resolved = Downloader.resolve(task.source, token)
        if (!resolved.ok) {
            update(id) { it.copy(status = DownloadStatus.ERROR, error = resolved.error ?: "Could not read that link") }
            Logs.add("download", "FAILED ${task.source} -> ${resolved.error}")
            jobs.remove(id)
            return
        }
        // A share link can point at several files (a GoFile folder, say): one task each.
        resolved.items.forEachIndexed { index, item ->
            if (index == 0) {
                update(id) {
                    it.copy(
                        name = Fmt.safeName(item.name),
                        url = item.url,
                        cookie = item.cookie,
                        status = DownloadStatus.QUEUED,
                    )
                }
                Logs.add("download", "queued \"${Fmt.safeName(item.name)}\" -> ${item.url}")
            } else {
                val extra =
                    DownloadTask(
                        id = "d" + UUID.randomUUID().toString().take(8),
                        source = task.source,
                        name = Fmt.safeName(item.name),
                        url = item.url,
                        cookie = item.cookie,
                        status = DownloadStatus.QUEUED,
                    )
                publish(_tasks.value + extra)
                Logs.add("download", "queued \"${extra.name}\" -> ${extra.url}")
            }
        }
        pump()
    }

    /**
     * Starts queued work up to the configured number of files at a time.
     *
     * Runs of this are cheap and idempotent: the loop looks at the live task list, so a finished
     * download calling it again cannot start the same file twice.
     */
    @Synchronized
    private fun pump() {
        val running = _tasks.value.count { it.status == DownloadStatus.RUNNING }
        val room = Prefs.concurrent - running
        if (room <= 0) return
        _tasks.value
            .filter { it.status == DownloadStatus.QUEUED }
            .take(room)
            .forEach { task ->
                update(task.id) { it.copy(status = DownloadStatus.RUNNING, startedAt = System.currentTimeMillis()) }
                flags[task.id] = Flags()
                jobs[task.id] = scope.launch { runTask(task.id) }
            }
        notifyActivity()
    }

    /* ----------------------------------------------------------------- download */

    private suspend fun runTask(id: String) {
        val task = find(id) ?: return
        try {
            if (!allowedOnThisNetwork(task)) return
            val segmented = task.total >= SEGMENT_MIN && Prefs.parts > 1
            if (segmented) {
                val done = runSegmented(task)
                if (done) return
                Logs.add("download", "parallel attempt failed, using one connection")
            }
            runSingle(task)
        } catch (t: Throwable) {
            val message = t.javaClass.simpleName + (t.message?.let { ": $it" } ?: "")
            Logs.add("download", "EXCEPTION ${task.name} $message")
            update(id) { it.copy(status = DownloadStatus.ERROR, error = message) }
        } finally {
            jobs.remove(id)
            flags.remove(id)
            notifyActivity()
            pump()
        }
    }

    /** Wi-Fi-only is a hard stop: the row fails with a clear reason. */
    private fun allowedOnThisNetwork(task: DownloadTask): Boolean {
        if (!Prefs.wifiOnly) return true
        val manager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val capabilities = manager?.activeNetwork?.let { manager.getNetworkCapabilities(it) }
        val wifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        if (!wifi) {
            update(task.id) {
                it.copy(status = DownloadStatus.ERROR, error = "Wi-Fi only is on — waiting for Wi-Fi")
            }
            Logs.add("download", "blocked \"${task.name}\": Wi-Fi only")
            return false
        }
        return true
    }

    /**
     * Downloads over several connections at once.
     *
     * The file is split into equal byte ranges; each connection asks for one with a Range header
     * and writes straight into the destination at its own offset, so nothing has to be merged
     * afterwards. This is what beats a host that throttles a single connection.
     *
     * Returns true when the task is finished (done, cancelled or paused), false when the host
     * cannot do parts and the caller should fall back to a single stream.
     */
    private fun runSegmented(task: DownloadTask): Boolean {
        val total = task.total
        if (total < SEGMENT_MIN || Prefs.parts < 2) return false
        val host = Http.hostOf(task.url)
        if (hostsWithoutParts.contains(host)) return false

        // Does this host really serve ranges?
        val probe = open(task, 0)
        val (probeCode, contentRange) =
            try {
                probe.setRequestProperty("Range", "bytes=0-0")
                probe.responseCode to probe.getHeaderField("Content-Range")
            } finally {
                probe.disconnect()
            }
        if (probeCode != 206 || contentRange == null) {
            Logs.add("download", "host has no range support — single connection")
            return false
        }

        val connections = minOf(Prefs.parts, maxOf(1, (total / (1024 * 1024)).toInt()))
        if (connections < 2) return false

        val destination = openDestination(task) ?: return false
        val sink = destination.channel
        val partSize = total / connections
        val starts = LongArray(connections) { it.toLong() * partSize }
        val ends = LongArray(connections) { if (it == connections - 1) total - 1 else (it + 1).toLong() * partSize - 1 }
        val held = LongArray(connections)
        val done = AtomicLong(0)
        val throttle = throttle()

        Logs.add("download", "parallel: $connections connections, $total bytes")

        val stop = AtomicBoolean(false)
        val failure = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        val threads = mutableListOf<Thread>()
        for (index in 0 until connections) {
            val thread =
                Thread {
                    var connection: java.net.HttpURLConnection? = null
                    try {
                        var from = starts[index] + held[index]
                        val to = ends[index]
                        if (from > to) return@Thread
                        connection = open(task, 0)
                        connection.setRequestProperty("Range", "bytes=$from-$to")
                        val code = connection.responseCode
                        if (code == 403 || code == 429) {
                            synchronized(hostsWithoutParts) { hostsWithoutParts.add(host) }
                            throw IllegalStateException("part $index got HTTP $code")
                        }
                        if (code != 206) throw IllegalStateException("part $index got HTTP $code")
                        connection.inputStream.buffered(256 * 1024).use { input ->
                            val buffer = ByteArray(256 * 1024)
                            while (true) {
                                if (flags[task.id]?.cancel?.get() == true) break
                                if (flags[task.id]?.pause?.get() == true) break
                                if (stop.get()) break
                                val read = input.read(buffer)
                                if (read < 0) break
                                sink.write(ByteBuffer.wrap(buffer, 0, read), from)
                                from += read
                                held[index] += read.toLong()
                                done.addAndGet(read.toLong())
                                throttle.add(read.toLong())
                            }
                        }
                    } catch (t: Throwable) {
                        if (stop.compareAndSet(false, true)) failure.set(t)
                    } finally {
                        runCatching { connection?.disconnect() }
                    }
                }
            thread.isDaemon = true
            thread.start()
            threads += thread
        }

        var lastAt = System.currentTimeMillis()
        var lastBytes = done.get()
        while (threads.any { it.isAlive }) {
            Thread.sleep(250)
            val current = done.get()
            val now = System.currentTimeMillis()
            if (now - lastAt >= 400) {
                val speed = (current - lastBytes) * 1000 / maxOf(1, now - lastAt)
                update(task.id) {
                    it.copy(
                        done = current,
                        speed = speed,
                        eta = if (speed > 0 && total > current) (total - current) * 1000 / speed else 0,
                        total = total,
                    )
                }
                lastAt = now
                lastBytes = current
            }
            if (flags[task.id]?.cancel?.get() == true) break
            if (flags[task.id]?.pause?.get() == true) break
        }
        threads.forEach { runCatching { it.join(3000) } }
        destination.close()

        val finished = done.get()
        if (flags[task.id]?.cancel?.get() == true) {
            destination.abort()
            update(task.id) { it.copy(status = DownloadStatus.CANCELLED, error = "Cancelled") }
            return true
        }
        if (flags[task.id]?.pause?.get() == true) {
            update(task.id) {
                it.copy(status = DownloadStatus.PAUSED, done = finished, segments = held.toList(), speed = 0, eta = 0)
            }
            Logs.add("download", "paused \"${task.name}\" at $finished/$total")
            return true
        }
        if (failure.get() != null || finished < total) {
            destination.abort()
            update(task.id) { it.copy(done = 0, localUri = "", segments = emptyList()) }
            return false
        }

        finishTask(task, destination, total, connections)
        return true
    }

    private fun runSingle(task: DownloadTask) {
        val destination = openDestination(task) ?: throw IllegalStateException("cannot open a file to save into")
        var connection: java.net.HttpURLConnection? = null
        try {
            connection = open(task, task.done)
            if (task.done > 0) connection.setRequestProperty("Range", "bytes=${task.done}-")
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val total =
                if (task.total > 0) {
                    task.total
                } else {
                    val length = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: 0L
                    if (code == 206) task.done + length else length
                }
            update(task.id) { it.copy(total = total, status = DownloadStatus.RUNNING) }
            val throttle = throttle()
            var written = task.done
            var lastAt = System.currentTimeMillis()
            var lastBytes = written
            connection.inputStream.buffered(256 * 1024).use { input ->
                val buffer = ByteArray(256 * 1024)
                while (true) {
                    if (flags[task.id]?.cancel?.get() == true) break
                    if (flags[task.id]?.pause?.get() == true) break
                    val read = input.read(buffer)
                    if (read < 0) break
                    destination.channel.write(ByteBuffer.wrap(buffer, 0, read), written)
                    written += read
                    throttle.add(read.toLong())
                    val now = System.currentTimeMillis()
                    if (now - lastAt >= 400) {
                        val speed = (written - lastBytes) * 1000 / maxOf(1, now - lastAt)
                        update(task.id) {
                            it.copy(
                                done = written,
                                total = if (total > 0) total else written,
                                speed = speed,
                                eta = if (speed > 0 && total > written) (total - written) * 1000 / speed else 0,
                            )
                        }
                        lastAt = now
                        lastBytes = written
                    }
                }
            }
            if (flags[task.id]?.cancel?.get() == true) {
                destination.abort()
                update(task.id) { it.copy(status = DownloadStatus.CANCELLED, error = "Cancelled") }
                return
            }
            if (flags[task.id]?.pause?.get() == true) {
                destination.close()
                update(task.id) {
                    it.copy(status = DownloadStatus.PAUSED, done = written, speed = 0, eta = 0)
                }
                Logs.add("download", "paused \"${task.name}\" at $written/${if (total > 0) total else written}")
                return
            }
            finishTask(task, destination, if (total > 0) total else written, 1)
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    private fun finishTask(
        task: DownloadTask,
        destination: Destination,
        total: Long,
        connections: Int,
    ) {
        destination.finish()
        val hash = if (Prefs.checksum) hashOf(destination.uri) else ""
        update(task.id) {
            it.copy(
                status = DownloadStatus.DONE,
                done = total,
                total = total,
                speed = 0,
                eta = 0,
                localUri = destination.uri.toString(),
                sha256 = hash,
                segments = emptyList(),
            )
        }
        Logs.add("download", "saved \"${task.name}\" ($total bytes, $connections connection(s))")
        Notifier.downloadFinished(app, task.name, destination.uri)
    }

    /** SHA-256 of the finished file, so a corrupt download is provable. */
    private fun hashOf(uri: Uri): String =
        runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            app.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(256 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val builder = StringBuilder()
            digest.digest().forEach { builder.append(String.format("%02x", it.toInt() and 0xFF)) }
            builder.toString()
        }.getOrDefault("")

    /* --------------------------------------------------------------- connection */

    private fun open(
        task: DownloadTask,
        from: Long,
    ): java.net.HttpURLConnection {
        val headers =
            buildMap {
                put("Accept" to "*/*")
                if (task.cookie.isNotEmpty()) put("Cookie", task.cookie)
                if (from > 0) put("Range", "bytes=$from-")
            }
        return Http.open(task.url, "GET", headers)
    }

    private fun throttle(): Throttle = Throttle(Prefs.speedKb * 1024L)

    /** Keeps the average rate near the configured cap, shared by all parts of one download. */
    private class Throttle(
        private val bytesPerSecond: Long,
    ) {
        private val startedAt = System.currentTimeMillis()
        private var bytes = 0L

        @Synchronized
        fun add(count: Long) {
            if (bytesPerSecond <= 0) return
            bytes += count
            val expected = (System.currentTimeMillis() - startedAt) * bytesPerSecond / 1000
            val ahead = bytes - expected
            if (ahead > 0) {
                val wait = ahead * 1000 / bytesPerSecond
                if (wait in 1..3000) runCatching { Thread.sleep(wait) }
            }
        }
    }

    /* -------------------------------------------------------------- destination */

    /** A seekable handle on the file being written, so parts can be written at their own offsets. */
    private class Destination(
        val uri: Uri,
        val channel: FileChannel,
        private val onFinish: () -> Unit,
        private val onAbort: () -> Unit,
        private val closeAll: () -> Unit,
    ) {
        fun finish() {
            runCatching { channel.force(true) }
            closeAll()
            onFinish()
        }

        fun abort() {
            closeAll()
            onAbort()
        }

        fun close() {
            closeAll()
        }
    }

    /**
     * Opens somewhere to put the file: the public Downloads folder through MediaStore on Android 10
     * and up, and a plain file under Download/UplixaM3e on older phones.
     */
    private fun openDestination(task: DownloadTask): Destination? {
        val name = Fmt.safeName(task.name, "file")
        val resolver = app.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values =
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, task.mime.ifEmpty { "application/octet-stream" })
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/UplixaM3e")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            val uri = runCatching { resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return null
            val descriptor = runCatching { resolver.openFileDescriptor(uri, "rw") }.getOrNull() ?: return null
            val stream = java.io.FileOutputStream(descriptor.fileDescriptor)
            val channel = stream.channel
            return Destination(
                uri = uri,
                channel = channel,
                onFinish = {
                    runCatching { stream.close() }
                    runCatching { descriptor.close() }
                    val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    runCatching { resolver.update(uri, done, null, null) }
                },
                onAbort = {
                    runCatching { stream.close() }
                    runCatching { descriptor.close() }
                    runCatching { resolver.delete(uri, null, null) }
                },
                closeAll = {
                    runCatching { stream.close() }
                    runCatching { descriptor.close() }
                },
            )
        }

        val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "UplixaM3e")
        if (!folder.exists() && !folder.mkdirs()) return null
        val file = File(folder, name)
        val raf = RandomAccessFile(file, "rw")
        return Destination(
            uri = Uri.fromFile(file),
            channel = raf.channel,
            onFinish = { runCatching { raf.close() } },
            onAbort = {
                runCatching { raf.close() }
                runCatching { file.delete() }
            },
            closeAll = { runCatching { raf.close() } },
        )
    }

    /* -------------------------------------------------------------- persistence */

    private fun persist() {
        if (!initialised) return
        val array = JSONArray()
        _tasks.value.forEach { task ->
            array.put(
                JSONObject()
                    .put("id", task.id)
                    .put("source", task.source)
                    .put("name", task.name)
                    .put("url", task.url)
                    .put("mime", task.mime)
                    .put("cookie", task.cookie)
                    .put("localUri", task.localUri)
                    .put("total", task.total)
                    .put("done", task.done)
                    .put("status", task.status.name)
                    .put("error", task.error)
                    .put("sha256", task.sha256)
                    .put("startedAt", task.startedAt),
            )
        }
        Prefs.raw().edit().putString(PERSIST_KEY, array.toString()).apply()
    }

    private fun restore() {
        val raw = Prefs.raw().getString(PERSIST_KEY, null) ?: return
        val restored =
            runCatching {
                val array = JSONArray(raw)
                (0 until array.length()).mapNotNull { index ->
                    val json = array.optJSONObject(index) ?: return@mapNotNull null
                    val status = runCatching { DownloadStatus.valueOf(json.optString("status", "PAUSED")) }.getOrDefault(DownloadStatus.PAUSED)
                    DownloadTask(
                        id = json.optString("id"),
                        source = json.optString("source"),
                        name = json.optString("name", "file"),
                        url = json.optString("url"),
                        mime = json.optString("mime", "application/octet-stream"),
                        cookie = json.optString("cookie"),
                        localUri = json.optString("localUri"),
                        total = json.optLong("total"),
                        done = json.optLong("done"),
                        // Nothing is running in a process that has just started: anything that was
                        // in flight becomes paused, so it can be resumed rather than silently lost.
                        status =
                            when (status) {
                                DownloadStatus.RUNNING, DownloadStatus.QUEUED, DownloadStatus.RESOLVING -> DownloadStatus.PAUSED
                                else -> status
                            },
                        error = json.optString("error"),
                        sha256 = json.optString("sha256"),
                        startedAt = json.optLong("startedAt"),
                    )
                }
            }.getOrDefault(emptyList())
        if (restored.isNotEmpty()) _tasks.value = restored
    }
}
