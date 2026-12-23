package com.uplixam3e.core

/**
 * A server's failure, said in a sentence.
 *
 * A host that refuses a request usually answers with JSON — `{"status":"error-rateLimit","data":{…}}`
 * — and pasting that into the list is noise: it is not what went wrong, and it says nothing about
 * what to do. This turns a code and a body into one line, and never shows a blob.
 */
object Errors {
    fun http(
        host: String,
        code: Int,
        body: String = "",
    ): String =
        when {
            code == 401 || code == 403 ->
                "$host refused the request ($code). Its API may need a key — check Settings → Uploads."
            code == 404 -> "$host has no such file (404). The link may have expired, or the file was deleted."
            code == 410 -> "$host says the file is gone (410)."
            code == 429 ->
                "$host is limiting this network ($code). Wait a minute, or send it to another host."
            code == 503 -> "$host is down or overloaded (503). Try again shortly."
            code in 500..599 -> "$host had a server error ($code). Try again shortly."
            code in 300..399 -> "$host redirected somewhere unexpected ($code)."
            else -> {
                val plain = plainMessage(body)
                if (plain.isEmpty()) "$host answered HTTP $code." else "$host: $plain ($code)"
            }
        }

    /** The host's own sentence, when it wrote one — a JSON field or plain text, never a blob. */
    fun plainMessage(body: String): String {
        val text = body.trim()
        if (text.isEmpty()) return ""
        if (text.startsWith("{")) {
            for (key in listOf("message", "error", "detail", "status", "msg")) {
                val found =
                    Regex("\"" + key + "\"\\s*:\\s*\"([^\"]{1,120})\"").find(text)?.groupValues?.get(1)
                if (!found.isNullOrBlank() && !found.contains("rateLimit")) return readable(found)
            }
            return ""
        }
        if (text.startsWith("<")) return ""
        return readable(text)
    }

    /** One clean line: no tags, no control characters, and short enough to read in a row. */
    fun readable(value: String): String {
        val cleaned =
            value
                .replace(Regex("<[^>]*>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        if (cleaned.isEmpty()) return ""
        val firstSentence = cleaned.substringBefore(". ").ifEmpty { cleaned }
        return if (firstSentence.length <= 90) firstSentence else firstSentence.take(87).trimEnd() + "…"
    }
}
