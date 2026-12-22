package com.uplixam3e.net

import android.content.ContentResolver
import android.net.Uri
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** A reply: the status and the body, read once so the connection can be closed. */
class Resp(
    val code: Int,
    val body: String,
) {
    val ok: Boolean get() = code in 200..299
}

/** How far along a body being sent is, and whether the user has given up on it. */
class SendIo(
    val onProgress: (sent: Long, total: Long) -> Unit = { _, _ -> },
    val cancelled: () -> Boolean = { false },
)

/**
 * The HTTP the whole app uses: `HttpURLConnection`, no client library.
 *
 * Every body is sent with an EXACT Content-Length — the multipart length is computed from the head,
 * the file size and the tail. That matters: GoFile answers a chunked multipart body with HTTP 500
 * "error-query", and every working client sends Content-Length.
 */
object Http {
    const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36"

    fun open(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
    ): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 25_000
        conn.readTimeout = 90_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", UA)
        conn.setRequestProperty("Accept", "*/*")
        headers.forEach { (key, value) -> conn.setRequestProperty(key, value) }
        return conn
    }

    /** Reads a reply's body, including the body of an error reply — that is where hosts explain. */
    fun read(conn: HttpURLConnection): String {
        val stream: InputStream? =
            try {
                conn.inputStream
            } catch (t: Throwable) {
                conn.errorStream
            }
        if (stream == null) return ""
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
            }
            out.toString("UTF-8")
        }
    }

    fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): Resp {
        val conn = open(url, "GET", headers)
        return try {
            Resp(conn.responseCode, read(conn))
        } finally {
            conn.disconnect()
        }
    }

    fun sendJson(
        url: String,
        method: String,
        json: String,
        headers: Map<String, String> = emptyMap(),
    ): Resp {
        val body = json.toByteArray(StandardCharsets.UTF_8)
        val conn = open(url, method, headers + mapOf("Content-Type" to "application/json"))
        return try {
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(body.size)
            conn.outputStream.use { it.write(body) }
            Resp(conn.responseCode, read(conn))
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Sends one file as `multipart/form-data`, streaming it, with the exact length up front.
     *
     * [extraFields] are the small text parts a host asks for beside the file (send.cm wants a
     * session id); they go in the head, so the file itself is never held in memory.
     */
    fun multipart(
        resolver: ContentResolver,
        uri: Uri,
        endpoint: String,
        field: String,
        fileName: String,
        mime: String,
        size: Long,
        extraFields: List<Pair<String, String>> = emptyList(),
        headers: Map<String, String> = emptyMap(),
        io: SendIo = SendIo(),
    ): Resp {
        val boundary = "----UplixaM3e" + System.currentTimeMillis().toString(16)
        val safeName = fileName.replace("\"", "_").replace("\r", " ").replace("\n", " ")
        val head =
            buildString {
                extraFields.forEach { (key, value) ->
                    append("--").append(boundary).append("\r\n")
                    append("Content-Disposition: form-data; name=\"").append(key).append("\"\r\n\r\n")
                    append(value).append("\r\n")
                }
                append("--").append(boundary).append("\r\n")
                append("Content-Disposition: form-data; name=\"").append(field).append("\"; filename=\"")
                append(safeName).append("\"\r\n")
                append("Content-Type: ").append(mime.ifBlank { "application/octet-stream" }).append("\r\n\r\n")
            }.toByteArray(StandardCharsets.UTF_8)
        val tail = "\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8)

        val conn =
            open(
                endpoint,
                "POST",
                headers + mapOf("Content-Type" to "multipart/form-data; boundary=$boundary"),
            )
        return try {
            conn.doOutput = true
            val known = size > 0
            val total = if (known) head.size.toLong() + size + tail.size else -1L
            if (known) {
                conn.setFixedLengthStreamingMode(total)
            } else {
                conn.setChunkedStreamingMode(256 * 1024)
            }
            conn.outputStream.use { raw ->
                val out = raw.buffered(256 * 1024)
                out.write(head)
                var sent = 0L
                val input: InputStream =
                    resolver.openInputStream(uri)?.buffered(256 * 1024)
                        ?: throw IllegalStateException("cannot open the selected file")
                input.use { stream ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        if (io.cancelled()) throw SendCancelled()
                        val n = stream.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        sent += n
                        io.onProgress(head.size + sent, if (known) total else head.size + sent + tail.size)
                    }
                }
                out.write(tail)
                out.flush()
                io.onProgress(if (known) total else head.size + sent + tail.size, if (known) total else head.size + sent + tail.size)
            }
            Resp(conn.responseCode, read(conn))
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Sends the file as the whole body: a PUT or POST of the raw bytes, with the exact length.
     *
     * Buzzheavier and FileDitch both want this, and both answer 411 or 413 to a chunked body.
     * [basicKey] is sent as HTTP Basic with an empty user name, which is how Pixeldrain wants its
     * API key. Redirects are followed here rather than by the platform, because the platform
     * re-sends the body on some codes and drops it on others.
     */
    fun rawBody(
        resolver: ContentResolver,
        uri: Uri,
        endpoint: String,
        method: String,
        size: Long,
        mime: String?,
        basicKey: String? = null,
        headers: Map<String, String> = emptyMap(),
        io: SendIo = SendIo(),
    ): Resp {
        var url = endpoint
        repeat(MAX_REDIRECTS) {
            val conn = open(url, method, headers)
            conn.instanceFollowRedirects = false
            try {
                if (!mime.isNullOrBlank()) conn.setRequestProperty("Content-Type", mime)
                if (!basicKey.isNullOrEmpty()) {
                    val basic =
                        android.util.Base64.encodeToString(
                            (":" + basicKey).toByteArray(StandardCharsets.UTF_8),
                            android.util.Base64.NO_WRAP,
                        )
                    conn.setRequestProperty("Authorization", "Basic $basic")
                }
                conn.doOutput = true
                if (size > 0) {
                    conn.setFixedLengthStreamingMode(size)
                } else {
                    conn.setChunkedStreamingMode(256 * 1024)
                }
                conn.outputStream.use { raw ->
                    val out = raw.buffered(256 * 1024)
                    val input: InputStream =
                        resolver.openInputStream(uri)?.buffered(256 * 1024)
                            ?: throw IllegalStateException("cannot open the selected file")
                    input.use { stream ->
                        val buffer = ByteArray(256 * 1024)
                        var sent = 0L
                        while (true) {
                            if (io.cancelled()) throw SendCancelled()
                            val n = stream.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            sent += n
                            io.onProgress(sent, if (size > 0) size else sent)
                        }
                    }
                    out.flush()
                }
                val code = conn.responseCode
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    val location = conn.getHeaderField("Location")
                    if (!location.isNullOrEmpty()) {
                        url =
                            if (location.startsWith("http")) {
                                location
                            } else {
                                URL(URL(url), location).toString()
                            }
                        return@repeat
                    }
                }
                return Resp(code, read(conn))
            } finally {
                conn.disconnect()
            }
        }
        return Resp(508, "too many redirects")
    }

    private const val MAX_REDIRECTS = 4

    /** The first link in a reply, for the hosts that answer in plain text or in HTML. */
    fun firstUrl(body: String?): String {
        val text = body ?: return ""
        val match = Regex("""https?://[^\s"'<>\\]+""").find(text) ?: return ""
        return match.value.trimEnd('.', ',', ')', ']')
    }

    /** A URL's path segment, decoded, for the name a link implies. */
    fun lastSegment(path: String): String {
        val clean = path.substringBefore('?').trimEnd('/')
        val last = clean.substringAfterLast('/')
        return runCatching { java.net.URLDecoder.decode(last, "UTF-8") }.getOrDefault(last)
    }

    /** A name in a URL, with a space written as %20 rather than as a plus. */
    fun encodePath(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    /** The host of a link, lower case, or "" when it has none. */
    fun hostOf(url: String): String =
        runCatching { URL(url).host?.lowercase() ?: "" }.getOrDefault("")

    /** A reply body read as JSON, or null when it is not JSON at all. */
    fun jsonOrNull(body: String?): org.json.JSONObject? =
        runCatching { org.json.JSONObject(body ?: "") }.getOrNull()
}

/** Thrown when the user cancels a transfer mid-body. */
class SendCancelled : Exception("cancelled")

/** Reads a stream fully into a byte array, for the small replies that are JSON. */
fun InputStream.readBytesBounded(): ByteArray =
    BufferedInputStream(this).use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        out.toByteArray()
    }
