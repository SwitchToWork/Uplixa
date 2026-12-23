package com.uplixam3e.net

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpATTRS
import com.uplixam3e.core.Logs
import java.io.File
import java.util.Properties
import java.util.Vector

/** A file on the build server, as the app needs to see it. */
data class RemoteFile(
    val name: String,
    val path: String,
    val size: Long,
    val modified: Long,
    val directory: Boolean,
)

/**
 * A Linux build server over SSH, which is how a ROM is built.
 *
 * The workflow this serves is the one every ROM builder has: `brunch <codename>`, wait, and the zip
 * lands in `out/target/product/<codename>/`. Nobody wants to sit at a terminal to move it, so the app
 * connects over SFTP, watches that folder, and when a zip stops growing it pulls it and sends it on
 * to the host you picked.
 *
 * Host keys are accepted on first use rather than verified: a build server is usually reached on a
 * port it was given, and a pin that changes when the box is rebuilt would lock the app out of its own
 * feature. That is a real trade-off and it is stated on the screen.
 */
class SshServer(
    private val host: String,
    private val port: Int,
    private val user: String,
    private val password: String,
) {
    private var session: Session? = null
    private var channel: ChannelSftp? = null

    val connected: Boolean get() = session?.isConnected == true && channel?.isConnected == true

    /**
     * Connects, or explains why not.
     *
     * A user name is not asked for: a build server is usually handed over as an address and a
     * password, and which account that password belongs to is the server's business. [defaultUser]
     * is what the caller falls back to when it has none.
     */
    fun connect(): String? {
        if (host.isBlank()) return "Set the server's address first."
        if (password.isEmpty()) return "Set the password first."
        return try {
            val jsch = JSch()
            val created = jsch.getSession(user, host, port)
            created.setPassword(password)
            val config =
                Properties().apply {
                    put("StrictHostKeyChecking", "no")
                    put("PreferredAuthentications", "password,keyboard-interactive")
                    put("ServerAliveInterval", "30")
                }
            created.setConfig(config)
            created.timeout = 20_000
            created.connect(20_000)
            val sftp = created.openChannel("sftp") as ChannelSftp
            sftp.connect(20_000)
            session = created
            channel = sftp
            Logs.add("ssh", "connected to $host:$port")
            null
        } catch (t: Throwable) {
            close()
            Logs.add("ssh", "connect failed: ${t.javaClass.simpleName} ${t.message}")
            when {
                t.message?.contains("Auth fail", true) == true -> "The server refused that user name or password."
                t.message?.contains("UnknownHost", true) == true -> "That host name could not be found."
                t.message?.contains("Connection refused", true) == true ->
                    "Nothing is listening on port $port. Check the port the server gave you."
                t.message?.contains("timeout", true) == true -> "The server did not answer in time."
                else -> t.message ?: t.javaClass.simpleName
            }
        }
    }

    fun close() {
        runCatching { channel?.disconnect() }
        runCatching { session?.disconnect() }
        channel = null
        session = null
    }

    /** One folder, newest first. Directories are included so a build folder can be walked. */
    fun list(path: String): List<RemoteFile> {
        val sftp = channel ?: return emptyList()
        val base = resolve(sftp, path)
        val entries = sftp.ls(base) as? Vector<*> ?: return emptyList()
        val out = mutableListOf<RemoteFile>()
        entries.forEach { raw ->
            val entry = raw as? ChannelSftp.LsEntry ?: return@forEach
            val name = entry.filename
            if (name == "." || name == "..") return@forEach
            val attrs: SftpATTRS = entry.attrs
            out +=
                RemoteFile(
                    name = name,
                    path = if (base.endsWith("/")) base + name else "$base/$name",
                    size = attrs.size,
                    modified = attrs.mTime.toLong() * 1000L,
                    directory = attrs.isDir,
                )
        }
        return out.sortedByDescending { it.modified }
    }

    /** The build output: every zip under [root], including one level of device folders. */
    fun findBuilds(root: String): List<RemoteFile> {
        val direct = list(root).filter { !it.directory && it.name.endsWith(".zip", true) }
        if (direct.isNotEmpty()) return direct
        val folders = list(root).filter { it.directory }.take(12)
        return folders.flatMap { folder ->
            list(folder.path).filter { !it.directory && it.name.endsWith(".zip", true) }
        }.sortedByDescending { it.modified }
    }

    /** Pulls [remote] into [local], reporting bytes as they arrive. */
    fun download(
        remote: RemoteFile,
        local: File,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
        cancelled: () -> Boolean = { false },
    ): String? {
        val sftp = channel ?: return "Not connected."
        return try {
            local.parentFile?.mkdirs()
            // Streamed here rather than through sftp.get: the monitor callback JSch offers is a
            // Java interface, and counting the bytes as they land is both simpler and cancellable.
            val total = if (remote.size > 0) remote.size else 1L
            var done = 0L
            sftp.get(remote.path).use { input ->
                local.outputStream().use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        if (cancelled()) throw InterruptedException("cancelled")
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        onProgress(done, total)
                    }
                }
            }
            null
        } catch (t: Throwable) {
            runCatching { local.delete() }
            if (t is InterruptedException) "Cancelled" else t.message ?: t.javaClass.simpleName
        }
    }

    /** `~` and relative paths resolved against the login directory, which is where `repo` puts out/. */
    private fun resolve(
        sftp: ChannelSftp,
        path: String,
    ): String {
        val trimmed = path.trim().ifEmpty { "." }
        if (trimmed.startsWith("~")) {
            val home = runCatching { sftp.home }.getOrDefault(".")
            return home + trimmed.removePrefix("~")
        }
        return trimmed
    }
}
