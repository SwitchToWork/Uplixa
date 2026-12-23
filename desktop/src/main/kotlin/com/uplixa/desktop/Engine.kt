package com.uplixa.desktop

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean

/** How a host wants a file. The same seven shapes the phone app speaks. */
enum class Mode { GOFILE, PIXELDRAIN, BUZZ, MULTI_TEXT, MULTI_JSON, RAW_PUT, RAW_POST, FILEDITCH, CUSTOM }

data class Host(
    val id: String,
    val name: String,
    val limit: String,
    val note: String,
    val mode: Mode,
    val url: String = "",
    val field: String = "file",
    val jsonKey: String = "",
    val needsKey: Boolean = false,
)

/**
 * The hosts the desktop build can talk to.
 *
 * Wormhole and Google Drive are not here: Wormhole's flow needs the encrypted chunk upload the phone
 * app carries, and Drive is written through Android's own picker, which has no desktop equivalent.
 * Both are named in the README rather than offered and broken.
 */
object Hosts {
    val all =
        listOf(
            Host(
                "gofile", "GoFile", "No fixed limit",
                "Anonymous and fast. Links stay up while they keep getting downloads.",
                Mode.GOFILE,
            ),
            Host(
                "buzzheavier", "Buzzheavier", "No size limit",
                "Anonymous, no size limit, no speed cap.",
                Mode.BUZZ, url = "https://w.buzzheavier.com/",
            ),
            Host(
                "filebin", "filebin.net", "No size limit, 6 days",
                "Anonymous. Files sit in a public bin and expire after about 6 days.",
                Mode.RAW_POST, url = "https://filebin.net/uplixa/",
            ),
            Host(
                "vikingfile", "VikingFile", "No size limit",
                "Anonymous, unlimited size and speed. Untested — may be down.",
                Mode.MULTI_TEXT, url = "https://vikingfile.com/api/upload",
            ),
            Host(
                "fileditch", "FileDitch", "150 GB",
                "Anonymous, up to 150 GB a file. Files are kept while they stay in use.",
                Mode.FILEDITCH, url = "https://new.fileditch.com/upload.php",
            ),
            Host(
                "pixeldrain", "Pixeldrain", "20 GB on the free plan",
                "Very fast. Needs a free API key.",
                Mode.PIXELDRAIN, needsKey = true,
            ),
            Host(
                "tempsh", "temp.sh", "4 GB",
                "Anonymous, files kept 3 days.",
                Mode.MULTI_TEXT, url = "https://temp.sh/upload",
            ),
            Host(
                "fileio", "file.io", "2 GB",
                "Anonymous. The file is deleted after the first download.",
                Mode.MULTI_JSON, url = "https://file.io", jsonKey = "link",
            ),
            Host(
                "custom", "My server", "Your own disk",
                "Upload to your own server. Set its URL in Settings.",
                Mode.CUSTOM,
            ),
        )

    fun get(id: String?): Host = all.firstOrNull { it.id == id } ?: all.first()
}

class Send(
    val onProgress: (Long, Long) -> Unit = { _, _ -> },
    val cancelled: () -> Boolean = { false },
)

class Outcome(
    val ok: Boolean,
    val url: String = "",
    val error: String = "",
)

private const val UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126 Safari/537.36"

private class Stopped : Exception("cancelled")

/**
 * Uploads a file to a host and returns a link.
 *
 * Everything streams: the body is never held in memory, and a multipart length is computed up front
 * so a host that insists on Content-Length gets one.
 */
object Uploader {
    fun upload(
        file: File,
        host: Host,
        token: String,
        serverUrl: String,
        send: Send,
    ): Outcome {
        if (!file.exists() || !file.isFile) return Outcome(false, error = "That file is not readable.")
        return try {
            when (host.mode) {
                Mode.GOFILE -> gofile(file, token, send)
                Mode.PIXELDRAIN -> pixeldrain(file, token, send)
                Mode.BUZZ -> rawPut(file, host.url + enc(file.name), null, send, null)
                Mode.RAW_PUT -> rawPut(file, host.url + enc(file.name), null, send, null)
                Mode.RAW_POST -> rawPost(file, host.url + enc(file.name), send)
                Mode.FILEDITCH -> fileditch(file, send)
                Mode.MULTI_TEXT -> multiText(file, host.url, send)
                Mode.MULTI_JSON -> multiJson(file, host.url, host.jsonKey, send)
                Mode.CUSTOM -> {
                    if (serverUrl.isBlank()) {
                        Outcome(false, error = "Set your server's URL in Settings first.")
                    } else {
                        multiText(file, serverUrl, send)
                    }
                }
            }
        } catch (_: Stopped) {
            Outcome(false, error = "Cancelled")
        } catch (t: Throwable) {
            Outcome(false, error = t.javaClass.simpleName + (t.message?.let { ": $it" } ?: ""))
        }
    }

    private fun gofile(file: File, token: String, send: Send): Outcome {
        val servers = runCatching { get("https://api.gofile.io/servers") }.getOrDefault("")
        val server = Regex("\"name\"\\s*:\\s*\"([^\"]+)\"").find(servers)?.groupValues?.get(1) ?: "store1"
        val endpoint = "https://$server.gofile.io/contents/uploadfile"
        val headers = if (token.isNotBlank()) mapOf("Authorization" to "Bearer $token") else emptyMap()
        val reply = multipart(file, endpoint, "file", headers, send, emptyList())
        if (!reply.ok) return Outcome(false, error = "GoFile answered HTTP ${reply.code}")
        val link =
            Regex("\"downloadPage\"\\s*:\\s*\"([^\"]+)\"").find(reply.body)?.groupValues?.get(1)
                ?: firstUrl(reply.body)
        return if (link.isNullOrEmpty()) Outcome(false, error = "GoFile sent no link.") else Outcome(true, link)
    }

    private fun pixeldrain(file: File, token: String, send: Send): Outcome {
        if (token.isBlank()) return Outcome(false, error = "Pixeldrain needs an API key — set it in Settings.")
        val url = "https://pixeldrain.com/api/file/" + enc(file.name)
        val auth = "Basic " + Base64.getEncoder().encodeToString(":$token".toByteArray())
        val reply = rawPutReply(file, url, auth, send, null)
        if (!reply.ok) return Outcome(false, error = "Pixeldrain answered HTTP ${reply.code}")
        val id = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(reply.body)?.groupValues?.get(1)
        return if (id.isNullOrEmpty()) {
            Outcome(false, error = "Pixeldrain sent no id.")
        } else {
            Outcome(true, "https://pixeldrain.com/u/$id")
        }
    }

    private fun fileditch(file: File, send: Send): Outcome {
        val reply = multipart(file, "https://new.fileditch.com/upload.php", "files[]", emptyMap(), send, emptyList())
        if (!reply.ok) return Outcome(false, error = "FileDitch answered HTTP ${reply.code}")
        val url = Regex("\"url\"\\s*:\\s*\"([^\"]+)\"").find(reply.body)?.groupValues?.get(1) ?: firstUrl(reply.body)
        return if (url.isNullOrEmpty()) Outcome(false, error = "FileDitch sent no link.") else Outcome(true, url)
    }

    private fun multiText(file: File, endpoint: String, send: Send): Outcome {
        val reply = multipart(file, endpoint, "file", emptyMap(), send, emptyList())
        if (!reply.ok) return Outcome(false, error = "HTTP ${reply.code}")
        val url = firstUrl(reply.body)
        return if (url.isNullOrEmpty()) Outcome(false, error = "The host sent no link.") else Outcome(true, url)
    }

    private fun multiJson(file: File, endpoint: String, key: String, send: Send): Outcome {
        val reply = multipart(file, endpoint, "file", emptyMap(), send, emptyList())
        if (!reply.ok) return Outcome(false, error = "HTTP ${reply.code}")
        val url =
            Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"([^\"]+)\"").find(reply.body)?.groupValues?.get(1)
                ?: firstUrl(reply.body)
        return if (url.isNullOrEmpty()) Outcome(false, error = "The host sent no link.") else Outcome(true, url)
    }

    private fun rawPost(file: File, endpoint: String, send: Send): Outcome {
        val reply = rawBody(file, endpoint, "POST", null, send)
        if (!reply.ok) return Outcome(false, error = "HTTP ${reply.code}")
        return Outcome(true, endpoint)
    }

    /** The reply itself, for a host whose body carries the id rather than a link. */
    private fun rawPutReply(file: File, endpoint: String, auth: String?, send: Send, contentType: String?): Reply =
        rawBody(file, endpoint, "PUT", auth, send, contentType)

    private fun rawPut(file: File, endpoint: String, auth: String?, send: Send, contentType: String?): Outcome {
        val reply = rawPutReply(file, endpoint, auth, send, contentType)
        if (!reply.ok) return Outcome(false, error = "HTTP ${reply.code}")
        val url = firstUrl(reply.body)
        return Outcome(true, url.ifEmpty { endpoint })
    }

    /* --------------------------------------------------------------- plumbing */

    private class Reply(
        val code: Int,
        val body: String,
    ) {
        val ok: Boolean get() = code in 200..299
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000
        conn.readTimeout = 60_000
        conn.setRequestProperty("User-Agent", UA)
        return conn.inputStream.use { it.readBytes().decodeToString() }
    }

    private fun readReply(conn: HttpURLConnection): Reply {
        val code = conn.responseCode
        val stream: InputStream? = if (code >= 400) conn.errorStream else conn.inputStream
        val body = stream?.use { it.readBytes().decodeToString() } ?: ""
        return Reply(code, body)
    }

    private fun rawBody(
        file: File,
        endpoint: String,
        method: String,
        auth: String?,
        send: Send,
        contentType: String? = "application/octet-stream",
    ): Reply {
        var url = endpoint
        repeat(3) {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.requestMethod = method
            conn.doOutput = true
            conn.connectTimeout = 30_000
            conn.readTimeout = 180_000
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Accept", "application/json, text/plain, */*")
            if (contentType != null) conn.setRequestProperty("Content-Type", contentType)
            if (auth != null) conn.setRequestProperty("Authorization", auth)
            conn.setFixedLengthStreamingMode(file.length())

            var sent = 0L
            conn.outputStream.use { out ->
                file.inputStream().use { input ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        if (send.cancelled()) throw Stopped()
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        sent += read
                        send.onProgress(sent, file.length())
                    }
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (!location.isNullOrEmpty()) {
                    url = if (location.startsWith("http")) location else URL(URL(url), location).toString()
                    return@repeat
                }
            }
            return readReply(conn)
        }
        return Reply(508, "too many redirects")
    }

    private fun multipart(
        file: File,
        endpoint: String,
        field: String,
        headers: Map<String, String>,
        send: Send,
        extra: List<Pair<String, String>>,
    ): Reply {
        val boundary = "----Uplixa" + System.nanoTime()
        val head =
            buildString {
                extra.forEach { (key, value) ->
                    append("--$boundary\r\n")
                    append("Content-Disposition: form-data; name=\"$key\"\r\n\r\n")
                    append("$value\r\n")
                }
                append("--$boundary\r\n")
                append("Content-Disposition: form-data; name=\"$field\"; filename=\"${file.name}\"\r\n")
                append("Content-Type: ${guessType(file.name)}\r\n\r\n")
            }.toByteArray()
        val tail = "\r\n--$boundary--\r\n".toByteArray()

        val conn = URL(endpoint).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 30_000
        conn.readTimeout = 180_000
        conn.setRequestProperty("User-Agent", UA)
        conn.setRequestProperty("Accept", "application/json, text/plain, */*")
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        headers.forEach { (key, value) -> conn.setRequestProperty(key, value) }
        conn.setFixedLengthStreamingMode(head.size.toLong() + file.length() + tail.size)

        var sent = 0L
        conn.outputStream.use { raw ->
            val out = BufferedOutputStream(raw, 256 * 1024)
            out.write(head)
            file.inputStream().use { input ->
                val buffer = ByteArray(256 * 1024)
                while (true) {
                    if (send.cancelled()) throw Stopped()
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    sent += read
                    send.onProgress(sent, file.length())
                }
            }
            out.write(tail)
            out.flush()
        }
        return readReply(conn)
    }

    private fun guessType(name: String): String =
        when (name.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "zip" -> "application/zip"
            "apk" -> "application/vnd.android.package-archive"
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun firstUrl(body: String): String =
        Regex("https?://[^\\s\"'<>\\\\]+").find(body)?.value.orEmpty()
}

/**
 * Downloads a link to a file, resuming from whatever is already on disk.
 *
 * One connection: the phone app's parts are there because a phone throttles a single stream less
 * than a desktop does, and resume is what matters here — the bytes already written are not fetched
 * again.
 */
object Downloader {
    fun download(
        url: String,
        target: File,
        send: Send,
        cancel: AtomicBoolean,
    ): Outcome {
        return try {
            target.parentFile?.mkdirs()
            var have = if (target.exists()) target.length() else 0L
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 30_000
            conn.readTimeout = 120_000
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Accept", "*/*")
            if (have > 0) conn.setRequestProperty("Range", "bytes=$have-")

            val code = conn.responseCode
            if (code == 416) return Outcome(true, target.absolutePath) // already complete
            if (code !in 200..299) return Outcome(false, error = "HTTP $code")

            if (code == 200 && have > 0) {
                // The host ignored the range: start again rather than corrupt the file.
                have = 0
                target.delete()
            }
            val total = have + conn.contentLengthLong.coerceAtLeast(0)

            conn.inputStream.use { input ->
                RandomAccessFile(target, "rw").use { out ->
                    out.seek(have)
                    val buffer = ByteArray(256 * 1024)
                    var written = have
                    while (true) {
                        if (cancel.get()) throw Stopped()
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        written += read
                        send.onProgress(written, total)
                    }
                }
            }
            Outcome(true, target.absolutePath)
        } catch (_: Stopped) {
            Outcome(false, error = "Cancelled")
        } catch (t: Throwable) {
            Outcome(false, error = t.javaClass.simpleName + (t.message?.let { ": $it" } ?: ""))
        }
    }
}
