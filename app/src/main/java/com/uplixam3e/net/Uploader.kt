package com.uplixam3e.net

import android.content.Context
import android.net.Uri
import com.uplixam3e.core.Errors
import com.uplixam3e.core.Logs
import org.json.JSONArray
import org.json.JSONObject

/**
 * Streams one file to one host and returns a shareable link.
 *
 * Every attempt is written to [Logs]: which host, which endpoint, the HTTP status and a snippet of
 * the reply, so a failure is explainable from inside the app.
 */
object Uploader {
    data class Result(
        val ok: Boolean,
        val url: String = "",
        val error: String = "",
    )

    fun upload(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        host: Host,
        token: String,
        server: String,
        io: SendIo,
    ): Result {
        Logs.add("upload", "start ${host.name} (${host.id}) file=\"$name\" size=$size mime=$mime")
        val result =
            try {
                when (host.mode) {
                    HostMode.GOFILE -> gofile(context, uri, name, size, mime, token, io)
                    HostMode.PIXELDRAIN -> pixeldrain(context, uri, name, size, mime, token, io)
                    HostMode.BUZZ -> buzzheavier(context, uri, name, size, mime, io)
                    HostMode.FILEDITCH -> fileditch(context, uri, name, size, mime, io)
                    HostMode.SENDCM -> sendcm(context, uri, name, size, mime, token, io)
                    HostMode.MULTI_TEXT -> multiText(context, uri, name, size, mime, host, io)
                    HostMode.MULTI_JSON -> multiJson(context, uri, name, size, mime, host, io)
                    HostMode.RAW_PUT -> rawPut(context, uri, name, size, mime, host.url, io)
                    HostMode.RAW_POST -> rawPost(context, uri, name, size, mime, host.url, io)
                    HostMode.CUSTOM -> custom(context, uri, name, size, mime, server, io)
                    HostMode.WORMHOLE -> wormhole(context, uri, name, size, mime, io)
                    HostMode.GDRIVE ->
                        Result(
                            false,
                            error = "Google Drive: open Uplixa and tap Save to Drive to choose a folder.",
                        )
                }
            } catch (cancelled: SendCancelled) {
                Logs.add("upload", "cancelled ${host.name}")
                Result(false, error = "Cancelled")
            } catch (t: Throwable) {
                // Throwable, not Exception: an Error must become a failed upload, never a crash.
                val message = t.javaClass.simpleName + (t.message?.let { ": $it" } ?: "")
                Logs.add("upload", "EXCEPTION ${host.name} $message")
                Result(false, error = message)
            }
        Logs.add(
            "upload",
            (if (result.ok) "OK " else "FAILED ") + host.name + " -> " +
                (if (result.ok) result.url else result.error),
        )
        return result
    }

    /* ------------------------------------------------------------------ GoFile */

    private fun gofile(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        token: String,
        io: SendIo,
    ): Result {
        var server = ""
        runCatching {
            val reply = Http.get("https://api.gofile.io/servers")
            Logs.add("gofile", "servers ${reply.code} ${Logs.snippet(reply.body)}")
            val servers = JSONObject(reply.body).optJSONObject("data")?.optJSONArray("servers")
            if (servers != null && servers.length() > 0) server = servers.getJSONObject(0).optString("name", "")
        }.onFailure { Logs.add("gofile", "servers lookup failed: ${it.message}") }

        val fields = if (token.isNotBlank()) listOf("token" to token) else emptyList()
        val headers = if (token.isNotBlank()) mapOf("Authorization" to "Bearer $token") else emptyMap()
        val endpoints =
            listOf(
                "https://upload.gofile.io/uploadfile",
                "https://${server.ifEmpty { "store1" }}.gofile.io/contents/uploadfile",
                "https://${server.ifEmpty { "store1" }}.gofile.io/uploadFile",
            )
        var last = "no endpoint answered"
        for (endpoint in endpoints) {
            if (io.cancelled()) throw SendCancelled()
            val reply = Http.multipart(context.contentResolver, uri, endpoint, "file", name, mime, size, fields, headers, io)
            Logs.add("gofile", "POST $endpoint -> ${reply.code} ${Logs.snippet(reply.body)}")
            if (reply.ok) {
                // The file is on GoFile's side now. Never POST it again — a second POST creates a
                // second copy and a second link.
                val page = gofileLink(reply.body)
                return if (page.isNotEmpty()) {
                    Result(true, page)
                } else {
                    Result(false, error = "GoFile accepted the file but sent no link back. Try again.")
                }
            }
            last = Errors.http("GoFile", reply.code, reply.body)
        }
        return Result(false, error = "GoFile: $last")
    }

    /** Pull a GoFile link out of an upload reply (the shape varies). */
    private fun gofileLink(body: String): String {
        runCatching {
            val data = JSONObject(body).optJSONObject("data") ?: return@runCatching
            val page = data.optString("downloadPage", "")
            if (page.isNotEmpty()) return page
            val direct = data.optString("directLink", "")
            if (direct.isNotEmpty()) return direct
        }
        return Http.firstUrl(body)
    }

    /* -------------------------------------------------------------- Pixeldrain */

    private fun pixeldrain(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        token: String,
        io: SendIo,
    ): Result {
        val url = "https://pixeldrain.com/api/file/" + Http.encodePath(name)
        val reply =
            Http.rawBody(
                resolver = context.contentResolver,
                uri = uri,
                endpoint = url,
                method = "PUT",
                size = size,
                mime = mime,
                basicKey = token,
                io = io,
            )
        Logs.add("pixeldrain", "PUT ${reply.code} ${Logs.snippet(reply.body)}")
        if (reply.ok) {
            val id = Http.jsonOrNull(reply.body)?.optString("id", "") ?: ""
            return if (id.isNotEmpty()) {
                Result(true, "https://pixeldrain.com/u/$id")
            } else {
                Result(false, error = "Pixeldrain: reply had no id")
            }
        }
        val hint =
            if (reply.code == 401 || reply.code == 403) {
                "Pixeldrain rejected the key (HTTP ${reply.code}). Check the API key in Settings."
            } else {
                Errors.http("Pixeldrain", reply.code, reply.body)
            }
        return Result(false, error = hint)
    }

    /* ----------------------------------------------------------- Buzzheavier */

    private fun buzzheavier(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        io: SendIo,
    ): Result {
        val url = "https://w.buzzheavier.com/" + Http.encodePath(name)
        val reply =
            Http.rawBody(context.contentResolver, uri, url, "PUT", size, mime, io = io)
        Logs.add("buzzheavier", "PUT $url -> ${reply.code} ${Logs.snippet(reply.body)}")
        if (reply.code == 411 || reply.code == 413) {
            return Result(false, error = "Buzzheavier: HTTP ${reply.code} (it wants an exact Content-Length)")
        }
        if (!reply.ok) return Result(false, error = "Buzzheavier: HTTP ${reply.code} ${Logs.snippet(reply.body)}")

        var id = Http.jsonOrNull(reply.body)?.optString("id", "") ?: ""
        if (id.isEmpty()) id = scanId(reply.body)
        if (id.isEmpty()) {
            val link = Http.firstUrl(reply.body)
            return if (link.isNotEmpty()) Result(true, link) else Result(false, error = "Buzzheavier: reply had no id")
        }
        return if (id.startsWith("http")) Result(true, id) else Result(true, "https://buzzheavier.com/$id")
    }

    /** Pull the value of "id" out of a reply even when it is not clean JSON. */
    private fun scanId(body: String?): String {
        val text = body ?: return ""
        val key = text.indexOf("\"id\"")
        if (key < 0) return ""
        val first = text.indexOf('"', key + 4)
        if (first < 0) return ""
        val second = text.indexOf('"', first + 1)
        if (second <= first) return ""
        val value = text.substring(first + 1, second).trim()
        return if (value.startsWith("{") || value.startsWith("[")) "" else value
    }

    /* -------------------------------------------------------------- FileDitch */

    private fun fileditch(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        io: SendIo,
    ): Result {
        val url = "https://new.fileditch.com/upload.php?filename=" + Http.encodePath(name)
        val reply = Http.rawBody(context.contentResolver, uri, url, "POST", size, mime, io = io)
        Logs.add("fileditch", "POST $url -> ${reply.code} ${Logs.snippet(reply.body)}")
        if (reply.code == 411 || reply.code == 413) {
            return Result(false, error = "FileDitch: HTTP ${reply.code} (it wants an exact Content-Length)")
        }
        if (!reply.ok) return Result(false, error = "FileDitch: HTTP ${reply.code} ${Logs.snippet(reply.body)}")
        var link = Http.jsonOrNull(reply.body)?.optString("url", "") ?: ""
        if (link.isEmpty()) link = Http.firstUrl(reply.body)
        return if (link.isNotEmpty()) {
            Result(true, link)
        } else {
            Result(false, error = "FileDitch: reply had no url (${Logs.snippet(reply.body)})")
        }
    }

    /* ----------------------------------------------------------------- send.cm */

    private fun sendcm(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        token: String,
        io: SendIo,
    ): Result {
        val hasKey = token.isNotBlank()
        var server = "https://send.cm/api/upload/server"
        if (hasKey) server += "?key=" + Http.encodePath(token)
        val reply = Http.get(server)
        Logs.add("sendcm", "server -> ${reply.code} ${Logs.snippet(reply.body)}")
        val json = Http.jsonOrNull(reply.body)
        val uploadUrl = json?.optString("result", "") ?: ""
        val session = json?.optString("sess_id", "") ?: ""
        if (uploadUrl.isEmpty()) {
            return Result(
                false,
                error =
                    if (hasKey) {
                        "send.cm: the API key was rejected — check it in Settings"
                    } else {
                        "send.cm needs a free API key — add it in Settings → Uploads"
                    },
            )
        }
        val reply2 =
            Http.multipart(
                context.contentResolver,
                uri,
                uploadUrl,
                "file",
                name,
                mime,
                size,
                extraFields = if (session.isNotEmpty()) listOf("sess_id" to session) else emptyList(),
                io = io,
            )
        Logs.add("sendcm", "POST $uploadUrl -> ${reply2.code} ${Logs.snippet(reply2.body)}")
        if (!reply2.ok) return Result(false, error = "send.cm: HTTP ${reply2.code} ${Logs.snippet(reply2.body)}")
        var code = ""
        runCatching {
            val array = JSONArray(reply2.body)
            if (array.length() > 0) code = array.getJSONObject(0).optString("file_code", "")
        }
        if (code.isEmpty()) {
            val link = Http.firstUrl(reply2.body)
            return if (link.isNotEmpty()) Result(true, link) else Result(false, error = "send.cm: reply had no file code")
        }
        return Result(true, "https://send.cm/$code")
    }

    /* ------------------------------------------------------- generic multipart */

    private fun multiText(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        host: Host,
        io: SendIo,
    ): Result {
        val reply =
            Http.multipart(context.contentResolver, uri, host.url, host.field, name, mime, size, io = io)
        Logs.add(host.id, "POST ${host.url} -> ${reply.code} ${Logs.snippet(reply.body)}")
        if (!reply.ok) return Result(false, error = "${host.name}: HTTP ${reply.code} ${Logs.snippet(reply.body)}")
        val link = Http.firstUrl(reply.body)
        if (link.isEmpty()) return Result(false, error = "${host.name}: reply had no link (${Logs.snippet(reply.body)})")
        return Result(true, fixUrl(host.id, link))
    }

    private fun multiJson(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        host: Host,
        io: SendIo,
    ): Result {
        val reply =
            Http.multipart(context.contentResolver, uri, host.url, host.field, name, mime, size, io = io)
        Logs.add(host.id, "POST ${host.url} -> ${reply.code} ${Logs.snippet(reply.body)}")
        if (!reply.ok) return Result(false, error = "${host.name}: HTTP ${reply.code} ${Logs.snippet(reply.body)}")
        var link = ""
        runCatching {
            link = jsonPath(JSONObject(reply.body), host.jsonKey)
        }
        if (link.isEmpty()) link = Http.firstUrl(reply.body)
        if (link.isEmpty()) return Result(false, error = "${host.name}: reply had no link (${Logs.snippet(reply.body)})")
        return Result(true, fixUrl(host.id, link))
    }

    private fun rawPut(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        base: String,
        io: SendIo,
    ): Result {
        val url = base + Http.encodePath(name)
        val reply = Http.rawBody(context.contentResolver, uri, url, "PUT", size, mime, io = io)
        Logs.add("put", "PUT $url -> ${reply.code} ${Logs.snippet(reply.body)}")
        if (!reply.ok) return Result(false, error = "HTTP ${reply.code} ${Logs.snippet(reply.body)}")
        val link = Http.firstUrl(reply.body)
        return if (link.isNotEmpty()) Result(true, link) else Result(true, url)
    }

    private fun rawPost(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        base: String,
        io: SendIo,
    ): Result {
        val url = base + Http.encodePath(name)
        val reply = Http.rawBody(context.contentResolver, uri, url, "POST", size, mime, io = io)
        Logs.add("post", "POST $url -> ${reply.code} ${Logs.snippet(reply.body)}")
        if (!reply.ok) return Result(false, error = "HTTP ${reply.code} ${Logs.snippet(reply.body)}")
        val link = Http.firstUrl(reply.body)
        // Some hosts return no body; the URL is then the link.
        return Result(true, link.ifEmpty { url })
    }

    private fun custom(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        serverUrl: String,
        io: SendIo,
    ): Result {
        if (serverUrl.isBlank()) return Result(false, error = "Set your server URL in Settings → Uploads first.")
        val endpoint = if (serverUrl.trim().startsWith("http")) serverUrl.trim() else "https://${serverUrl.trim()}"
        val reply = Http.multipart(context.contentResolver, uri, endpoint, "file", name, mime, size, io = io)
        Logs.add("custom", "POST $endpoint -> ${reply.code} ${Logs.snippet(reply.body)}")
        if (reply.ok) {
            val link = Http.firstUrl(reply.body)
            return if (link.isNotEmpty()) {
                Result(true, link)
            } else {
                Result(false, error = "Server replied but no link was found: ${Logs.snippet(reply.body)}")
            }
        }
        return Result(false, error = "Server: HTTP ${reply.code} ${Logs.snippet(reply.body)}")
    }

    /**
     * Saves a file into a document the user picked in Android's own file picker — the Drive folder
     * they chose, or any other provider that offers "Save to".
     *
     * This is the Drive path: the Drive app does the writing, through the URI the user granted, so
     * Uplixa never holds a Google token and never talks to Google's API. There is no account to
     * authorise, no client id to register, and nothing that can put an account at risk.
     */
    fun saveToDocument(
        context: Context,
        source: Uri,
        destination: Uri,
        io: SendIo,
    ): Result {
        Logs.add("drive", "save into $destination")
        return try {
            val out =
                context.contentResolver.openOutputStream(destination)
                    ?: return Result(false, error = "Google Drive: the picker returned no writable file")
            out.use { sink ->
                val buffered = java.io.BufferedOutputStream(sink, 256 * 1024)
                val input =
                    context.contentResolver.openInputStream(source)
                        ?: throw IllegalStateException("cannot open the selected file")
                input.use { stream ->
                    val buffer = ByteArray(256 * 1024)
                    var sent = 0L
                    while (true) {
                        if (io.cancelled()) throw SendCancelled()
                        val read = stream.read(buffer)
                        if (read < 0) break
                        buffered.write(buffer, 0, read)
                        sent += read
                        io.onProgress(sent, sent)
                    }
                }
                buffered.flush()
            }
            Logs.add("drive", "saved $destination")
            Result(true, destination.toString())
        } catch (cancelled: SendCancelled) {
            Result(false, error = "Cancelled")
        } catch (t: Throwable) {
            val message = t.javaClass.simpleName + (t.message?.let { ": $it" } ?: "")
            Logs.add("drive", "FAILED $message")
            Result(false, error = "Google Drive: $message")
        }
    }

    /* -------------------------------------------------------- encrypted hosts */

    private fun wormhole(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        io: SendIo,
    ): Result {
        val result = Wormhole.upload(context, uri, name, size, io)
        return Result(result.ok, result.url, result.error)
    }

    /* ---------------------------------------------------------------- helpers */

    private fun fixUrl(
        id: String,
        url: String,
    ): String = url

    /** Read a dotted path like "files.0.url" out of a JSON object. */
    private fun jsonPath(
        root: JSONObject,
        path: String?,
    ): String {
        if (path.isNullOrEmpty()) return ""
        var current: Any? = root
        var start = 0
        while (start <= path.length) {
            val dot = path.indexOf('.', start)
            val key = if (dot < 0) path.substring(start) else path.substring(start, dot)
            current =
                when (current) {
                    is JSONObject -> current.opt(key)
                    is JSONArray -> current.opt(key.toIntOrNull() ?: return "")
                    else -> return ""
                }
            if (current == null) return ""
            if (dot < 0) break
            start = dot + 1
        }
        return when (current) {
            is String -> current
            null -> ""
            else -> current.toString()
        }
    }
}
