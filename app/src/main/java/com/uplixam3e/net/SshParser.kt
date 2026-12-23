package com.uplixam3e.net

/**
 * The details a build server hands out, read out of whatever was pasted.
 *
 * Servers give a line, not a form: `ssh user@host -p 5156`, sometimes beside a password on the line
 * above, sometimes as `Username: … / Password: … / SSH: …`. This reads the four fields out of any of
 * those — the command, an `ssh://` URL, a bare `host:port`, or the block.
 */
data class SshDetails(
    val user: String = "",
    val host: String = "",
    val port: Int = 22,
    val password: String = "",
) {
    val isEmpty: Boolean get() = host.isEmpty() && user.isEmpty() && password.isEmpty()
}

object SshParser {
    private val sshUrl = Regex("""ssh://(?:([^@\s:/]+)@)?([^\s:/]+)(?::(\d+))?""", RegexOption.IGNORE_CASE)
    private val atHost = Regex("""(?:^|\s)([A-Za-z0-9._-]+)@([A-Za-z0-9.-]+\.[A-Za-z]{2,})""")
    private val portFlag = Regex("""(?:-p|--port)\s*=?\s*(\d{1,5})""")
    private val bareHostPort = Regex("""(?:^|\s)([A-Za-z0-9.-]+\.[A-Za-z]{2,}):(\d{1,5})""")
    private val userLine = Regex("""(?im)^\s*(?:user(?:name)?|login)\s*[:=]\s*(\S+)""")
    private val passLine = Regex("""(?im)^\s*(?:pass(?:word)?)\s*[:=]\s*(\S+)""")
    private val loginFlag = Regex("""-l\s*([A-Za-z0-9._-]+)""")

    fun parse(raw: String): SshDetails {
        val text = raw.replace("\r", "").trim()
        if (text.isEmpty()) return SshDetails()

        var user = userLine.find(text)?.groupValues?.get(1).orEmpty().trim('"', '\'', ',')
        var host = ""
        var port = 22
        var password = passLine.find(text)?.groupValues?.get(1).orEmpty().trim('"', '\'', ',')

        sshUrl.find(text)?.let { match ->
            if (user.isEmpty()) user = match.groupValues[1]
            host = match.groupValues[2]
            port = match.groupValues[3].toIntOrNull() ?: port
        }

        if (host.isEmpty()) {
            atHost.find(text)?.let { match ->
                if (user.isEmpty()) user = match.groupValues[1]
                host = match.groupValues[2]
            }
        }

        portFlag.find(text)?.let { port = it.groupValues[1].toIntOrNull() ?: port }

        if (host.isEmpty()) {
            bareHostPort.find(text)?.let { match ->
                host = match.groupValues[1]
                port = match.groupValues[2].toIntOrNull() ?: port
            }
        }

        if (user.isEmpty()) {
            loginFlag.find(text)?.let { user = it.groupValues[1] }
        }

        return SshDetails(user = user, host = host, port = port, password = password)
    }
}
