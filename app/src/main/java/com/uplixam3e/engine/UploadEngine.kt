package com.uplixam3e.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import com.uplixam3e.core.Fmt
import com.uplixam3e.core.LinkStore
import com.uplixam3e.core.Logs
import com.uplixam3e.core.Prefs
import com.uplixam3e.net.Host
import com.uplixam3e.net.HostMode
import com.uplixam3e.net.Notifier
import com.uplixam3e.net.Providers
import com.uplixam3e.net.SendCancelled
import com.uplixam3e.net.SendIo
import com.uplixam3e.net.Uploader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/** A file the user chose, or one another app shared into Uplixa. */
data class PickedFile(
    val uri: Uri,
    val name: String,
    val size: Long,
    val mime: String,
)

enum class UploadStatus { QUEUED, UPLOADING, DONE, ERROR, CANCELLED }

data class UploadJob(
    val id: String,
    val uri: Uri,
    /** Where a picked document should be written, for the Drive path. Null for every host. */
    val destination: Uri? = null,
    val name: String,
    val size: Long,
    val mime: String,
    val provider: String,
    val sent: Long = 0,
    val status: UploadStatus = UploadStatus.QUEUED,
    val url: String = "",
    val error: String = "",
    val speed: Long = 0,
    val eta: Long = 0,
    val startedAt: Long = 0,
) {
    val fraction: Float get() = if (size <= 0) 0f else (sent.toFloat() / size).coerceIn(0f, 1f)
}

/**
 * The upload engine: one queue, one file at a time, running off the main thread so an upload
 * survives the app being closed. The transfer service keeps the process alive and the notification
 * is the surface when no screen is attached.
 *
 * A finished upload copies its link and files it in [LinkStore], so the Links page is a history of
 * what the app did rather than a second queue the user has to keep.
 */
object UploadEngine {
    private const val MAX_PARALLEL = 1

    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _jobs = MutableStateFlow<List<UploadJob>>(emptyList())
    val jobs: StateFlow<List<UploadJob>> = _jobs

    /** Called whenever something starts or stops, so the service can be held open or let go. */
    var onActivityChanged: (() -> Unit)? = null

    private val jobsById = mutableMapOf<String, Job>()
    private val cancelled = mutableMapOf<String, AtomicBoolean>()
    private var initialised = false

    fun init(context: Context) {
        if (initialised) return
        app = context.applicationContext
        initialised = true
    }

    /* -------------------------------------------------------------------- queue */

    fun add(
        files: List<PickedFile>,
        destination: Uri? = null,
    ): List<UploadJob> {
        val host = Prefs.provider
        val added =
            files.map { file ->
                // The same file twice is one upload: a double tap must not send it again.
                _jobs.value.firstOrNull {
                    it.uri == file.uri && (it.status == UploadStatus.QUEUED || it.status == UploadStatus.UPLOADING)
                } ?: UploadJob(
                    id = "j" + UUID.randomUUID().toString().take(8),
                    uri = file.uri,
                    name = file.name,
                    size = file.size,
                    mime = file.mime.ifBlank { "application/octet-stream" },
                    provider = host,
                    destination = destination,
                )
            }
        val fresh = added.filter { job -> _jobs.value.none { it.id == job.id } }
        if (fresh.isEmpty()) return added
        _jobs.value = fresh + _jobs.value
        fresh.forEach { job ->
            cancelled[job.id] = AtomicBoolean(false)
            Logs.add("upload", "queued \"${job.name}\" (${Fmt.size(job.size)}) on ${Providers.nameOf(job.provider)}")
        }
        pump()
        return added
    }

    /**
     * Moves every upload that has not started yet onto [hostId].
     *
     * The panel's host strip has to mean something: switching it while a file is still queued should
     * send that file to the host you just chose. Anything already uploading keeps the host it
     * started on — a half-sent body cannot be moved.
     */
    fun retargetQueued(hostId: String) {
        var moved = 0
        _jobs.value = _jobs.value.map { job ->
            if (job.status == UploadStatus.QUEUED && job.provider != hostId) {
                moved += 1
                job.copy(provider = hostId)
            } else {
                job
            }
        }
        if (moved > 0) {
            Logs.add("upload", "re-targeted $moved queued upload(s) to ${Providers.nameOf(hostId)}")
            notifyActivity()
        }
    }

    fun cancel(id: String) {
        cancelled[id]?.set(true)
        jobsById[id]?.cancel()
        update(id) { it.copy(status = UploadStatus.CANCELLED, error = "Cancelled") }
        Logs.add("upload", "cancelled $id")
    }

    fun retry(id: String) {
        val job = _jobs.value.firstOrNull { it.id == id } ?: return
        cancelled[id] = AtomicBoolean(false)
        update(id) {
            it.copy(
                status = UploadStatus.QUEUED,
                sent = 0,
                speed = 0,
                eta = 0,
                error = "",
                provider = if (it.provider.isBlank()) Prefs.provider else it.provider,
            )
        }
        Logs.add("upload", "retry \"${job.name}\"")
        pump()
    }

    fun remove(id: String) {
        cancelled[id]?.set(true)
        jobsById[id]?.cancel()
        jobsById.remove(id)
        cancelled.remove(id)
        _jobs.value = _jobs.value.filterNot { it.id == id }
        notifyActivity()
    }

    fun clearFinished() {
        _jobs.value = _jobs.value.filterNot {
            it.status == UploadStatus.DONE || it.status == UploadStatus.ERROR || it.status == UploadStatus.CANCELLED
        }
        notifyActivity()
    }

    fun hasActive(): Boolean = _jobs.value.any { it.status == UploadStatus.QUEUED || it.status == UploadStatus.UPLOADING }

    private fun update(
        id: String,
        change: (UploadJob) -> UploadJob,
    ) {
        _jobs.value = _jobs.value.map { if (it.id == id) change(it) else it }
        notifyActivity()
    }

    private fun notifyActivity() {
        onActivityChanged?.invoke()
    }

    @Synchronized
    private fun pump() {
        val running = _jobs.value.count { it.status == UploadStatus.UPLOADING }
        if (running >= MAX_PARALLEL) return
        val next = _jobs.value.firstOrNull { it.status == UploadStatus.QUEUED } ?: return
        update(next.id) { it.copy(status = UploadStatus.UPLOADING, startedAt = System.currentTimeMillis()) }
        jobsById[next.id] = scope.launch { run(next.id) }
    }

    /* ------------------------------------------------------------------- upload */

    private suspend fun run(id: String) {
        val job = _jobs.value.firstOrNull { it.id == id } ?: return
        val host = Providers.get(job.provider) ?: Providers.all.first()
        val token = Prefs.token
        val server = Prefs.server
        val startedAt = System.currentTimeMillis()
        var lastSent = 0L
        var lastAt = startedAt

        val io =
            SendIo(
                onProgress = { sent, total ->
                    val now = System.currentTimeMillis()
                    if (now - lastAt >= 250) {
                        val speed = (sent - lastSent) * 1000 / maxOf(1, now - lastAt)
                        lastAt = now
                        lastSent = sent
                        val remaining = if (total > sent && speed > 0) (total - sent) * 1000 / speed else 0
                        update(id) {
                            it.copy(
                                sent = sent,
                                size = if (it.size <= 0) total else it.size,
                                speed = speed,
                                eta = remaining,
                            )
                        }
                        Notifier.postOngoing(
                            app,
                            job.name,
                            "Uploading to ${host.name} · ${Fmt.percent(sent, if (job.size > 0) job.size else total)}%",
                            Fmt.percent(sent, if (job.size > 0) job.size else total),
                        )
                    }
                },
                cancelled = { cancelled[id]?.get() == true },
            )

        var result =
            if (job.destination != null) {
                Uploader.saveToDocument(app, job.uri, job.destination, io)
            } else if (host.mode == HostMode.GDRIVE) {
                Uploader.Result(
                    false,
                    error = "Google Drive: choose a folder first — tap Save to Drive in the app.",
                )
            } else {
                Uploader.upload(app, job.uri, job.name, job.size, job.mime, host, token, server, io)
            }

        // FileDitch refuses some file types outright (an .apk, for one). Retrying the same host
        // cannot help; GoFile takes everything, so the file is not lost over a host's taste.
        if (!result.ok && host.mode == HostMode.FILEDITCH && result.error.contains("HTTP 4")) {
            val fallback = Providers.get("gofile")
            if (fallback != null) {
                Logs.add("upload", "FileDitch refused \"${job.name}\" — retrying on GoFile")
                update(id) { it.copy(sent = 0, provider = fallback.id, speed = 0, eta = 0) }
                result = Uploader.upload(app, job.uri, job.name, job.size, job.mime, fallback, token, server, io)
            }
        }

        when {
            cancelled[id]?.get() == true -> {
                update(id) { it.copy(status = UploadStatus.CANCELLED, error = "Cancelled", speed = 0, eta = 0) }
            }
            result.ok -> {
                update(id) {
                    it.copy(
                        status = UploadStatus.DONE,
                        sent = if (it.size > 0) it.size else it.sent,
                        url = result.url,
                        speed = 0,
                        eta = 0,
                    )
                }
                LinkStore.add(result.url, job.name, job.size, host.id)
                if (Prefs.autoCopy) copyToClipboard(app, result.url)
                Notifier.uploadFinished(app, job.name, result.url)
            }
            else -> {
                val reason = result.error.ifBlank { "Upload failed" }
                update(id) { it.copy(status = UploadStatus.ERROR, error = reason, speed = 0, eta = 0) }
                Notifier.failed(app, job.name, reason)
            }
        }
        jobsById.remove(id)
        notifyActivity()
        pump()
    }

    private fun copyToClipboard(
        context: Context,
        url: String,
    ) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Uplixa link", url))
        }
    }

    /** The host a queued upload will go to, for a row that was queued before the setting changed. */
    fun hostOf(job: UploadJob): Host? = Providers.get(job.provider)

    /** Kept so a cancelled upload's exception type is never mistaken for a failure. */
    internal fun isCancellation(t: Throwable): Boolean = t is SendCancelled
}
