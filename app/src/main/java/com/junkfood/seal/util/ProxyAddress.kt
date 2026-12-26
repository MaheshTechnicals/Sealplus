package com.junkfood.seal.util

import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.serialization.Serializable

/** The address of a proxy server, with the account for it if it needs one. */
@Serializable
data class ProxyAddress(
    val isSocks: Boolean,
    val host: String,
    val port: Int,
    val user: String = "",
    val password: String = "",
) {
    /** For yt-dlp. With "socks5h" the proxy also looks up names, which may be blocked here too. */
    val url: String
        get() {
            val account = if (user.isEmpty()) "" else "${encode(user)}:${encode(password)}@"
            return "${if (isSocks) "socks5h" else "http"}://$account$hostAndPort"
        }

    val hostAndPort: String
        get() = "${if (host.contains(':')) "[$host]" else host}:$port"

    companion object {
        /**
         * Reads all the ways in which proxies are sold: "host:port", "host:port:user:password",
         * "user:password@host:port", each with or without "http://" or "socks5://" in front.
         * Returns null for anything else.
         */
        fun parse(text: String): ProxyAddress? {
            val scheme = text.trim().substringBefore("://", "http").lowercase()
            val isSocks =
                when (scheme) {
                    "http" -> false
                    "socks5", "socks5h", "socks" -> true
                    else -> return null
                }
            val rest = text.trim().substringAfter("://").trimEnd('/')
            val usual = read(isSocks, rest.substringAfterLast('@'), rest.substringBeforeLast('@', ""), ::decode)
            if (usual != null) return usual
            // "host:port:user:password", where the password may contain anything.
            val (server, account) =
                Regex("([^:]+:\\d+):(.+)").matchEntire(rest)?.destructured ?: return null
            return read(isSocks, server, account) { it }
        }

        private fun read(
            isSocks: Boolean,
            server: String,
            account: String,
            read: (String) -> String,
        ): ProxyAddress? {
            val host = server.substringBeforeLast(':', "").removeSurrounding("[", "]")
            val port = server.substringAfterLast(':').toIntOrNull()?.takeIf { it in 1..65535 }
            if (port == null || !host.matches(Regex("[\\w.-]+|[0-9a-fA-F.]*:[0-9a-fA-F:.]+"))) return null
            // Without the brackets of an IPv6 address, the colons separate something else.
            if (host.contains(':') && !server.startsWith('[')) return null
            return ProxyAddress(
                isSocks = isSocks,
                host = host,
                port = port,
                user = read(account.substringBefore(':')),
                password = read(account.substringAfter(':', "")),
            )
        }

        private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

        /** A password with a "%" that nobody has encoded is taken as it is. */
        private fun decode(text: String) =
            runCatching { URLDecoder.decode(text.replace("+", "%2B"), "UTF-8") }.getOrDefault(text)
    }
}
