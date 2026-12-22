package com.uplixam3e.net

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.uplixam3e.core.Logs
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Google Drive upload, without any Google SDK.
 *
 * Sign-in is OAuth 2.0 with PKCE over a loopback redirect. Google no longer allows custom-scheme or
 * loopback redirects on *Android* OAuth clients — they require the Play Services SDK — but a
 * *Desktop app* client still allows the loopback flow, and that restriction is on the client type,
 * not on the device. So the user creates a Desktop-app OAuth client, pastes its id (and secret, if
 * Google issued one) into Settings, and the app listens on 127.0.0.1 for the redirect.
 *
 * Scope is drive.file: the app can only touch files it created, which keeps it out of Google's
 * restricted-scope review.
 */
object Drive {
    private const val AUTH = "https://accounts.google.com/o/oauth2/v2/auth"
    private const val TOKEN = "https://oauth2.googleapis.com/token"
    private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"
    private const val USERINFO = "https://www.googleapis.com/oauth2/v3/userinfo"
    private const val SCOPE = "https://www.googleapis.com/auth/drive.file"
    private const val SCOPE_EMAIL = "https://www.googleapis.com/auth/userinfo.email"

    data class Result(
        val ok: Boolean,
        val url: String = "",
        val error: String = "",
    )

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences("uplixa_drive", Context.MODE_PRIVATE)

    /* ----------------------------------------------------------------- config */

    fun clientId(context: Context): String = prefs(context).getString("client_id", "") ?: ""

    fun clientSecret(context: Context): String = prefs(context).getString("client_secret", "") ?: ""

    fun saveClient(
        context: Context,
        id: String,
        secret: String,
    ) {
        prefs(context).edit()
            .putString("client_id", id.trim())
            .putString("client_secret", secret.trim())
            .apply()
    }

    fun connected(context: Context): Boolean =
        accessToken(context).isNotEmpty() || refreshToken(context).isNotEmpty()

    fun account(context: Context): String = prefs(context).getString("account", "") ?: ""

    fun signOut(context: Context) {
        prefs(context).edit().remove("access").remove("refresh").remove("expires").remove("account").apply()
    }

    fun accessToken(context: Context): String = prefs(context).getString("access", "") ?: ""

    fun refreshToken(context: Context): String = prefs(context).getString("refresh", "") ?: ""

    private fun expiresAt(context: Context): Long = prefs(context).getLong("expires", 0L)

    private fun saveTokens(
        context: Context,
        access: String?,
        refresh: String?,
        expiresInSeconds: Long,
    ) {
        val editor = prefs(context).edit()
        if (!access.isNullOrEmpty()) editor.putString("access", access)
        if (!refresh.isNullOrEmpty()) editor.putString("refresh", refresh)
        editor.putLong("expires", System.currentTimeMillis() + maxOf(0L, expiresInSeconds - 60) * 1000L)
        editor.apply()
    }

    /* ------------------------------------------------------------------- PKCE */

    fun newVerifier(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val random = SecureRandom()
        return buildString {
            repeat(64) { append(chars[random.nextInt(chars.length)]) }
        }
    }

    fun challenge(verifier: String): String =
        runCatching {
            val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.UTF_8))
            android.util.Base64.encodeToString(
                digest,
                android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING,
            )
        }.getOrDefault("")

    fun authUrl(
        clientId: String,
        redirectUri: String,
        challenge: String,
        state: String,
    ): String =
        AUTH +
            "?client_id=" + enc(clientId) +
            "&redirect_uri=" + enc(redirectUri) +
            "&response_type=code" +
            "&scope=" + enc("$SCOPE $SCOPE_EMAIL") +
            "&code_challenge=" + enc(challenge) +
            "&code_challenge_method=S256" +
            "&access_type=offline" +
            "&prompt=consent" +
            "&state=" + enc(state)

    /* ------------------------------------------------------------------ token */

    /** Exchanges the authorization code for tokens. Returns "" on success, the error otherwise. */
    fun exchangeCode(
        context: Context,
        clientId: String,
        secret: String,
        code: String,
        verifier: String,
        redirectUri: String,
    ): String =
        try {
            var body =
                "code=" + enc(code) +
                    "&client_id=" + enc(clientId) +
                    "&redirect_uri=" + enc(redirectUri) +
                    "&grant_type=authorization_code" +
                    "&code_verifier=" + enc(verifier)
            if (secret.isNotEmpty()) body += "&client_secret=" + enc(secret)
            val json = postForm(TOKEN, body)
            val access = json.optString("access_token", "")
            if (access.isEmpty()) {
                val error = json.optString("error", "token exchange failed") + " " + json.optString("error_description", "")
                Logs.add("drive", "token error: $error")
                error.trim()
            } else {
                saveTokens(context, access, json.optString("refresh_token", ""), json.optLong("expires_in", 3600))
                val who = email(access)
                if (who.isNotEmpty()) prefs(context).edit().putString("account", who).apply()
                Logs.add("drive", "signed in as $who")
                ""
            }
        } catch (t: Throwable) {
            t.javaClass.simpleName + (t.message?.let { ": $it" } ?: "")
        }

    /** A valid access token, refreshed if it has expired. */
    fun ensureAccess(context: Context): String {
        val current = accessToken(context)
        if (current.isNotEmpty() && System.currentTimeMillis() < expiresAt(context)) return current
        val refresh = refreshToken(context)
        if (refresh.isEmpty()) return current
        return try {
            var body = "client_id=" + enc(clientId(context)) + "&refresh_token=" + enc(refresh) + "&grant_type=refresh_token"
            val secret = clientSecret(context)
            if (secret.isNotEmpty()) body += "&client_secret=" + enc(secret)
            val json = postForm(TOKEN, body)
            val access = json.optString("access_token", "")
            if (access.isNotEmpty()) {
                saveTokens(context, access, null, json.optLong("expires_in", 3600))
                access
            } else {
                Logs.add("drive", "refresh failed: " + json.optString("error", ""))
                current
            }
        } catch (t: Throwable) {
            Logs.add("drive", "refresh exception ${t.javaClass.simpleName}")
            current
        }
    }

    private fun email(access: String): String =
        runCatching {
            val reply = Http.get(USERINFO, mapOf("Authorization" to "Bearer $access"))
            JSONObject(reply.body).optString("email", "")
        }.getOrDefault("")

    /* ----------------------------------------------------------------- upload */

    fun upload(
        context: Context,
        uri: Uri,
        name: String,
        size: Long,
        mime: String,
        io: SendIo,
    ): Result {
        return try {
            val token = ensureAccess(context)
            if (token.isEmpty()) return Result(false, error = "Google Drive: not signed in")

            val boundary = "----UplixaDrive" + System.nanoTime()
            val metadata = JSONObject().put("name", name)
            if (mime.isNotEmpty()) metadata.put("mimeType", mime)

            val head =
                buildString {
                    append("--").append(boundary).append("\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(metadata.toString()).append("\r\n")
                    append("--").append(boundary).append("\r\n")
                    append("Content-Type: ").append(mime.ifEmpty { "application/octet-stream" }).append("\r\n\r\n")
                }.toByteArray(Charsets.UTF_8)
            val tail = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)

            val conn = Http.open(UPLOAD, "POST", mapOf("Authorization" to "Bearer $token"))
            try {
                conn.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
                conn.doOutput = true
                val total = if (size > 0) head.size.toLong() + size + tail.size else -1L
                if (size > 0) conn.setFixedLengthStreamingMode(total) else conn.setChunkedStreamingMode(64 * 1024)
                conn.outputStream.use { raw ->
                    val out = BufferedOutputStream(raw, 256 * 1024)
                    out.write(head)
                    val input =
                        context.contentResolver.openInputStream(uri)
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
                    out.write(tail)
                    out.flush()
                }
                val code = conn.responseCode
                val body = Http.read(conn)
                Logs.add("drive", "upload -> $code ${Logs.snippet(body)}")
                if (code !in 200..299) {
                    Result(false, error = "Google Drive: HTTP $code ${Logs.snippet(body)}")
                } else {
                    val id = JSONObject(body).optString("id", "")
                    if (id.isEmpty()) {
                        Result(false, error = "Google Drive: reply had no file id")
                    } else {
                        Result(true, "https://drive.google.com/file/d/$id/view")
                    }
                }
            } finally {
                conn.disconnect()
            }
        } catch (cancelled: SendCancelled) {
            Result(false, error = "Cancelled")
        } catch (t: Throwable) {
            Result(false, error = "Google Drive: " + t.javaClass.simpleName + (t.message?.let { ": $it" } ?: ""))
        }
    }

    /* ---------------------------------------------------------------- helpers */

    private fun postForm(
        url: String,
        body: String,
    ): JSONObject {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val conn = Http.open(url, "POST", mapOf("Content-Type" to "application/x-www-form-urlencoded"))
        return try {
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { it.write(bytes) }
            JSONObject(Http.read(conn))
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(value: String?): String = URLEncoder.encode(value ?: "", "UTF-8")

}
