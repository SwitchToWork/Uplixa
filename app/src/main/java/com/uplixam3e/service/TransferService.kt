package com.uplixam3e.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.uplixam3e.core.Fmt
import com.uplixam3e.engine.UploadEngine
import com.uplixam3e.engine.UploadStatus
import com.uplixam3e.net.DownloadStatus
import com.uplixam3e.net.Downloads
import com.uplixam3e.net.Notifier

/**
 * Keeps the process alive while a transfer runs, with one ongoing notification that says what is
 * moving.
 *
 * The engines own the work; this service owns nothing but the reason Android keeps the process. It
 * is started when the first transfer starts and stops itself when the last one ends, so there is no
 * notification sitting in the shade for a phone with nothing to do.
 */
class TransferService : Service() {
    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannels(this)
        startForeground(
            Notifier.ID_ONGOING,
            Notifier.ongoing(this, "Uplixa M3e", "Preparing…", null),
        )
        instance = this
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        refresh()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    /** Repaints the ongoing row, or stops the service when there is nothing left to say. */
    fun refresh() {
        val upload = UploadEngine.jobs.value.firstOrNull {
            it.status == UploadStatus.UPLOADING || it.status == UploadStatus.QUEUED
        }
        val download = Downloads.tasks.value.firstOrNull {
            it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.RESOLVING
        }
        val title: String
        val text: String
        val progress: Int?
        when {
            upload != null -> {
                title = upload.name
                text = "Uploading · ${Fmt.percent(upload.sent, upload.size)}%"
                progress = Fmt.percent(upload.sent, upload.size)
            }
            download != null -> {
                title = download.name
                text =
                    if (download.total > 0) {
                        "Downloading · ${Fmt.percent(download.done, download.total)}% · ${Fmt.speed(download.speed)}"
                    } else {
                        "Downloading · ${Fmt.size(download.done)}"
                    }
                progress = if (download.total > 0) Fmt.percent(download.done, download.total) else null
            }
            else -> {
                stopSelf()
                Notifier.cancelOngoing(this)
                return
            }
        }
        Notifier.postOngoing(this, title, text, progress)
    }

    companion object {
        private var instance: TransferService? = null

        /** Starts the service if it is not already running. */
        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, TransferService::class.java),
                )
            }
        }

        fun refresh(context: Context) {
            val running = instance
            if (running != null) {
                running.refresh()
            } else if (UploadEngine.hasActive() || Downloads.hasActive()) {
                start(context)
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, TransferService::class.java)) }
        }
    }
}
