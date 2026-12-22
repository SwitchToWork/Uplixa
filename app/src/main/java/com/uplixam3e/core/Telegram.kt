package com.uplixam3e.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What Telegram's own preview page says about a channel. */
data class TelegramInfo(
    val title: String,
    val members: String?,
    val photoUrl: String?,
)

/**
 * Reads a channel's public preview page.
 *
 * Telegram has no open API for a channel's title, picture or member count, so the page it serves to
 * a browser is the source: it carries all three as `og:` tags and a member line. A failure returns
 * null and the card falls back to the handle, which never needs the network.
 */
object TelegramDirectory {
    // Escaped strings rather than raw ones: a raw string cannot end in a quote without eating its
    // own terminator, and these patterns all end in one.
    private val titlePattern = Regex("<meta property=\"og:title\" content=\"([^\"]+)\"")
    private val photoPattern = Regex("<meta property=\"og:image\" content=\"([^\"]+)\"")
    private val membersPattern = Regex("tgme_page_extra\">([^<]+)<")

    private val cache = mutableMapOf<String, TelegramInfo?>()

    /** The last answer for [handle], if there is one — so a re-composed card starts filled in. */
    fun cached(handle: String): TelegramInfo? = synchronized(cache) { cache[handle] }

    suspend fun fetch(handle: String): TelegramInfo? =
        withContext(Dispatchers.IO) {
            synchronized(cache) { cache[handle] }?.let { return@withContext it }
            val info =
                runCatching {
                    val reply = com.uplixam3e.net.Http.get("https://t.me/$handle", mapOf("Accept-Language" to "en"))
                    if (!reply.ok) return@runCatching null
                    val name = titlePattern.find(reply.body)?.groupValues?.get(1)?.trim() ?: return@runCatching null
                    TelegramInfo(
                        title = name,
                        members = membersPattern.find(reply.body)?.groupValues?.get(1)?.trim(),
                        photoUrl = photoPattern.find(reply.body)?.groupValues?.get(1),
                    )
                }.getOrNull()
            Logs.add("about", "telegram @$handle -> ${info?.title ?: "no preview"}")
            synchronized(cache) { cache[handle] = info }
            info
        }
}
