package com.uplixam3e.ui.screens

import androidx.compose.ui.graphics.ImageBitmap

/**
 * The pictures the app has already decoded, kept in memory.
 *
 * A list only composes what is on screen, so a picture that scrolls away is disposed with its row —
 * and without this, scrolling back re-downloads it and shows the placeholder in the meantime. That
 * is the flash this exists to stop: the second visit is instant because nothing is fetched twice.
 *
 * It is an LRU of 48 entries, which is more than a screenful of avatars and thumbnails, and small
 * enough that it cannot grow without bound.
 */
object ImageMemory {
    private const val MAX = 48

    private val entries =
        object : LinkedHashMap<String, ImageBitmap>(MAX, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>): Boolean =
                size > MAX
        }

    fun get(key: String): ImageBitmap? = synchronized(entries) { entries[key] }

    fun put(
        key: String,
        bitmap: ImageBitmap,
    ) {
        synchronized(entries) { entries[key] = bitmap }
    }
}
