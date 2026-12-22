package com.uplixam3e.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uplixam3e.core.FileKind
import com.uplixam3e.engine.PickedFile
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.theme.pebble

/** The glyph for a kind of file, as one family rather than a shape per type. */
fun kindIcon(kind: FileKind): ImageVector =
    when (kind) {
        FileKind.IMAGE -> PebbleIcons.Image
        FileKind.VIDEO -> PebbleIcons.Videocam
        FileKind.AUDIO -> PebbleIcons.MusicNote
        FileKind.DOC -> PebbleIcons.Article
        FileKind.ARCHIVE -> PebbleIcons.Archive
        FileKind.APP -> PebbleIcons.Android
        FileKind.OTHER -> PebbleIcons.Folder
    }

/** The rounded tile a file's glyph sits in, on the accent's wash. */
@Composable
fun KindTile(
    kind: FileKind,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val pal = pebble
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(PebbleDim.tile))
            .background(pal.soft),
        contentAlignment = Alignment.Center,
    ) {
        Icon(kindIcon(kind), null, tint = pal.accentDeep, modifier = Modifier.size(size * 0.46f))
    }
}

/**
 * A name, a size and a type for a URI the picker handed over.
 *
 * The size is the provider's own figure and may be missing (a stream has no length until it is
 * read); zero is passed on rather than guessed, and the uploader switches to a chunked body.
 */
fun Context.pickedFile(uri: Uri): PickedFile {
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
