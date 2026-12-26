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

    /** What is tried for a link after it was refused. */
    private val ways: MutableMap<String, Way> = ConcurrentHashMap()

    /** What the user has chosen for a link. */
    private val choices: MutableMap<String, Way> = ConcurrentHashMap()

    /** Why a link was refused, and which proxies have not worked for it. */
    private class Search(
        val message: String?,
        val tried: Set<String> = emptySet(),
        val attempts: Int = 1,
    )

    private val searches = ConcurrentHashMap<String, Search>()

    /**
     * Downloads [url] through the proxy with [proxyId]. When that is null, the settings decide,
     * except for "all downloads": this one then goes without a proxy.
     */
    fun choose(url: String, proxyId: String?) {
        ways.remove(url)
        searches.remove(url)
        when {
            proxyId != null -> choices[url] = Way.Through(proxyId)
            ProxyStore.use == ProxyUse.Always -> choices[url] = Way.Direct
            else -> choices.remove(url)
        }
        remember(url)
    }

    /** A download that is continued after the app was closed takes the same way again. */
    private fun remember(url: String) =
        ProxyStore.rememberChoice(
            url,
            when (val way = choices[url] ?: ways[url]) {
                is Way.Through -> (if (url in choices) CHOSEN else TRIED) + way.proxyId
                Way.Direct -> CHOSEN
                Way.Header,
                null -> null
            },
        )

    private fun recall(url: String) {
        if (url in choices || url in ways) return
        val saved = ProxyStore.recallChoice(url) ?: return
        val id = saved.drop(1)
        when {
            saved == CHOSEN -> choices[url] = Way.Direct
            saved.startsWith(CHOSEN) -> choices[url] = Way.Through(id)
            else -> ways[url] = Way.Through(id)
        }
    }

    private const val CHOSEN = "="
    private const val TRIED = "~"

    /** Changes when the user chooses another way for [url], but not when the app tries one. */
    fun choiceFor(url: String): String {
        recall(url)
        return choices[url]?.toString()
            ?: ProxyStore.default?.id.takeIf { ProxyStore.use == ProxyUse.Always }.orEmpty()
    }

    /** The proxy that is used for [url] now. */
    fun proxyFor(url: String): SavedProxy? {
        recall(url)
        val chosen = choices[url]
        if (chosen == Way.Direct) return null
        // It may have been removed from the list in the meantime.
        (chosen as? Way.Through)?.let { ProxyStore.find(it.proxyId) }?.let { return it }
        if (ProxyStore.use == ProxyUse.Always) return ProxyStore.default
        return (ways[url] as? Way.Through)
            ?.takeIf { ProxyStore.use == ProxyUse.WhenBlocked }
            ?.let { ProxyStore.find(it.proxyId) }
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
     * [default] is the one that the user prefers. It comes last while it is broken, because waiting
     * for it takes long.
     */
    internal fun bestOf(
        proxies: List<SavedProxy>,
        default: SavedProxy?,
        message: String?,
    ): SavedProxy? {
        val fastest = compareByDescending<SavedProxy> { it.works }.thenBy { it.millis }
        if (countryListIn(message) == null)
            return default?.takeIf { it in proxies && (it.works || proxies.none { p -> p.works }) }
                ?: proxies.minWithOrNull(fastest)
        return proxies.filter { isAvailableIn(it.country, message) }.minWithOrNull(fastest)
            // Nobody knows where these are.
            ?: proxies.firstOrNull { it.country.isEmpty() }
    }

    /**
     * The options of yt-dlp for [url]. With [needsHttp], another program loads the file, which can
     * only use an HTTP proxy.
     */
    fun optionsFor(url: String, needsHttp: Boolean = false): List<Pair<String, String>> {
        val proxy = proxyFor(url)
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
            url !in choices && ways[url] == Way.Header -> listOf("--xff" to "US")
            else -> emptyList()
        }
    }

    /**
     * Chooses another way to open [url] after it failed with [message]. Returns false when there is
     * none left. [optionsFor] knows the new way.
     */
    fun tryOtherWay(url: String, message: String?, mayBeUnreachable: Boolean = false): Boolean {
        // The user can choose again.
        if (url in choices && proxyFor(url) != null || choices[url] == Way.Direct) return false
        val next = findOtherWay(url, message, mayBeUnreachable)
        if (next == null) {
            // With a VPN or another proxy, the next try starts from the beginning.
            ways.remove(url)
            searches.remove(url)
        } else ways[url] = next
        remember(url)
        return next != null
    }

    private fun findOtherWay(url: String, message: String?, mayBeUnreachable: Boolean): Way? {
        if (ProxyStore.use == ProxyUse.Always && ProxyStore.default != null) return null
        val current = ways[url]
        if (current is Way.Through) {
            val search = searches[url] ?: Search(message)
            val proxy = ProxyStore.find(current.proxyId)
            val useless =
                when {
                    // Without any internet, no proxy can be reached.
                    isProxyError(message) && PreferenceUtil.isNetworkAvailable() -> {
                        proxy?.let { ProxyStore.reportBroken(it) }
                        setOf(current.proxyId)
                    }
                    // The country is the wrong one as well.
                    isBlocked(message) ->
                        ProxyStore.list.filter { it.country == proxy?.country }.map { it.id }.toSet() + current.proxyId
                    else -> return null
                }
            if (search.attempts >= MAX_ATTEMPTS) return null
            searches[url] = Search(search.message, search.tried + useless, search.attempts + 1)
            return bestOf(
                    ProxyStore.list.filter { it.works && it.id !in search.tried + useless },
                    ProxyStore.default,
                    search.message,
                )
                ?.let { Way.Through(it.id) }
        }
        val isBlocked = isBlocked(message)
        if (!isBlocked && !(mayBeUnreachable && isUnreachable(message)) || current != null) return null
        searches[url] = Search(message)
        return when {
            ProxyStore.use == ProxyUse.WhenBlocked && ProxyStore.list.isNotEmpty() ->
                bestOf(ProxyStore.list, ProxyStore.default, message)?.let { Way.Through(it.id) }
            // For known countries, yt-dlp has already tried the header.
            !isBlocked || ignoresHeader(url) || countryListIn(message) != null -> null
            else -> Way.Header
        }
    }

    private const val MAX_ATTEMPTS = 4

    /** For other names of the same link. */
    fun copyWay(from: String, to: String?) {
        if (to == null || to == from) return
        recall(from)
        ways[from]?.let { ways[to] = it }
        choices[from]?.let { choices[to] = it }
        if (from in ways || from in choices) remember(to)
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
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .via(proxy)
                .build()
        fun ask(host: String): String {
            val request = Request.Builder().url("https://$host/cdn-cgi/trace").build()
            return client.newCall(request).execute().use {
                check(it.isSuccessful) { "HTTP ${it.code}" }
                countryIn(it.body!!.string()) ?: error("No country")
            }
        }
        // Some providers block single sites. The error of the first one says more.
        return runCatching { ask("www.cloudflare.com") }
            .recoverCatching { first -> runCatching { ask("one.one.one.one") }.getOrElse { throw first } }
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
