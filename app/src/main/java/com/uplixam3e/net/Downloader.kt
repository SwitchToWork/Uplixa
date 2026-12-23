package com.uplixam3e.net

import com.uplixam3e.core.Fmt
import com.uplixam3e.core.Errors
import com.uplixam3e.core.Logs
import org.json.JSONObject
import java.security.MessageDigest

/** One file behind a share link, and the cookie its host wants when it is fetched. */
data class ResolvedItem(
    val url: String,
    val name: String,
    val cookie: String = "",
)

data class Resolved(
    val items: List<ResolvedItem> = emptyList(),
    val error: String? = null,
) {
    val ok: Boolean get() = error == null && items.isNotEmpty()
}

/**
 * Turns a share link from a file host into one or more direct download URLs, so the app can fetch
 * the file itself instead of sending the user to the host's site.
 *
 * Understands GoFile, Pixeldrain, tmpfiles.org, and any plain http(s) link to a file.
 *
 * GoFile is the fiddly one: resolving a `/d/<code>` link needs a guest account token, the site's
 * rotating website token, and the right headers — without them the API answers 404 or
 * "error-notPremium". The direct file URL it returns then needs that same token as an
 * `accountToken` cookie.
 */
object Downloader {
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36"

    fun resolve(
        raw: String,
        token: String,
    ): Resolved {
        var link = raw.trim()
        if (link.isEmpty()) return Resolved(error = "That link is empty.")
        if (!link.matches(Regex("(?i)^[a-z][a-z0-9+.-]*://.*"))) link = "https://$link"

        val url = runCatching { java.net.URL(link) }.getOrNull() ?: return Resolved(error = "That is not a valid link.")
        val host = url.host?.lowercase() ?: ""
        val path = url.path ?: ""

        Logs.add("download", "resolve $host  $link")
        val resolved =
            try {
                when {
                    host.endsWith("gofile.io") -> gofile(path, token)
                    host.endsWith("pixeldrain.com") -> pixeldrain(path)
                    host.endsWith("tmpfiles.org") -> tmpfiles(link, path)
                    else -> Resolved(listOf(ResolvedItem(link, Fmt.safeName(path, "download"))))
                }
            } catch (t: Throwable) {
                val message = t.javaClass.simpleName + (t.message?.let { ": $it" } ?: "")
                Logs.add("download", "resolve EXCEPTION $message")
                return Resolved(error = message)
            }
        Logs.add(
            "download",
            host + " -> " +
                if (resolved.ok) {
                    "${resolved.items.size} file(s), first: ${resolved.items.first().url}"
                } else {
                    "ERROR ${resolved.error}"
                },
        )
        return resolved
    }

    /* -------------------------------------------------------------- Pixeldrain */

    /** Downloading needs no key — only uploading does. */
    private fun pixeldrain(path: String): Resolved {
        if (path.startsWith("/u/")) {
            val id = path.substring(3).replace("/", "")
            if (id.isEmpty()) return Resolved(error = "Pixeldrain: no file id in the link")
            var name = "pixeldrain-$id"
            runCatching {
                val reply = Http.get("https://pixeldrain.com/api/file/$id/info")
                if (reply.ok) {
                    val reported = JSONObject(reply.body).optString("name", "")
                    if (reported.isNotEmpty()) name = reported
                }
            }
            return Resolved(listOf(ResolvedItem("https://pixeldrain.com/api/file/$id", name)))
        }
        if (path.startsWith("/api/file/")) {
            return Resolved(listOf(ResolvedItem("https://pixeldrain.com$path", Fmt.safeName(path))))
        }
        if (path.startsWith("/d/") || path.startsWith("/l/")) {
            return Resolved(error = "Pixeldrain: that is a folder link, not a single file")
        }
        return Resolved(error = "Pixeldrain: unrecognised link")
    }

    /* ------------------------------------------------------------------ GoFile */

    private fun gofile(
        path: String,
        userToken: String,
    ): Resolved {
        val code = if (path.startsWith("/d/")) path.substring(3).replace("/", "") else ""
        if (code.isEmpty()) return Resolved(error = "GoFile: unrecognised link (expected gofile.io/d/…)")

        val configToken = configWebsiteToken()
        val accounts = if (userToken.isNotBlank()) listOf(userToken.trim(), "") else listOf("")
        var data: JSONObject? = null
        var lastError: String? = null
        var usedToken = ""

        for (account in accounts) {
            if (data != null) break
            val accountToken = if (account.isNotEmpty()) account else guestToken()
            if (accountToken.isEmpty()) {
                lastError = "no account token"
                continue
            }
            for (wt in websiteTokenCandidates(configToken, accountToken)) {
                if (data != null) break
                val endpoint =
                    "https://api.gofile.io/contents/" + Http.encodePath(code) +
                        "?wt=" + Http.encodePath(wt) + "&cache=true"
                val reply =
                    http(
                        endpoint,
                        headers =
                            mapOf(
                                "Authorization" to "Bearer $accountToken",
                                "X-Website-Token" to wt,
                            ),
                    )
                Logs.add("gofile", "contents -> ${reply.code} ${Logs.snippet(reply.body)}")
                if (reply.ok) {
                    val json = Http.jsonOrNull(reply.body)
                    if (json != null && json.optString("status") == "ok") {
                        data = json.optJSONObject("data")
                        usedToken = accountToken
                    } else {
                        lastError = Errors.plainMessage(reply.body).ifEmpty { "that link did not resolve" }
                    }
                } else {
                    lastError = Errors.http("GoFile", reply.code, reply.body)
                }
            }
            if (data == null) {
                val legacy =
                    "https://api.gofile.io/getContent?contentId=" + Http.encodePath(code) +
                        "&token=" + Http.encodePath(accountToken) +
                        "&wt=" + Http.encodePath(configToken) + "&cache=true"
                val reply = http(legacy)
                Logs.add("gofile", "legacy -> ${reply.code} ${Logs.snippet(reply.body)}")
                if (reply.ok) {
                    val json = Http.jsonOrNull(reply.body)
                    if (json != null && json.optString("status") == "ok") {
                        data = json.optJSONObject("data")
                        usedToken = accountToken
                    }
                }
            }
        }

        val items = mutableListOf<ResolvedItem>()
        if (data != null) {
            val cookie = if (usedToken.isNotEmpty()) "accountToken=$usedToken" else ""
            val children = data.optJSONObject("children") ?: data.optJSONObject("contents")
            if (children != null) {
                val names = children.names()
                for (i in 0 until (names?.length() ?: 0)) {
                    val key = names?.optString(i) ?: continue
                    val child = children.optJSONObject(key) ?: continue
                    val direct = child.optString("link", "").ifEmpty { child.optString("directLink", "") }
                    if (direct.isEmpty()) continue
                    items += ResolvedItem(direct, Fmt.safeName(child.optString("name", "file")), cookie)
                }
            } else {
                val direct = data.optString("link", "").ifEmpty { data.optString("directLink", "") }
                if (direct.isNotEmpty()) {
                    items += ResolvedItem(direct, Fmt.safeName(data.optString("name", "file")), cookie)
                }
            }
        }
        if (items.isNotEmpty()) return Resolved(items)

        val why = lastError ?: "no downloadable file in that link"
        val hint =
            if (lastError != null && (lastError.contains("401") || lastError.contains("403") || lastError.contains("Premium"))) {
                " — GoFile now restricts resolving other people's links (its listing API is Premium-only). Try another host."
            } else {
                ""
            }
        return Resolved(error = "GoFile: $why$hint")
    }

    /** A guest account token, so public links resolve without a login. */
    private fun guestToken(): String {
        runCatching {
            val reply = http("https://api.gofile.io/accounts", method = "POST")
            val token = Http.jsonOrNull(reply.body)?.optJSONObject("data")?.optString("token", "") ?: ""
            if (token.isNotEmpty()) return token
        }
        runCatching {
            val reply = Http.get("https://api.gofile.io/createAccount")
            val token = Http.jsonOrNull(reply.body)?.optJSONObject("data")?.optString("token", "") ?: ""
            if (token.isNotEmpty()) return token
        }
        return ""
    }

    /** The site's rotating token, scraped out of its config bundle (may be a decoy). */
    private fun configWebsiteToken(): String {
        val urls = listOf("https://gofile.io/dist/js/config.js", "https://gofile.io/dist/js/alljs.js")
        for (url in urls) {
            val reply = runCatching { Http.get(url) }.getOrNull() ?: continue
            if (!reply.ok) continue
            val at = reply.body.indexOf("appdata.wt")
            if (at < 0) continue
            val first = reply.body.indexOf('"', at)
            val second = if (first < 0) -1 else reply.body.indexOf('"', first + 1)
            if (first > 0 && second > first) return reply.body.substring(first + 1, second)
        }
        return ""
    }

    /**
     * GoFile computes the website token on the client and validates it server-side:
     * sha256(userAgent::language::accountToken::timeWindow::salt), with the window rotating every
     * four hours. A stale or absent token is what produces "error-notPremium", so the candidates
     * cover the scraped value, the well-known constant, and the current and previous window.
     */
    private fun websiteTokenCandidates(
        configToken: String,
        account: String,
    ): List<String> {
        val out = mutableListOf<String>()
        if (configToken.isNotEmpty()) out += configToken
        out += "4fd6sg89d7s6"
        val window = System.currentTimeMillis() / 1000L / 14400L
        val salts = listOf("9844d94d963d30", "12af056dacea0b")
        for (salt in salts) {
            for (w in window downTo window - 1) {
                out += sha256Hex("$UA::en-US::$account::$w::$salt")
            }
        }
        return out
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder()
        digest.forEach { builder.append(String.format("%02x", it.toInt() and 0xFF)) }
        return builder.toString()
    }

    /* ---------------------------------------------------------------- tmpfiles */

    private fun tmpfiles(
        full: String,
        path: String,
    ): Resolved {
        if (path.startsWith("/dl/")) return Resolved(listOf(ResolvedItem(full, Fmt.safeName(path, "download"))))
        val clean = path.removePrefix("/")
        if (clean.isEmpty()) return Resolved(error = "tmpfiles.org: unrecognised link")
        return Resolved(listOf(ResolvedItem("https://tmpfiles.org/dl/$clean", Fmt.safeName(path, "download"))))
    }

    /* ------------------------------------------------------------------ helpers */

    private fun http(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
    ): Resp {
        val conn =
            Http.open(
                url,
                method,
                headers +
                    mapOf(
                        "Referer" to "https://gofile.io/",
                        "Origin" to "https://gofile.io",
                        "X-BL" to "en-US",
                        "Accept" to "application/json, text/plain, */*",
                    ),
            )
        return try {
            if (method == "POST") {
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(0)
                conn.outputStream.use { }
            }
            Resp(conn.responseCode, Http.read(conn))
        } finally {
            conn.disconnect()
        }
    }
}
