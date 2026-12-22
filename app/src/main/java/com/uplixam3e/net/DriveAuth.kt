package com.uplixam3e.net

import com.uplixam3e.core.Logs
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * A one-shot HTTP listener on 127.0.0.1 that catches Google's OAuth redirect and pulls the
 * authorization code out of the query string. It answers with a small "you can close this tab"
 * page and shuts down.
 *
 * The port is fixed rather than chosen: a Desktop-app OAuth client accepts any loopback port, but a
 * Web-application client only accepts the exact URI that was registered, so the URI has to be
 * predictable before the browser opens.
 */
class DriveAuth {
    private var server: ServerSocket? = null
    private val code = java.util.concurrent.atomic.AtomicReference("")
    private val error = java.util.concurrent.atomic.AtomicReference("")
    private val done = CountDownLatch(1)

    /** Binds a loopback port and returns the redirect URI to register with Google. */
    fun start(): String {
        var last: Exception? = null
        for (port in PORTS) {
            try {
                val socket = ServerSocket(port, 1, InetAddress.getByName("127.0.0.1"))
                server = socket
                Thread({ serve(socket) }, "uplixa-driveauth").apply { isDaemon = true }.start()
                Logs.add("drive", "loopback on $port")
                return "http://127.0.0.1:$port"
            } catch (e: Exception) {
                last = e
            }
        }
        throw last ?: IllegalStateException("no free loopback port")
    }

    private fun serve(socket: ServerSocket) {
        try {
            val client: Socket = socket.accept()
            client.soTimeout = 15_000
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
            val line = reader.readLine()
            if (line != null) {
                val first = line.indexOf(' ')
                val second = if (first < 0) -1 else line.indexOf(' ', first + 1)
                if (first > 0 && second > first) {
                    val target = line.substring(first + 1, second)
                    val query = target.indexOf('?')
                    if (query >= 0) parse(target.substring(query + 1))
                }
            }
            val ok = code.get().isNotEmpty()
            val message =
                if (ok) {
                    "Signed in. Close this tab and go back to Uplixa."
                } else {
                    "Sign-in failed. Go back to Uplixa and try again."
                }
            val html =
                "<html><body style=\"font-family:sans-serif;text-align:center;padding:40px\">" +
                    "<h3>Uplixa M3e</h3><p>" + message + "</p></body></html>"
            val bytes = html.toByteArray(Charsets.UTF_8)
            val out: OutputStream = client.getOutputStream()
            out.write(
                (
                    "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " +
                        bytes.size + "\r\nConnection: close\r\n\r\n"
                ).toByteArray(Charsets.UTF_8),
            )
            out.write(bytes)
            out.flush()
            out.close()
            client.close()
        } catch (t: Throwable) {
            error.set("loopback: " + t.javaClass.simpleName)
        } finally {
            done.countDown()
            runCatching { socket.close() }
        }
    }

    private fun parse(query: String) {
        query.split('&').forEach { pair ->
            val equals = pair.indexOf('=')
            if (equals < 0) return@forEach
            val key = pair.substring(0, equals)
            val value =
                runCatching { URLDecoder.decode(pair.substring(equals + 1), "UTF-8") }
                    .getOrDefault(pair.substring(equals + 1))
            when (key) {
                "code" -> code.set(value)
                "error" -> error.set(value)
            }
        }
    }

    /** Waits for the redirect and returns the authorization code, or "" on failure. */
    fun await(timeoutMs: Long): String {
        runCatching { done.await(timeoutMs, TimeUnit.MILLISECONDS) }
        return code.get()
    }

    fun error(): String = error.get()

    fun stop() {
        runCatching { server?.close() }
        done.countDown()
    }

    companion object {
        /** The redirect URI shown to the user, so a Desktop-app client can be registered against it. */
        const val PRIMARY_PORT = 51789
        private val PORTS = intArrayOf(PRIMARY_PORT, 51790, 51791, 51792)
    }
}
