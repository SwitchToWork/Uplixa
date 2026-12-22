package com.uplixam3e.net

import android.content.Context
import android.net.Uri
import com.uplixam3e.core.Logs
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * wormhole.app upload.
 *
 * Wormhole is end-to-end encrypted: the file is encrypted on the device before it is uploaded, and
 * the decryption key goes in the link's URL fragment, which is never sent to the server. So this is
 * a multi-step flow, not a plain POST:
 *
 *   room → uploader-online → encrypt (RFC 8188) → torrent metadata → PATCH metadata
 *        → B2 auth → upload encrypted chunks → finish
 *
 * The encryption, bencode and torrent format live in [WormholeCrypto]; this object only does the
 * HTTP and the orchestration.
 */
object Wormhole {
    private const val API = "https://wormhole.app/api"
    private const val UA = "UplixaM3e/1.0"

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
        io: SendIo,
    ): Result {
        var temp: File? = null
        return try {
            // ---- 1. room keys ------------------------------------------------
            val master = WormholeCrypto.random(16)
            val salt = WormholeCrypto.random(16)
            val reader = WormholeCrypto.authToken(master, salt)

            val roomRequest =
                JSONObject()
                    .put("readerToken", WormholeCrypto.b64(reader))
                    .put("salt", WormholeCrypto.b64(salt))
            val room = JSONObject(send("POST", "$API/room", roomRequest.toString(), null))
            val roomId = room.optString("id", "")
            val writer = room.optString("writerToken", "")
            if (roomId.isEmpty() || writer.isEmpty()) {
                return Result(false, error = "Wormhole: room creation returned no id")
            }
            val auth = "Bearer sync-v1 $writer"
            Logs.add("wormhole", "room $roomId")

            // best effort: tell the room the uploader is live
            runCatching { send("PATCH", "$API/room/$roomId/uploader-online", null, auth) }

            // ---- 2. encrypt the file to a temp file --------------------------
            temp = File.createTempFile("wormhole", ".enc", context.cacheDir)
            val plainTotal = if (size > 0) size else 1L
            val encryptedLength: Long
            val input =
                context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("cannot open the selected file")
            FileOutputStream(temp).use { fileOut ->
                val encOut = BufferedOutputStream(fileOut, 128 * 1024)
                input.use { raw ->
                    WormholeCrypto.encryptStream(
                        BufferedInputStream(raw, 128 * 1024),
                        encOut,
                        master,
                        WormholeCrypto.RECORD_SIZE,
                    ) { done ->
                        if (io.cancelled()) throw SendCancelled()
                        io.onProgress((plainTotal * 0.40 * done / plainTotal).toLong(), plainTotal)
                    }
                }
                encOut.flush()
            }
            encryptedLength = temp.length()
            if (io.cancelled()) throw SendCancelled()
            Logs.add("wormhole", "encrypted $encryptedLength bytes")

            // ---- 3. torrent metadata ----------------------------------------
            val pieceLength = WormholeCrypto.pieceLength(encryptedLength)
            val pieces = WormholeCrypto.pieceHashes(temp, pieceLength)
            val nonceHex = WormholeCrypto.hex(WormholeCrypto.random(16))
            val info = WormholeCrypto.torrentInfo(name, encryptedLength, pieceLength, pieces, nonceHex)
            val torrent = WormholeCrypto.torrent(info)
            val infoHash = WormholeCrypto.hex(WormholeCrypto.sha1(info))
            val encryptedTorrent =
                WormholeCrypto.encryptMeta(WormholeCrypto.metaKey(master, salt), torrent)

            val metadata =
                JSONObject()
                    .put("infoHash", infoHash)
                    .put("encryptedTorrentFile", WormholeCrypto.b64(encryptedTorrent))
                    .put("multiFile", false)
                    .put("sizeMb", WormholeCrypto.roundSizeMb(encryptedLength))
            send("PATCH", "$API/room/$roomId", metadata.toString(), auth)
            Logs.add("wormhole", "metadata $infoHash")

            // ---- 4. B2 upload slot ------------------------------------------
            val tokens = JSONArray(send("POST", "$API/room/$roomId/b2/auth-upload", "{\"numTokens\":1}", auth))
            if (tokens.length() == 0) return Result(false, error = "Wormhole: no upload slot")
            val slot = tokens.getJSONObject(0)
            val uploadUrl = slot.optString("uploadUrl", "")
            val uploadAuth = slot.optString("authorizationToken", "")
            if (uploadUrl.isEmpty()) return Result(false, error = "Wormhole: no upload URL")

            // ---- 5. push the encrypted chunks -------------------------------
            val chunks = ((encryptedLength + pieceLength - 1) / pieceLength).toInt()
            FileInputStream(temp).use { fileIn ->
                for (index in 0 until chunks) {
                    if (io.cancelled()) throw SendCancelled()
                    val length = minOf(pieceLength.toLong(), encryptedLength - index.toLong() * pieceLength).toInt()
                    val buffer = ByteArray(length)
                    var offset = 0
                    while (offset < length) {
                        val n = fileIn.read(buffer, offset, length - offset)
                        if (n < 0) break
                        offset += n
                    }
                    putChunk(uploadUrl, uploadAuth, roomId, index, buffer)
                    val done = minOf(encryptedLength, (index + 1).toLong() * pieceLength)
                    io.onProgress((plainTotal * (0.40 + 0.60 * done / encryptedLength.toDouble())).toLong(), plainTotal)
                }
            }

            // ---- 6. finish --------------------------------------------------
            runCatching { send("POST", "$API/room/$roomId/b2/finish-upload", "{\"success\":true}", auth) }

            val link = "https://wormhole.app/$roomId#" + WormholeCrypto.b64url(master)
            Logs.add("wormhole", "OK $link")
            Result(true, link)
        } catch (cancelled: SendCancelled) {
            Logs.add("wormhole", "cancelled")
            Result(false, error = "Cancelled")
        } catch (t: Throwable) {
            val message = t.javaClass.simpleName + (t.message?.let { ": $it" } ?: "")
            Logs.add("wormhole", "FAILED $message")
            Result(false, error = "Wormhole: $message")
        } finally {
            runCatching { temp?.delete() }
        }
    }

    /* ------------------------------------------------------------------- http */

    private fun send(
        method: String,
        url: String,
        body: String?,
        auth: String?,
    ): String {
        val headers =
            buildMap {
                put("User-Agent", UA)
                put("Accept", "application/json")
                if (auth != null) put("Authorization", auth)
                if (body != null) {
                    put("Origin", "https://wormhole.app")
                    put("Referer", "https://wormhole.app/")
                }
            }
        val reply =
            if (body != null) {
                Http.sendJson(url, method, body, headers)
            } else {
                val conn = Http.open(url, method, headers)
                try {
                    Resp(conn.responseCode, Http.read(conn))
                } finally {
                    conn.disconnect()
                }
            }
        Logs.add("wormhole", "$method ${url.replace(API, "")} -> ${reply.code}")
        if (!reply.ok) throw IllegalStateException("HTTP ${reply.code} on $method ${url.replace(API, "")}")
        return reply.body
    }

    private fun putChunk(
        uploadUrl: String,
        auth: String,
        roomId: String,
        index: Int,
        data: ByteArray,
    ) {
        val conn =
            Http.open(
                uploadUrl,
                "POST",
                mapOf(
                    "Authorization" to auth,
                    "X-Bz-File-Name" to "$roomId/$index",
                    "X-Bz-Content-Sha1" to WormholeCrypto.hex(WormholeCrypto.sha1(data)),
                    "Content-Type" to "application/octet-stream",
                    "User-Agent" to UA,
                ),
            )
        try {
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(data.size)
            conn.outputStream.use { it.write(data) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val error = Http.read(conn)
                Logs.add("wormhole", "chunk $index -> $code ${Logs.snippet(error)}")
                throw IllegalStateException("chunk $index failed (HTTP $code)")
            }
            Http.read(conn)
        } finally {
            conn.disconnect()
        }
    }
}
