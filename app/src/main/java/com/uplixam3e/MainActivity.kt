package com.uplixam3e

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import com.uplixam3e.core.Logs
import com.uplixam3e.engine.PickedFile
import com.uplixam3e.ui.IncomingShare
import com.uplixam3e.ui.UplixaRoot

/**
 * The app's one activity.
 *
 * It is also the door files come in through: the share sheet hands it a file (or several), a file
 * host link opens it, and either is turned into a queue item straight away. Nothing is copied
 * first — the engine streams from the content URI the picker handed over.
 */
class MainActivity : ComponentActivity() {
    private val incoming = mutableStateOf<IncomingShare?>(null)

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Logs.add("app", if (granted) "notifications allowed" else "notifications refused")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            UplixaRoot(
                incoming = incoming.value,
                onIncomingHandled = { incoming.value = null },
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        when (action) {
            Intent.ACTION_SEND -> {
                val uri = intent.streamUri()
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                when {
                    uri != null -> incoming.value = IncomingShare(files = listOf(fromUri(uri)), link = null)
                    !text.isNullOrBlank() -> incoming.value = IncomingShare(files = emptyList(), link = text.trim())
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = intent.streamUris()
                if (uris.isNotEmpty()) {
                    incoming.value = IncomingShare(files = uris.map { fromUri(it) }, link = null)
                }
            }
            Intent.ACTION_VIEW -> {
                val data = intent.data
                if (data != null && (data.scheme == "http" || data.scheme == "https")) {
                    incoming.value = IncomingShare(files = emptyList(), link = data.toString())
                }
            }
        }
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
        Logs.add("app", "incoming \"$name\" (${size} bytes, $mime)")
        return PickedFile(uri = uri, name = name, size = size, mime = mime)
    }
}
