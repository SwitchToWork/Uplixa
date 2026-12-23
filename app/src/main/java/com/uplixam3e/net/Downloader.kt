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
        if (code.isEmpty()) return Resolved(error = "That is not a GoFile link — expected gofile.io/d/…")

        // One account, reused; one token per attempt; at most four requests. GoFile limits per IP
        // and per account, and a burst of guesses is exactly what earns a 429.
        val account = userToken.trim().ifEmpty { GoFile.token() }
        if (account.isEmpty()) {
            return Resolved(error = "GoFile did not hand out a guest session. Try again in a minute.")
        }

        var code429 = 0
        var body = ""
        var status = ""
        for (attempt in 0..3) {
            // The last two attempts step back one four-hour bucket, in case the server's clock has
            // already rolled over and ours has not.
            val offset = if (attempt >= 2) -1 else 0
            val reply = http(GoFile.contentsUrl(code), headers = GoFile.headers(account, offset))
            code429 = reply.code
            body = reply.body
            val json = Http.jsonOrNull(body)
            status = json?.optString("status").orEmpty()
            Logs.add("gofile", "contents $code -> ${reply.code} ${Logs.snippet(body)}")

            if (reply.ok && status == "ok") {
                val data = json?.optJSONObject("data") ?: continue
                val items = collect(data, "accountToken=$account")
                if (items.isNotEmpty()) return Resolved(items)
                return Resolved(error = "That GoFile link has no downloadable file in it.")
            }
            when {
                reply.code == 429 || status == "error-rateLimit" -> {
                    // Back off the way GoFile asks: a few seconds, then longer.
                    runCatching { Thread.sleep(3_000L * (attempt + 1)) }
                }
                status == "error-notPremium" -> Unit // next pass uses the previous bucket
                else -> break
            }
        }

        val why =
            when {
                code429 == 429 || status == "error-rateLimit" ->
                    "GoFile is limiting this network. Wait a minute and press Retry, or open the " +
                        "same file on another host."
                status == "error-notPremium" ->
                    "GoFile refused the listing. Try again in a few minutes — if it keeps happening, " +
                        "the app needs a newer token."
                code429 == 404 -> "GoFile has no such file. The link may have expired."
                else -> Errors.http("GoFile", code429, body)
            }
        return Resolved(error = why)
    }

    /** A listing's files, whichever shape the reply arrived in. */
    private fun collect(
        data: JSONObject,
        cookie: String,
    ): List<ResolvedItem> {
        val items = mutableListOf<ResolvedItem>()
        val children = data.optJSONObject("children") ?: data.optJSONObject("contents")
        if (children != null) {
            val names = children.names()
            for (i in 0 until (names?.length() ?: 0)) {
                val child = children.optJSONObject(names?.optString(i) ?: continue) ?: continue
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
        return items
    }

    /** A guest account token, so public links resolve without a login. */

    /** The site's rotating token, scraped out of its config bundle (may be a decoy). */

    /**
     * GoFile computes the website token on the client and validates it server-side:
     * sha256(userAgent::language::accountToken::timeWindow::salt), with the window rotating every
     * four hours. A stale or absent token is what produces "error-notPremium", so the candidates
     * cover the scraped value, the well-known constant, and the current and previous window.
     */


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
