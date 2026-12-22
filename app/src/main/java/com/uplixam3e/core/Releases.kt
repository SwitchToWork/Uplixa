package com.uplixam3e.core

import com.uplixam3e.BuildConfig
import com.uplixam3e.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** One published build: its tag, when it went out, what changed, and where to get it. */
data class Release(
    val tag: String,
    val title: String,
    val notes: String,
    val published: String,
    val pageUrl: String,
    val apkUrl: String?,
) {
    /** "1.4.0" out of "v1.4.0", for comparing with the running build. */
    val version: String get() = tag.removePrefix("v").removePrefix("V")

    /** True when this release is newer than the app the user is holding. */
    val isNewerThanInstalled: Boolean get() = version.compareTo(BuildConfig.VERSION_NAME, ignoreCase = false) > 0
}

/**
 * The releases, read from GitHub.
 *
 * The project has no server, so the releases page is the update feed: it is the one place a new
 * build is published, it carries the notes the What's New page shows, and its APK asset is what the
 * Update page links to. A failure is reported as a failure — an update check that quietly says
 * "up to date" when it could not reach GitHub would be a lie.
 */
object Releases {
    private const val API = "https://api.github.com/repos/SwitchToWork/Uplixa/releases?per_page=20"

    private var cached: List<Release>? = null
    private var cachedAt = 0L

    suspend fun fetch(
        force: Boolean = false,
    ): Result<List<Release>> =
        withContext(Dispatchers.IO) {
            val fresh = cached
            if (!force && fresh != null && System.currentTimeMillis() - cachedAt < 10 * 60_000) {
                return@withContext Result.success(fresh)
            }
            runCatching {
                val reply =
                    Http.get(
                        API,
                        mapOf(
                            "Accept" to "application/vnd.github+json",
                            "User-Agent" to "UplixaM3e/${BuildConfig.VERSION_NAME}",
                        ),
                    )
                if (!reply.ok) throw IllegalStateException("GitHub answered HTTP ${reply.code}")
                val parsed = parse(reply.body)
                cached = parsed
                cachedAt = System.currentTimeMillis()
                Logs.add("update", "releases -> ${parsed.size} (latest ${parsed.firstOrNull()?.tag ?: "none"})")
                parsed
            }.onFailure { Logs.add("update", "releases FAILED: ${it.message}") }
        }

    private fun parse(body: String): List<Release> {
        val array = JSONArray(body)
        return (0 until array.length()).mapNotNull { index ->
            val json = array.optJSONObject(index) ?: return@mapNotNull null
            if (json.optBoolean("draft", false)) return@mapNotNull null
            val assets = json.optJSONArray("assets")
            val apk =
                (0 until (assets?.length() ?: 0))
                    .mapNotNull { assets?.optJSONObject(it) }
                    .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                    ?.optString("browser_download_url")
            Release(
                tag = json.optString("tag_name", "v0"),
                title = json.optString("name", "").ifBlank { json.optString("tag_name", "") },
                notes = json.optString("body", "").trim(),
                published = json.optString("published_at", "").take(10),
                pageUrl = json.optString("html_url", Developer.GITHUB + "/releases"),
                apkUrl = apk,
            )
        }
    }
}

/**
 * The notes for the build in the user's hand, always available.
 *
 * GitHub needs a network; the What's New page must not be empty on a plane, and the release that is
 * running is the one the page is really about.
 */
object BuiltInNotes {
    val current: Release =
        Release(
            tag = "v${BuildConfig.VERSION_NAME}",
            title = "Uplixa M3e ${BuildConfig.VERSION_NAME}",
            published = "",
            pageUrl = Developer.GITHUB + "/releases",
            apkUrl = null,
            notes =
                """
                · The share panel, in Material 3's expressive register: cookie-shaped tiles that
                  spring in, cards whose shape and colour answer their state, and large buttons.
                · Every host in the panel, in a scrolling row you can flip to either end.
                · One-handed pages: Upload, Download and Files keep their one action above the bar.
                · The About page reads each Telegram room's real title, picture and member count,
                  and shows the creator's portrait.
                · Back is navigation first: from any tab it returns to Upload; inside Settings it
                  goes up one page.
                · Light, dark and true black, eighteen palettes, and system bars that follow them.
                """.trimIndent(),
        )
}
