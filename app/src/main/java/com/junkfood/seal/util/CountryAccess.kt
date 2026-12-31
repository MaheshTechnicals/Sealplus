package com.junkfood.seal.util

import java.io.InterruptedIOException
import java.net.Authenticator
import java.net.ConnectException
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
 * a video needs a connection from another country: a VPN, which this app does not notice, or a
 * proxy, see [ProxySwitch]. A few sites believe the header X-Forwarded-For instead.
 */
object CountryAccess {
    private sealed interface Way {
        /** Only says that the request comes from another country. */
        data object Header : Way

        /** The proxy that is on has changed. This link uses it like everything else. */
        data object Again : Way

        /** Another proxy than the one that is on, because that is in the wrong country for it. */
        data class Through(val proxyId: String) : Way
    }

    /** What is tried for a link after it was refused. */
    private val ways: MutableMap<String, Way> = ConcurrentHashMap()

    /** Why a link was refused, and which proxies have not worked for it. */
    private class Search(val message: String?, val tried: Set<String>, val attempts: Int)

    private val searches = ConcurrentHashMap<String, Search>()

    /** The proxy that yt-dlp was last given for a link. */
    private val usedProxies = ConcurrentHashMap<String, String>()

    fun usesProxy(url: String?): Boolean = url != null && usedProxies.containsKey(url)

    /** For when the user has turned on another proxy, or none. */
    fun forgetWays() {
        ways.clear()
        searches.clear()
        ProxyStore.forgetChoices()
    }

    /** A download that is continued after the app was closed takes the same way again. */
    private fun remember(url: String) =
        ProxyStore.rememberChoice(url, (ways[url] as? Way.Through)?.let { TRIED + it.proxyId })

    private fun recall(url: String) {
        if (url in ways) return
        val saved = ProxyStore.recallChoice(url)?.takeIf { it.startsWith(TRIED) } ?: return
        ways[url] = Way.Through(saved.drop(1))
    }

    private const val TRIED = "~"

    /** The proxy that is used for [url] now. None while the switch is off. */
    fun proxyFor(url: String): SavedProxy? {
        val active = ProxySwitch.active ?: return null
        recall(url)
        // It may have been removed from the list in the meantime.
        return (ways[url] as? Way.Through)?.let { ProxyStore.find(it.proxyId) } ?: active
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
        Regex(
            "Connection (reset|refused|aborted|broken)|RemoteDisconnected|Remote end closed|timed out|" +
                "getaddrinfo|Failed to resolve|UNEXPECTED_EOF|EOF occurred"
        )

    /** There was no answer. That can be the site, the connection, or a proxy that has died. */
    internal fun isUnreachable(message: String?): Boolean =
        message != null && unreachableRegex.containsMatchIn(message)

    private val proxyErrorRegex =
        Regex("connect to proxy|ProxyError|SocksHTTP|Socks5Error|HTTP Error 407", RegexOption.IGNORE_CASE)

    fun isProxyError(message: String?): Boolean =
        message != null && proxyErrorRegex.containsMatchIn(message)

    /** The proxy answers, but not to this account. */
    fun isRefusedByProxy(message: String?): Boolean =
        message != null && Regex("\\b407\\b.{0,3}Proxy|Socks5Error").containsMatchIn(message)

    /** Sites know the addresses of large providers, and take their users for robots. */
    fun isProxyUnwelcome(url: String, message: String?): Boolean =
        message != null &&
            Regex("not a bot|HTTP Error 429|unusual traffic", RegexOption.IGNORE_CASE).containsMatchIn(message) &&
            proxyFor(url) != null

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

    /**
     * The best of [proxies] for a link that was refused with [message], or null when none can help.
     * If the site does not name any countries, those in [country] come first.
     */
    internal fun bestOf(proxies: List<SavedProxy>, country: String, message: String?): SavedProxy? {
        val best =
            compareByDescending<SavedProxy> { it.works }
                .thenByDescending { country.isNotEmpty() && it.country == country }
                .thenBy { it.millis }
        if (countryListIn(message) == null) return proxies.minWithOrNull(best)
        return proxies.filter { isAvailableIn(it.country, message) }.minWithOrNull(best)
            // Nobody knows where these are.
            ?: proxies.firstOrNull { it.country.isEmpty() }
    }

    /**
     * The options of yt-dlp for [url]. With [needsHttp], another program loads the file, which can
     * only use an HTTP proxy.
     */
    fun optionsFor(url: String, needsHttp: Boolean = false): List<Pair<String, String>> {
        val proxy = proxyFor(url)
        if (proxy != null) usedProxies[url] = proxy.id else usedProxies.remove(url)
        return when {
            proxy != null -> {
                val address = if (needsHttp) ProxyBridge.httpAddressOf(proxy.address) else proxy.address
                buildList {
                    add("--proxy" to address.url)
                    // Together they mean: only where it is needed. See assets/fast_ytdlp.py.
                    if (ProxyStore.savesData) add("--geo-verification-proxy" to address.url)
                }
            }
            // The country does not matter much: this is only tried when the site does not say one.
            ways[url] == Way.Header -> listOf("--xff" to "US")
            else -> emptyList()
        }
    }

    /**
     * Chooses another way to open [url] after it failed with [message]. Returns false when there is
     * none left. [optionsFor] knows the new way.
     */
    fun tryOtherWay(url: String, message: String?): Boolean {
        val next = findOtherWay(url, message)
        if (next == null) {
            // With a VPN or another proxy, the next try starts from the beginning.
            ways.remove(url)
            searches.remove(url)
        } else ways[url] = next
        remember(url)
        return next != null
    }

    private fun findOtherWay(url: String, message: String?): Way? {
        val proxy = proxyFor(url)
        if (proxy == null) {
            // For known countries, yt-dlp has already tried the header.
            val canHelp =
                isBlocked(message) && ways[url] == null && !ignoresHeader(url) && countryListIn(message) == null
            return if (canHelp) Way.Header else null
        }
        // Without any internet, no proxy can be reached.
        val hasNoAnswer =
            (isProxyError(message) || isUnreachable(message)) && PreferenceUtil.isNetworkAvailable()
        val isSameAsBefore = usedProxies[url].let { it == null || it == proxy.id }
        val isActive = proxy.id == ProxySwitch.active?.id
        val useless =
            when {
                // Another download has already found out that the old one was broken.
                hasNoAnswer && !isSameAsBefore -> emptySet()
                hasNoAnswer && isActive && ProxySwitch.replaceIfBroken() -> emptySet()
                // It works, but not for this site. Or there is no other one.
                hasNoAnswer && isActive ->
                    if (isProxyError(message)) setOf(proxy.id) else return null
                hasNoAnswer -> {
                    ProxySwitch.reportBroken(proxy)
                    setOf(proxy.id)
                }
                // The country is the wrong one as well.
                isBlocked(message) ->
                    ProxyStore.list
                        .filter { proxy.country.isNotEmpty() && it.country == proxy.country }
                        .map { it.id }
                        .toSet() + proxy.id
                else -> return null
            }
        val old = searches[url]
        val search =
            Search(
                // The answer that names the countries says more than the ones after it.
                message = listOf(message, old?.message).firstOrNull { countryListIn(it) != null } ?: message,
                tried = old?.tried.orEmpty() + useless,
                attempts = (old?.attempts ?: 0) + 1,
            )
        if (search.attempts >= MAX_ATTEMPTS) return null
        searches[url] = search
        if (useless.isEmpty()) return Way.Again
        return bestOf(ProxyStore.list.filter { it.works && it.id !in search.tried }, proxy.country, search.message)
            ?.let { Way.Through(it.id) }
    }

    private const val MAX_ATTEMPTS = 4

    /** For other names of the same link. */
    fun copyWay(from: String, to: String?) {
        if (to == null || to == from) return
        recall(from)
        ways[from]?.let {
            ways[to] = it
            remember(to)
        }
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

    /** For the connections that Java makes to a SOCKS proxy. */
    internal fun rememberAccount(proxy: ProxyAddress) {
        socksAccounts[proxy.host to proxy.port] =
            PasswordAuthentication(proxy.user, proxy.password.toCharArray())
        Authenticator.setDefault(SocksAuthenticator)
    }

    /** Sends the requests of the app itself through [proxy]. */
    fun OkHttpClient.Builder.via(proxy: ProxyAddress): OkHttpClient.Builder = apply {
        val address = InetSocketAddress.createUnresolved(proxy.host, proxy.port)
        proxy(Proxy(if (proxy.isSocks) Proxy.Type.SOCKS else Proxy.Type.HTTP, address))
        if (proxy.user.isEmpty()) return@apply
        if (proxy.isSocks) {
            rememberAccount(proxy)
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
                .callTimeout(12, TimeUnit.SECONDS)
                .via(proxy)
                .build()
        fun ask(host: String): String {
            val request = Request.Builder().url("https://$host/cdn-cgi/trace").build()
            return client.newCall(request).execute().use {
                check(it.isSuccessful) { "HTTP ${it.code}" }
                countryIn(it.body!!.string()) ?: error("No country")
            }
        }
        return runCatching { ask("www.cloudflare.com") }
            .recoverCatching { first ->
                // Nobody is there, or it is far too slow. Asking again would only take longer.
                if (first is ConnectException || first is InterruptedIOException) throw first
                // Some providers block single sites. The error of the first one says more.
                runCatching { ask("one.one.one.one") }.getOrElse { throw first }
            }
            .getOrThrow()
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
