package com.uplixam3e.ui.panel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import com.uplixam3e.core.Logs
import com.uplixam3e.core.Prefs
import com.uplixam3e.engine.PickedFile
import com.uplixam3e.engine.UploadEngine
import com.uplixam3e.net.Downloads

/**
 * What the panel was opened for: the uploads it queued, or the link it was handed.
 *
 * The ids rather than the jobs themselves, because the engines own the work: the panel is only a
 * window onto it, and closing the window must not close the upload.
 */
data class PanelRequest(
    val uploadIds: List<String> = emptyList(),
    val downloadId: String? = null,
    val link: String? = null,
)

/**
 * The share panel.
 *
 * When a file is shared into Uplixa from any app, or one of the hosts' links is opened, this
 * appears over whatever the user was doing as a sheet at the foot of the screen — the full app
 * never opens. The window is transparent and the sheet is drawn by [PanelScreen], so the overlay
 * animates in the app's own visual language.
 *
 * The transfer itself runs in [UploadEngine] or [Downloads], so dismissing the panel does not stop
 * it: the notification and the app's own lists carry on.
 */
class PanelActivity : ComponentActivity() {
    private val request = mutableStateOf(PanelRequest())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // Translucent from the first frame, so the app behind is visible even before the sheet draws.
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        // The window is only a frame for the sheet; the app underneath stays visible around it.
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)

        setContent {
            PanelScreen(
                request = request.value,
                onIds = { ids -> request.value = request.value.copy(uploadIds = ids) },
                onStartDownload = { link ->
                    val task = Downloads.add(link, Prefs.token)
                    request.value = request.value.copy(downloadId = task.id, link = link)
                },
                onOpenApp = { openApp() },
                onDismiss = { finish() },
            )
        }
        collect(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        collect(intent)
    }

    private fun collect(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = intent.streamUri()
                if (uri != null) queue(listOf(uri))
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = intent.streamUris()
                if (uris.isNotEmpty()) queue(uris)
            }
            Intent.ACTION_VIEW -> {
                val link = intent.data?.takeIf { it.scheme == "http" || it.scheme == "https" }?.toString()
                if (link != null) handleLink(link)
            }
        }
    }

    private fun queue(uris: List<Uri>) {
        if (Prefs.provider == "gdrive") {
            // Drive is written into a folder the user picks, and a folder cannot be picked from a
            // sheet that is not the app. The panel says so and offers the way in.
            Logs.add("panel", "Drive is the host — the panel cannot choose a folder")
            request.value = PanelRequest()
            return
        }
        val files = uris.map { fromUri(it) }
        val jobs = UploadEngine.add(files)
        request.value = PanelRequest(uploadIds = jobs.map { it.id })
        Logs.add("panel", "shared ${files.size} file(s) into the panel")
    }

    /** A host link: start it straight away unless the user turned that off. */
    private fun handleLink(link: String) {
        Logs.add("panel", "opened with link $link")
        if (Prefs.autoLink) {
            val task = Downloads.add(link, Prefs.token)
            request.value = PanelRequest(downloadId = task.id, link = link)
        } else {
            request.value = PanelRequest(downloadId = null, link = link)
        }
    }

    /** Hands the user to the full app, with the panel out of the way. */
    private fun openApp() {
        runCatching {
            startActivity(
                Intent(this, com.uplixam3e.MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }
        finish()
    }

    @Suppress("DEPRECATION")
    private fun Intent.streamUri(): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            getParcelableExtra(Intent.EXTRA_STREAM)
        }

    @Suppress("DEPRECATION")
    private fun Intent.streamUris(): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        }

    /** A name, a size and a type for a content URI, read from the provider that owns it. */
    private fun fromUri(uri: Uri): PickedFile {
        var name = "file"
        var size = 0L
        val mime = contentResolver.getType(uri) ?: "application/octet-stream"
        runCatching {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                }
            }
        }
        return PickedFile(uri = uri, name = name, size = size, mime = mime)
    }

}

/** Copies a link and says so above the sheet, rather than with a toast that lands on top of it. */
fun copyLink(
    context: Context,
    url: String,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Uplixa link", url))
}
