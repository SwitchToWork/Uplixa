package com.uplixam3e.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A link the app made, kept so it can be copied or shared again a week later. */
data class SavedLink(
    val id: String,
    val url: String,
    val name: String,
    val size: Long,
    val provider: String,
    val at: Long,
)

/**
 * The link history: every finished upload's link, newest first, stored as JSON in the settings
 * store so it survives the app being killed.
 *
 * The list is capped at [LIMIT]: a history is a convenience, not an archive, and a phone that has
 * uploaded two thousand files should not spend its storage remembering the links.
 */
object LinkStore {
    private const val KEY = "links_json"
    private const val LIMIT = 300

    private val _links = MutableStateFlow<List<SavedLink>>(emptyList())
    val links: StateFlow<List<SavedLink>> = _links

    fun load() {
        val raw = Prefs.raw().getString(KEY, null) ?: return
        val parsed = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                SavedLink(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    url = o.optString("url", ""),
                    name = o.optString("name", "file"),
                    size = o.optLong("size", 0L),
                    provider = o.optString("provider", ""),
                    at = o.optLong("at", 0L),
                )
            }
        }.getOrDefault(emptyList())
        _links.value = parsed
    }

    fun add(
        url: String,
        name: String,
        size: Long,
        provider: String,
    ) {
        if (url.isBlank()) return
        val entry =
            SavedLink(
                id = UUID.randomUUID().toString(),
                url = url,
                name = name,
                size = size,
                provider = provider,
                at = System.currentTimeMillis(),
            )
        // The same link twice is one link: a retried upload must not fill the page with copies.
        val next = (listOf(entry) + _links.value.filter { it.url != url }).take(LIMIT)
        _links.value = next
        save()
    }

    fun remove(id: String) {
        _links.value = _links.value.filterNot { it.id == id }
        save()
    }

    fun clear() {
        _links.value = emptyList()
        save()
    }

    private fun save() {
        val array = JSONArray()
        _links.value.forEach { link ->
            array.put(
                JSONObject()
                    .put("id", link.id)
                    .put("url", link.url)
                    .put("name", link.name)
                    .put("size", link.size)
                    .put("provider", link.provider)
                    .put("at", link.at),
            )
        }
        Prefs.raw().edit().putString(KEY, array.toString()).apply()
    }
}
