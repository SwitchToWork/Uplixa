package com.uplixam3e.media

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.uplixam3e.core.FileKind
import com.uplixam3e.engine.PickedFile

/** What the Files page can list. */
enum class MediaKind(
    val label: String,
) {
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
}

/**
 * The phone's own media, read through MediaStore, so the user can pick something to upload without
 * a system file dialog.
 *
 * Only metadata is read here — a name, a size, a type and a date — and the thumbnails are loaded
 * separately, at the size the grid draws them, so a page of two hundred photos costs no more memory
 * than the twelve on screen.
 */
object MediaLibrary {
    private const val LIMIT = 300

    fun query(
        context: Context,
        kind: MediaKind,
    ): List<PickedFile> {
        val collection =
            when (kind) {
                MediaKind.IMAGES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                MediaKind.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                MediaKind.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
        val projection =
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.MIME_TYPE,
            )
        val files = mutableListOf<PickedFile>()
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                MediaStore.MediaColumns.DATE_ADDED + " DESC",
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                while (cursor.moveToNext() && files.size < LIMIT) {
                    val id = cursor.getLong(idColumn)
                    val uri = Uri.withAppendedPath(collection, id.toString())
                    val name = cursor.getString(nameColumn) ?: "file"
                    files +=
                        PickedFile(
                            uri = uri,
                            name = name,
                            size = cursor.getLong(sizeColumn),
                            mime = cursor.getString(mimeColumn) ?: guessMime(name, kind),
                        )
                }
            }
        }
        return files
    }

    private fun guessMime(
        name: String,
        kind: MediaKind,
    ): String =
        when (kind) {
            MediaKind.IMAGES -> "image/*"
            MediaKind.VIDEOS -> "video/*"
            MediaKind.AUDIO -> "audio/*"
        }

    /** The kind of a picked file, for the glyph on its row. */
    fun kindOf(file: PickedFile): FileKind =
        com.uplixam3e.core.Fmt.kindOf(file.name, file.mime)
}
