package com.junkfood.seal.util

import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Videos that a site only shows in some countries. Nearly all sites look at the IP address, so such
 * a video needs a connection from another country: a VPN, which this app does not notice, or one of
 * the proxies in [ProxyStore]. A few sites believe the header X-Forwarded-For instead.
 */
object CountryAccess {
    private sealed interface Way {
        /** As if there was no proxy. */
        data object Direct : Way

        /** Only says that the request comes from another country. */
        data object Header : Way

        data class Through(val proxyId: String) : Way
    }

    /** What is tried for a link after it was refused. Kept until the app ends, like [choices]. */
    private val ways = ConcurrentHashMap<String, Way>()

    /** What the user has chosen for a link. */
    private val choices = ConcurrentHashMap<String, Way>()

    /** Downloads [url] through the proxy with [proxyId], or directly when that is null. */
    fun choose(url: String, proxyId: String?) {
        ways.remove(url)
        choices[url] = if (proxyId == null) Way.Direct else Way.Through(proxyId)
    }

    /** Changes when the user chooses another way for [url], but not when the app tries one. */
    fun choiceFor(url: String): String =
        choices[url]?.toString() ?: ProxyStore.default?.id.takeIf { ProxyStore.use == ProxyUse.Always }.orEmpty()

    /** The proxy that is used for [url] now. */
    fun proxyFor(url: String): SavedProxy? =
        when (val way = choices[url] ?: ways[url]) {
            is Way.Through -> ProxyStore.find(way.proxyId)
            Way.Direct -> null
            Way.Header,
            null -> ProxyStore.default.takeIf { ProxyStore.use == ProxyUse.Always }
        }

    private val blockedRegex =
        Regex(
            // India gets an "unexpected response" from TikTok.
            "VPN or a proxy server|HTTP Error 451|IP address is blocked|\\[TikTok].{0,40}Unexpected response from webpage|geo[- ]?(restrict|block)|" +
                "(available|blocked|allowed|viewed|watched).{0,80} (in|from) (your|this) " +
                "(current )?(country|region|location|area|territory)",
            RegexOption.IGNORE_CASE,
        )

    /** Whether yt-dlp says with [message] that the site refuses this country. */
    fun isBlocked(message: String?): Boolean = message != null && blockedRegex.containsMatchIn(message)

    private val unreachableRegex =
        Regex("Connection reset|Connection refused|timed out|getaddrinfo|Failed to resolve|UNEXPECTED_EOF")

    /** Internet providers block whole sites like this. It can also just be a bad connection. */
    fun isUnreachable(message: String?): Boolean =
        message != null && unreachableRegex.containsMatchIn(message)

    private val proxyErrorRegex =
        Regex("connect to proxy|ProxyError|SocksHTTP|Socks5Error|HTTP Error 407", RegexOption.IGNORE_CASE)

    fun isProxyError(message: String?): Boolean =
        message != null && proxyErrorRegex.containsMatchIn(message)

    /** The proxy answers, but not to this account. */
    fun isRefusedByProxy(message: String?): Boolean =
        message != null && Regex("\\b407\\b.{0,3}Proxy|Socks5Error").containsMatchIn(message)

    /** "United States, Canada", or null if the site does not say it or the list is long. */
    fun countriesIn(message: String?): String? =
        countryListIn(message)?.takeIf { it.count { c -> c == ',' } < 6 }

    private fun countryListIn(message: String?): String? =
        Regex("This video is available in (.+)\\.").find(message.orEmpty())?.groupValues?.get(1)

    /** Whether the site says with [message] that it would answer people in [country]. */
    fun isAvailableIn(country: String, message: String?): Boolean {
        val names = countryListIn(message) ?: return false
        if (country.isEmpty()) return false
        return names.contains(Locale.Builder().setRegion(country).build().getDisplayCountry(Locale.ENGLISH))
    }

    /** The best of [proxies] for a link that was refused with [message], or null when none can help. */
    internal fun bestOf(
        proxies: List<SavedProxy>,
        default: SavedProxy?,
        message: String?,
    ): SavedProxy? {
        if (countryListIn(message) == null) return default
        return proxies.filter { isAvailableIn(it.country, message) }.maxByOrNull { it.works }
            // Nobody knows where these are.
            ?: proxies.firstOrNull { it.country.isEmpty() }
    }

    /** The options of yt-dlp for [url]. */
    fun optionsFor(url: String): List<Pair<String, String>> {
        val proxy = proxyFor(url)
        return when {
            proxy != null -> listOf("--proxy" to proxy.address.url)
            // The country does not matter much: this is only tried when the site does not say one.
            choices[url] == null && ways[url] == Way.Header -> listOf("--xff" to "US")
            else -> emptyList()
        }
    }

    /**
     * Chooses another way to open [url] after it was refused with [message]. Returns false when
     * there is none left. [optionsFor] knows the new way.
     */
    fun tryOtherWay(url: String, message: String?, mayBeUnreachable: Boolean = false): Boolean {
        val isBlocked = isBlocked(message)
        if (!isBlocked && !(mayBeUnreachable && isUnreachable(message))) return false
        // The user can choose again.
        if (choices[url] != null) return false
        val next: Way? =
            when {
                ProxyStore.use == ProxyUse.Always && ProxyStore.default != null -> null
                ProxyStore.use == ProxyUse.WhenBlocked && ProxyStore.list.isNotEmpty() ->
                    bestOf(ProxyStore.list, ProxyStore.default, message)?.let { Way.Through(it.id) }
                // For known countries, yt-dlp has already tried the header.
                !isBlocked || ignoresHeader(url) || countryListIn(message) != null -> null
                else -> Way.Header
            }
        if (next == null || ways[url] == next) {
            // With a VPN or another proxy, the next try starts from the beginning.
            ways.remove(url)
            return false
        }
        ways[url] = next
        return true
    }

    /** For other names of the same link. */
    fun copyWay(from: String, to: String?) {
        if (to == null || to == from) return
        ways[from]?.let { ways[to] = it }
        choices[from]?.let { choices[to] = it }
    }

    /** These sites only look at the IP address. Trying the header would just take longer. */
    private fun ignoresHeader(url: String): Boolean =
        Regex(
                "^https?://([\\w-]+\\.)*(youtube\\.com|youtu\\.be|youtube-nocookie\\.com|tiktok\\.com)(/|$)",
                RegexOption.IGNORE_CASE,
            )
            .containsMatchIn(url)

    private val socksAccounts = ConcurrentHashMap<Pair<String, Int>, PasswordAuthentication>()

    /** Java asks one object for all proxies. Other servers get no answer from it. */
    private object SocksAuthenticator : Authenticator() {
        override fun getPasswordAuthentication(): PasswordAuthentication? =
            listOfNotNull(requestingHost, requestingSite?.hostName, requestingSite?.hostAddress)
                .firstNotNullOfOrNull { socksAccounts[it to requestingPort] }
    }

    /** Sends the requests of the app itself through [proxy]. */
    fun OkHttpClient.Builder.via(proxy: ProxyAddress): OkHttpClient.Builder = apply {
        val address = InetSocketAddress.createUnresolved(proxy.host, proxy.port)
        proxy(Proxy(if (proxy.isSocks) Proxy.Type.SOCKS else Proxy.Type.HTTP, address))
        if (proxy.user.isEmpty()) return@apply
        if (proxy.isSocks) {
            socksAccounts[proxy.host to proxy.port] = PasswordAuthentication(proxy.user, proxy.password.toCharArray())
            Authenticator.setDefault(SocksAuthenticator)
        } else {
            proxyAuthenticator { _, response ->
                // Asked again: the account is wrong.
                if (response.request.header("Proxy-Authorization") != null) null
                else
                    response.request
                        .newBuilder()
                        .header("Proxy-Authorization", Credentials.basic(proxy.user, proxy.password))
                        .build()
            }
        }
    }

    /** The country in which sites see [proxy], as "US". Blocks, and throws when it fails. */
    fun countryOf(proxy: ProxyAddress): String {
        val client =
            OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .via(proxy)
                .build()
        val request = Request.Builder().url("https://www.cloudflare.com/cdn-cgi/trace").build()
        val text =
            client.newCall(request).execute().use {
                check(it.isSuccessful) { "HTTP ${it.code}" }
                it.body!!.string()
            }
        return countryIn(text) ?: error("No country")
    }

    /** From "…\nloc=US\n…". */
    internal fun countryIn(trace: String): String? =
        Regex("^loc=([A-Z]{2})$", RegexOption.MULTILINE).find(trace)?.groupValues?.get(1)

    /** Adds [proxy], or replaces the one with its id or its address. */
    internal fun List<SavedProxy>.with(proxy: SavedProxy): List<SavedProxy> {
        val old = firstOrNull { it.id == proxy.id } ?: firstOrNull { it.address == proxy.address }
        return if (old == null) this + proxy
        else map { if (it.id == old.id) proxy.copy(id = old.id) else it }
    }

    /** The addresses in a text with one on each line, as providers offer it for download. */
    fun readList(text: String, isSocks: Boolean): List<ProxyAddress> =
        text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line ->
                ProxyAddress.parse(line)?.let { if (line.contains("://")) it else it.copy(isSocks = isSocks) }
            }
            .distinct()
}
