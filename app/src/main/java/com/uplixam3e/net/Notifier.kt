package com.uplixam3e.net

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.uplixam3e.MainActivity
import com.uplixam3e.R

/**
 * The notifications the app posts: one ongoing row while transfers run, and one finished row per
 * finished file, with the link or the saved file as its action.
 *
 * They are the only surface the app has while it is in the background, so they carry the same words
 * the screens do — a host name, a file name, a percentage — rather than a bare "Uploading…".
 */
object Notifier {
    const val CH_TRANSFERS = "transfers"
    const val CH_DONE = "done"
    const val ID_ONGOING = 1001
    private const val ID_DONE_BASE = 2000

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CH_TRANSFERS, "Transfers", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Progress while an upload or a download runs."
                setShowBadge(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CH_DONE, "Finished", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A file finished uploading or downloading."
            },
        )
    }

    private fun openApp(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** The single row that stays up while anything is moving. */
    fun ongoing(
        context: Context,
        title: String,
        text: String,
        progress: Int?,
    ): android.app.Notification {
        val builder =
            NotificationCompat.Builder(context, CH_TRANSFERS)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openApp(context))
                .setPriority(NotificationCompat.PRIORITY_LOW)
        if (progress != null) {
            builder.setProgress(100, progress.coerceIn(0, 100), false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    fun postOngoing(
        context: Context,
        title: String,
        text: String,
        progress: Int?,
    ) {
        if (!allowed(context)) return
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_ONGOING, ongoing(context, title, text, progress))
        }
    }

    /** A finished upload: the link is the notification's own action. */
    fun uploadFinished(
        context: Context,
        name: String,
        url: String,
    ) {
        if (!allowed(context)) return
        val copy =
            PendingIntent.getBroadcast(
                context,
                url.hashCode(),
                Intent(context, CopyLinkReceiver::class.java).putExtra("url", url),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat.Builder(context, CH_DONE)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(name)
                .setContentText("Uploaded — link copied")
                .setStyle(NotificationCompat.BigTextStyle().bigText(url))
                .setAutoCancel(true)
                .setContentIntent(openApp(context))
                .addAction(0, "Copy link", copy)
                .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_DONE_BASE + (url.hashCode() and 0xFF), notification)
        }
    }

    /** A finished download: the notification opens the saved file. */
    fun downloadFinished(
        context: Context,
        name: String,
        uri: Uri,
    ) {
        if (!allowed(context)) return
        val open =
            PendingIntent.getActivity(
                context,
                uri.hashCode(),
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat.Builder(context, CH_DONE)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(name)
                .setContentText("Saved to Downloads/UplixaM3e")
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_DONE_BASE + (name.hashCode() and 0xFF), notification)
        }
    }

    /** A failed transfer, said in one line with the reason the host gave. */
    fun failed(
        context: Context,
        name: String,
        reason: String,
    ) {
        if (!allowed(context)) return
        val notification =
            NotificationCompat.Builder(context, CH_DONE)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(name)
                .setContentText(reason)
                .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
                .setAutoCancel(true)
                .setContentIntent(openApp(context))
                .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(ID_DONE_BASE + (name.hashCode() and 0xFF), notification)
        }
    }

    fun cancelOngoing(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(ID_ONGOING) }
    }

    /** Notifications are refused on Android 13 and up until the user allows them. */
    private fun allowed(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        return manager.areNotificationsEnabled()
    }
}
