package com.uplixam3e.core

import com.uplixam3e.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** What GitHub says about the repository: who owns it, and how many people starred it. */
data class RepoInfo(
    val owner: String,
    val avatarUrl: String?,
    val stars: Int,
    val forks: Int,
    val description: String,
    val pageUrl: String,
)

/**
 * The repository, read from GitHub's own API.
 *
 * The star count is the one number that says whether anyone else is using this, and it changes
 * without a release, so it is fetched rather than written down. A failure returns null and the card
 * falls back to the plain link, which never needs the network.
 */
object GitHubRepo {
    private const val API = "https://api.github.com/repos/SwitchToWork/Uplixa"

    private var cached: RepoInfo? = null
    private var cachedAt = 0L

    suspend fun fetch(force: Boolean = false): RepoInfo? =
        withContext(Dispatchers.IO) {
            val fresh = cached
            if (!force && fresh != null && System.currentTimeMillis() - cachedAt < 10 * 60_000) {
                return@withContext fresh
            }
            val info =
                runCatching {
                    val reply =
                        Http.get(
                            API,
                            mapOf(
                                "Accept" to "application/vnd.github+json",
                                "User-Agent" to "Uplixa/${com.uplixam3e.BuildConfig.VERSION_NAME}",
                            ),
                        )
                    if (!reply.ok) return@runCatching null
                    val json = JSONObject(reply.body)
                    RepoInfo(
                        owner = json.optJSONObject("owner")?.optString("login").orEmpty().ifEmpty { "SwitchToWork" },
                        avatarUrl = json.optJSONObject("owner")?.optString("avatar_url"),
                        stars = json.optInt("stargazers_count", 0),
                        forks = json.optInt("forks_count", 0),
                        description = json.optString("description").orEmpty(),
                        pageUrl = json.optString("html_url").ifEmpty { Developer.GITHUB },
                    )
                }.getOrNull()
            Logs.add("about", "github repo -> ${info?.let { "${it.owner}, ${it.stars} star(s)" } ?: "no answer"}")
            if (info != null) {
                cached = info
                cachedAt = System.currentTimeMillis()
            }
            info
        }
}
