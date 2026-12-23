package com.uplixam3e.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uplixam3e.core.Fmt
import com.uplixam3e.engine.PickedFile
import com.uplixam3e.engine.UploadEngine
import com.uplixam3e.media.MediaKind
import com.uplixam3e.media.MediaLibrary
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleEmptyState
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebbleSegmented
import com.uplixam3e.ui.pebble.PebbleSpinner
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Files page: the phone's own photos, videos and audio, ready to send without a file dialog.
 *
 * It reads MediaStore and nothing else — no scanning, no indexing, no background work. The grid
 * loads a thumbnail per visible tile at the size the tile draws, so a library of ten thousand photos
 * costs the same as a library of twenty.
 */
@Composable
fun FilesScreen(toast: (String, ToastTone) -> Unit) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(MediaKind.IMAGES) }
    var files by remember { mutableStateOf<List<PickedFile>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(hasMediaPermission(context, kind)) }

    val askPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            allowed = granted
            if (!granted) toast("Without access the phone's files cannot be listed", ToastTone.Bad)
        }

    LaunchedEffect(kind, allowed) {
        if (allowed) {
            loading = true
            files = withContext(Dispatchers.IO) { MediaLibrary.query(context, kind) }
            loading = false
        } else {
            files = emptyList()
        }
    }

    Column(Modifier.fillMaxSize()) {
        PebbleTopBar(
            eyebrow = if (loading) "Reading the library" else "${files.size} files",
            title = "Files",
            actions = {
                if (!allowed) {
                    PebblePill("Allow", onClick = { askPermission.launch(mediaPermission(kind)) }, selected = true)
                }
            },
        )
        Box(Modifier.weight(1f)) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { PebbleSpinner(size = 28.dp) }
            !allowed -> PebbleEmptyState(
                icon = PebbleIcons.Lock,
                title = "Access needed",
                body = "Uplixa lists the phone's ${kind.label.lowercase()} to upload them. Nothing is read until you allow it.",
                modifier = Modifier.padding(horizontal = PebbleDim.gutter),
                action = {
                    PebblePill(
                        "Allow access",
                        onClick = { askPermission.launch(mediaPermission(kind)) },
                        selected = true,
                    )
                },
            )
            files.isEmpty() -> PebbleEmptyState(
                icon = PebbleIcons.Folder,
                title = "Nothing here",
                body = "No ${kind.label.lowercase()} on this phone yet. Share a file into Uplixa instead.",
                modifier = Modifier.padding(horizontal = PebbleDim.gutter),
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = PebbleDim.gutter, end = PebbleDim.gutter, bottom = PebbleDim.navClearance + 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(files, key = { it.uri.toString() }) { file ->
                    MediaCell(
                        file = file,
                        kind = kind,
                        onUpload = {
                            UploadEngine.add(listOf(file))
                            toast("Uploading ${file.name}", ToastTone.Plain)
                        },
                    )
                }
            }
        }
        }

        // The categories live at the foot of the page, where a thumb can reach them.
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PebbleDim.gutter)
                .padding(bottom = PebbleDim.navClearance)
                .clip(RoundedCornerShape(PebbleDim.panel + 4.dp))
                .background(pebble.card)
                .border(1.dp, pebble.hair, RoundedCornerShape(PebbleDim.panel + 4.dp))
                .padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            PebbleSegmented(
                options = MediaKind.entries.map { it.label },
                selected = kind.ordinal,
                onSelect = { index ->
                    kind = MediaKind.entries[index]
                    allowed = hasMediaPermission(context, kind)
                },
            )
        }
    }
}

@Composable
private fun MediaCell(
    file: PickedFile,
    kind: MediaKind,
    onUpload: () -> Unit,
) {
    val pal = pebble
    Column(Modifier.clickable(onClick = onUpload)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(PebbleDim.tile))
                .background(pal.panel),
        ) {
            MediaThumb(file = file, kind = kind, modifier = Modifier.fillMaxSize())
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(PebbleDim.tile))
                    .background(pal.card.copy(alpha = 0.9f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Text(Fmt.size(file.size), style = PebbleType.tab, color = pal.ink)
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            file.name,
            style = PebbleType.caption,
            color = pal.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A tile's thumbnail, decoded at tile size rather than at the file's own size. */
@Composable
private fun MediaThumb(
    file: PickedFile,
    kind: MediaKind,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val key = file.uri.toString()
    val bitmap by produceState<ImageBitmap?>(initialValue = ImageMemory.get(key), file.uri) {
        if (value != null) return@produceState
        val loaded =
            withContext(Dispatchers.IO) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        context.contentResolver
                            .loadThumbnail(file.uri, Size(320, 320), null)
                            .asImageBitmap()
                    } else if (kind == MediaKind.IMAGES) {
                        val options = BitmapFactory.Options().apply { inSampleSize = 8 }
                        context.contentResolver.openInputStream(file.uri)?.use {
                            BitmapFactory.decodeStream(it, null, options)?.asImageBitmap()
                        }
                    } else {
                        null
                    }
                }.getOrNull()
            }
        if (loaded != null) ImageMemory.put(key, loaded)
        value = loaded
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = file.name,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(
                kindIcon(Fmt.kindOf(file.name, file.mime)),
                null,
                tint = pebble.muted,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private fun mediaPermission(kind: MediaKind): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        when (kind) {
            MediaKind.IMAGES -> Manifest.permission.READ_MEDIA_IMAGES
            MediaKind.VIDEOS -> Manifest.permission.READ_MEDIA_VIDEO
            MediaKind.AUDIO -> Manifest.permission.READ_MEDIA_AUDIO
        }
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

private fun hasMediaPermission(
    context: Context,
    kind: MediaKind,
): Boolean = context.checkSelfPermission(mediaPermission(kind)) == PackageManager.PERMISSION_GRANTED
