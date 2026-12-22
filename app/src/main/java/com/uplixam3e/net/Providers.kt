package com.uplixam3e.net

import com.uplixam3e.core.Logs
import com.uplixam3e.core.Prefs

/**
 * The free upload hosts, and how each one wants a file.
 *
 * Only hosts that accept a gigabyte or more are here. Each entry carries what the picker shows —
 * its size limit and one honest sentence about it — and what the uploader needs to talk to it: the
 * mode, the endpoint, the form field, and the JSON key the link comes back under.
 */
enum class HostMode {
    /** The two-step GoFile flow. */
    GOFILE,

    /** Raw PUT, needs an API key. */
    PIXELDRAIN,

    /** Raw PUT to buzzheavier; the link is built from the returned id. */
    BUZZ,

    /** Multipart POST, the reply body contains the URL. */
    MULTI_TEXT,

    /** Multipart POST, the reply is JSON and the URL is at [Host.jsonKey]. */
    MULTI_JSON,

    /** PUT the raw body to url + filename. */
    RAW_PUT,

    /** POST the raw body to url + filename. */
    RAW_POST,

    /** FileDitch: raw POST with the name in the query string. */
    FILEDITCH,

    /** send.cm: server + session, then a multipart POST. */
    SENDCM,

    /** Google Drive, into the signed-in account. */
    GDRIVE,

    /** wormhole.app, encrypted on the device before it leaves. */
    WORMHOLE,

    /** The user's own server. */
    CUSTOM,
}

data class Host(
    val id: String,
    val name: String,
    val limit: String,
    val note: String,
    val category: String,
    val mode: HostMode,
    val url: String = "",
    val field: String = "file",
    val jsonKey: String? = null,
) {
    val needsKey: Boolean
        get() = mode == HostMode.PIXELDRAIN || mode == HostMode.SENDCM

    /** The line under the host's name in the picker: its limit, then what it is good at. */
    val subtitle: String
        get() = "$limit · $note"
}

object Providers {
    /** Grouped largest-first: unlimited, then 10 GB and up, then 1–10 GB. */
    val all: List<Host> =
        listOf(
            Host(
                id = "gofile",
                name = "GoFile",
                limit = "No fixed limit",
                note = "Anonymous and fast. Links stay up while they keep getting downloads.",
                category = "Unlimited",
                mode = HostMode.GOFILE,
            ),
            Host(
                id = "buzzheavier",
                name = "Buzzheavier",
                limit = "No size limit",
                note = "Anonymous, no size limit, no speed cap. Files live while they keep being downloaded.",
                category = "Unlimited",
                mode = HostMode.BUZZ,
                url = "https://w.buzzheavier.com/",
            ),
            Host(
                id = "filebin",
                name = "filebin.net",
                limit = "No size limit, 6 days",
                note = "Anonymous. Files sit in a public bin and expire after about 6 days.",
                category = "Unlimited",
                mode = HostMode.RAW_POST,
                url = "https://filebin.net/uplixa/",
            ),
            Host(
                id = "vikingfile",
                name = "VikingFile",
                limit = "No size limit",
                note = "Anonymous, unlimited size and speed. Untested — may be down.",
                category = "Unlimited",
                mode = HostMode.MULTI_TEXT,
                url = "https://vikingfile.com/api/upload",
            ),
            Host(
                id = "custom",
                name = "My server",
                limit = "Your own disk",
                note = "Upload to your own server. Set its URL in Settings → Uploads.",
                category = "Unlimited",
                mode = HostMode.CUSTOM,
            ),
            Host(
                id = "fileditch",
                name = "FileDitch",
                limit = "150 GB",
                note = "Anonymous, up to 150 GB a file. Files are kept while they stay in use.",
                category = "10 GB and up",
                mode = HostMode.FILEDITCH,
                url = "https://new.fileditch.com/upload.php",
            ),
            Host(
                id = "sendcm",
                name = "send.cm",
                limit = "100 GB",
                note = "Anonymous, up to 100 GB a file. May want a session — if it fails, try another host.",
                category = "10 GB and up",
                mode = HostMode.SENDCM,
                url = "https://send.cm/api/upload/server",
            ),
            Host(
                id = "gdrive",
                name = "Google Drive",
                limit = "15 GB on a free account",
                note = "Saves into your own Drive through Android's file picker. No sign-in, no account access.",
                category = "10 GB and up",
                mode = HostMode.GDRIVE,
            ),
            Host(
                id = "pixeldrain",
                name = "Pixeldrain",
                limit = "20 GB on the free plan",
                note = "Very fast. Needs a free API key.",
                category = "10 GB and up",
                mode = HostMode.PIXELDRAIN,
            ),
            Host(
                id = "wormhole",
                name = "Wormhole",
                limit = "5 GB, 24 hours",
                note = "End-to-end encrypted: the key rides inside the link and never reaches the server.",
                category = "1 to 10 GB",
                mode = HostMode.WORMHOLE,
            ),
            Host(
                id = "tempsh",
                name = "temp.sh",
                limit = "4 GB",
                note = "Anonymous, files kept 3 days.",
                category = "1 to 10 GB",
                mode = HostMode.MULTI_TEXT,
                url = "https://temp.sh/upload",
            ),
            Host(
                id = "fileio",
                name = "file.io",
                limit = "2 GB",
                note = "Anonymous. The file is deleted after the first download.",
                category = "1 to 10 GB",
                mode = HostMode.MULTI_JSON,
                url = "https://file.io",
                jsonKey = "link",
            ),
        )

    /** The catalogue in display order, grouped by size. */
    val groups: List<Pair<String, List<Host>>>
        get() = all.groupBy { it.category }.toList()

    fun get(id: String?): Host? = all.firstOrNull { it.id == id }

    /**
     * The hosts in the order the user arranged them.
     *
     * Ids that are no longer in the catalogue are dropped, and any host the stored order does not
     * mention is appended in catalogue order — so a build that adds a host does not hide it.
     */
    fun ordered(): List<Host> {
        val saved = Prefs.hostOrder.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (saved.isEmpty()) return all
        val byId = all.associateBy { it.id }
        val chosen = saved.mapNotNull { byId[it] }
        val rest = all.filterNot { host -> chosen.any { it.id == host.id } }
        return chosen + rest
    }

    /** Moves the host at [from] to [to] and stores the result. */
    fun moveHost(
        from: Int,
        to: Int,
    ) {
        val list = ordered().toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        val moved = list.removeAt(from)
        list.add(to, moved)
        Prefs.hostOrder = list.joinToString(",") { it.id }
        Logs.add("hosts", "order: " + list.joinToString(", ") { it.name })
    }

    fun nameOf(id: String?): String = get(id)?.name ?: (id ?: "host")
}
