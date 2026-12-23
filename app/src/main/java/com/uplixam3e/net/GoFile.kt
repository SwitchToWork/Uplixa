package com.uplixam3e.net

import com.uplixam3e.core.Logs
import java.security.MessageDigest

/**
 * GoFile's guest session, and the website token its API insists on.
 *
 * The token is no longer the static value in `config.js` — that one is a decoy, and sending it is
 * answered with `error-notPremium`. The real one is computed in the browser:
 *
 * ```
 * wt = sha256("{userAgent}::{language}::{accountToken}::{window}::{salt}")
 * window = floor(unixTime / 14400)      // a four-hour bucket
 * ```
 *
 * The server recomputes it, so the `User-Agent` and `X-BL` we send **must** be the strings hashed
 * into it. Sending a burst of guesses is what earns the 429: GoFile limits per IP and per account,
 * and a handful of back-to-back calls is enough. So this makes one token, one request, and backs
 * off when told to.
 *
 * If downloads start failing with `error-notPremium` again, the salt has rotated: replace [SALT]
 * with the value in `gofile.io/dist/js/wt.obf.js`.
 */
object GoFile {
    private const val SALT = "12af056dacea0b"
    private const val LANGUAGE = "en-US"
    private const val WINDOW_SECONDS = 14400L

    private var account: String = ""
    private var accountAt: Long = 0L

    /** A guest account, reused for the life of the process: creating one per attempt is a 429. */
    fun token(force: Boolean = false): String {
        val now = System.currentTimeMillis()
        if (!force && account.isNotEmpty() && now - accountAt < 25 * 60_000) return account
        val created =
            runCatching {
                // A POST with no body: GoFile answers with a fresh guest account.
                val conn = Http.open("https://api.gofile.io/accounts", "POST")
                try {
                    conn.doOutput = true
                    conn.setFixedLengthStreamingMode(0)
                    conn.outputStream.use { }
                    Http.jsonOrNull(Http.read(conn))
                        ?.optJSONObject("data")
                        ?.optString("token", "")
                        .orEmpty()
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault("")
        if (created.isNotEmpty()) {
            account = created
            accountAt = now
            Logs.add("gofile", "guest account created")
        } else {
            Logs.add("gofile", "no guest account")
        }
        return account
    }

    /** The website token for [accountToken], [offset] buckets back — one is enough for clock skew. */
    fun websiteToken(
        accountToken: String,
        offset: Int = 0,
    ): String {
        val window = System.currentTimeMillis() / 1000L / WINDOW_SECONDS + offset
        return sha256("${Http.UA}::$LANGUAGE::$accountToken::$window::$SALT")
    }

    /**
     * The listing call, with the parameters GoFile's own web client sends. Without them the reply is
     * the same "ok" but with children left out of the first page.
     */
    fun contentsUrl(code: String): String =
        "https://api.gofile.io/contents/" + Http.encodePath(code) +
            "?contentFilter=&page=1&pageSize=1000&sortField=createTime&sortDirection=-1&cache=true"

    fun headers(
        accountToken: String,
        offset: Int = 0,
    ): Map<String, String> =
        mapOf(
            "Authorization" to "Bearer $accountToken",
            "X-Website-Token" to websiteToken(accountToken, offset),
            "X-BL" to LANGUAGE,
            "User-Agent" to Http.UA,
            "Cookie" to "accountToken=$accountToken",
            "Referer" to "https://gofile.io/",
            "Origin" to "https://gofile.io",
            "Accept" to "application/json, text/plain, */*",
        )

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(digest.size * 2)
        digest.forEach { builder.append(String.format("%02x", it.toInt() and 0xFF)) }
        return builder.toString()
    }
}
