package com.uplixam3e.core

import android.content.Context
import androidx.compose.runtime.Immutable

private val VersionParts = Regex("\\d+")
private val HeaderLine = Regex("^(VERSION|DATE|STATUS):\\s*(.*)$")
private val Bullets = listOf("- ", "* ", "• ")

/** One block of a release: a heading such as "The panel's hosts" and the changes under it. */
@Immutable
data class ChangelogSection(
    val title: String,
    val items: List<String>,
)

/** A bundled release note, read from `assets/changelog/v<version>.txt`. */
@Immutable
data class ChangelogRelease(
    val version: String,
    val date: String,
    val preRelease: Boolean,
    val sections: List<ChangelogSection>,
) {
    /** Everything in the release, flattened — for a search that does not care about headings. */
    val text: String get() = (listOf(version, date) + sections.map { it.title } + sections.flatMap { it.items })
        .joinToString(" ")
        .lowercase()

    val changeCount: Int get() = sections.sumOf { it.items.size }
}

/**
 * The changelog, as the app carries it.
 *
 * One file per release under `assets/changelog/`, the same arrangement PebbleTube uses: the notes
 * ship with the build, so the page works on a plane and cannot disagree with the build that is
 * running. Sorting is by version numbers, not strings — "1.0.10" comes after "1.0.9".
 */
object Changelog {
    private var cached: List<ChangelogRelease>? = null

    fun load(context: Context): List<ChangelogRelease> {
        cached?.let { return it }
        val assets = runCatching { context.assets.list("changelog")?.toList().orEmpty() }.getOrDefault(emptyList())
        val releases =
            assets
                .filter { it.endsWith(".txt") }
                .sortedWith { a, b -> compareVersions(versionOf(b), versionOf(a)) }
                .mapNotNull { name ->
                    runCatching {
                        val text = context.assets.open("changelog/$name").bufferedReader().use { it.readText() }
                        parse(text, fallbackVersion = versionOf(name).joinToString("."))
                    }.getOrNull()
                }
        cached = releases
        Logs.add("changelog", "${releases.size} release(s) read")
        return releases
    }

    /** The version a file names, as numbers: "v1.0.4.txt" is [1, 0, 4]. */
    fun versionOf(name: String): List<Int> =
        VersionParts.findAll(name.removeSuffix(".txt")).map { it.value.toInt() }.toList()

    fun compareVersions(
        a: List<Int>,
        b: List<Int>,
    ): Int {
        for (index in 0 until maxOf(a.size, b.size)) {
            val difference = a.getOrElse(index) { 0 } - b.getOrElse(index) { 0 }
            if (difference != 0) return difference
        }
        return 0
    }

    /**
     * Reads one note. `VERSION:`, `DATE:` and `STATUS:` describe the release, bullets are changes,
     * and any other line opens a new section.
     */
    fun parse(
        text: String,
        fallbackVersion: String,
    ): ChangelogRelease {
        var version = fallbackVersion
        var date = ""
        var preRelease = false
        val sections = mutableListOf<ChangelogSection>()
        var title = ""
        var items = mutableListOf<String>()

        fun close() {
            if (items.isNotEmpty()) sections += ChangelogSection(title, items.toList())
            items = mutableListOf()
        }

        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                HeaderLine.matches(line) -> {
                    val (key, value) = HeaderLine.matchEntire(line)!!.destructured
                    when (key) {
                        "VERSION" -> version = value.trim().removePrefix("v")
                        "DATE" -> date = value.trim()
                        "STATUS" -> preRelease = value.trim().lowercase() != "released"
                    }
                }
                Bullets.any { line.startsWith(it) } ->
                    items += line.removePrefix("- ").removePrefix("* ").removePrefix("• ").trim()
                else -> {
                    close()
                    title = line
                }
            }
        }
        close()
        return ChangelogRelease(version = version, date = date, preRelease = preRelease, sections = sections)
    }
}
