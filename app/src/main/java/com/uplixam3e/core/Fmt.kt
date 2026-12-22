package com.uplixam3e.core

import java.util.Locale
import kotlin.math.abs

/** One file's kind, from its name and MIME type. Drives the glyph on every row that lists a file. */
enum class FileKind { IMAGE, VIDEO, AUDIO, DOC, ARCHIVE, APP, OTHER }

/** Sizes, speeds and times, said the way a person says them. */
object Fmt {
    fun size(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.size - 1) {
            value /= 1024
            unit++
        }
        return if (unit == 0) {
            "${bytes} B"
        } else {
            String.format(Locale.US, if (value >= 100) "%.0f %s" else "%.1f %s", value, units[unit])
        }
    }

    fun speed(bytesPerSecond: Long): String =
        if (bytesPerSecond <= 0) "—" else size(bytesPerSecond) + "/s"

    fun eta(millis: Long): String {
        if (millis <= 0) return "—"
        val total = millis / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return when {
            h > 0 -> "${h}h ${m}m left"
            m > 0 -> "${m}m ${s}s left"
            else -> "${s}s left"
        }
    }

    fun ago(at: Long): String {
        if (at <= 0) return ""
        val diff = abs(System.currentTimeMillis() - at)
        val minutes = diff / 60_000
        return when {
            minutes < 1 -> "just now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 60 * 24 -> "${minutes / 60}h ago"
            minutes < 60 * 24 * 30 -> "${minutes / (60 * 24)}d ago"
            else -> "${minutes / (60 * 24 * 30)}mo ago"
        }
    }

    fun ext(name: String): String {
        val i = name.lastIndexOf('.')
        return if (i >= 0) name.substring(i + 1).lowercase(Locale.US) else ""
    }

    fun kindOf(
        name: String,
        mime: String,
    ): FileKind {
        val m = mime.lowercase(Locale.US)
        if (m.startsWith("image/")) return FileKind.IMAGE
        if (m.startsWith("video/")) return FileKind.VIDEO
        if (m.startsWith("audio/")) return FileKind.AUDIO
        if (m == "application/vnd.android.package-archive") return FileKind.APP
        return when (ext(name)) {
            "jpg", "jpeg", "png", "gif", "webp", "heic", "bmp", "avif" -> FileKind.IMAGE
            "mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v" -> FileKind.VIDEO
            "mp3", "m4a", "opus", "flac", "wav", "ogg", "aac" -> FileKind.AUDIO
            "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "apks" -> FileKind.ARCHIVE
            "apk", "xapk", "aab" -> FileKind.APP
            "pdf", "doc", "docx", "txt", "md", "epub", "csv", "xls", "xlsx", "ppt", "pptx" -> FileKind.DOC
            else -> FileKind.OTHER
        }
    }

    /** "3 of 4 parts" for a segmented download, and the plain percentage everywhere else. */
    fun percent(done: Long, total: Long): Int =
        if (total <= 0) 0 else ((done * 100) / total).coerceIn(0, 100).toInt()

    /** The file name a download saves as: the link's own name, made safe for a file system. */
    fun safeName(raw: String?, fallback: String = "file"): String {
        val cleaned =
            (raw ?: "")
                .substringBefore('?')
                .substringAfterLast('/')
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .trim()
        return cleaned.ifEmpty { fallback }.take(120)
    }
}
