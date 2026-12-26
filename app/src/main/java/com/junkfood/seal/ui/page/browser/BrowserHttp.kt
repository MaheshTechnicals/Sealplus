package com.junkfood.seal.ui.page.browser

import android.webkit.CookieManager
import com.junkfood.seal.util.CountryAccess.via
import com.junkfood.seal.util.DownloadUtil
import java.util.concurrent.TimeUnit
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** Requests that look to a server like those of the page in the browser. */
internal object BrowserHttp {
    /**
     * Looked up again for every redirect, so the cookies of a site never reach another one. With
     * [onlySite], only that site gets any.
     */
    private class BrowserCookies(private val onlySite: String? = null) : CookieJar {
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            if (onlySite != null && DownloadUtil.cookieDomain(url.toString()) != onlySite)
                return emptyList()
            return runCatching { CookieManager.getInstance().getCookie(url.toString()) }
                .getOrNull()
                .orEmpty()
                .split(';')
                .mapNotNull { Cookie.parse(url, it.trim()) }
        }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = Unit
    }

    /** For what the user asked for. Most requests only look something up: the timeouts are short. */
    val client: OkHttpClient
        get() = BrowserProxy.current?.let { directClient.newBuilder().via(it.address).build() } ?: directClient

    private val directClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .cookieJar(BrowserCookies())
            .build()
    }

    /**
     * For requests that a page causes by itself. Without the limit, a page could use this app to
     * send requests to other sites in the name of the user who is signed in there.
     */
    fun clientFor(referer: String): OkHttpClient =
        client
            .newBuilder()
            .cookieJar(BrowserCookies(onlySite = DownloadUtil.cookieDomain(referer)))
            .build()

    /** A page on the internet has no business with the devices in the user's own network. */
    fun mayPageRequest(url: String, pageUrl: String): Boolean {
        val host = url.toHttpUrlOrNull()?.host ?: return false
        return !isLocalHost(host) || host == pageUrl.toHttpUrlOrNull()?.host
    }

    internal fun isLocalHost(host: String): Boolean =
        host == "localhost" || host.endsWith(".local") || host == "::1" ||
            Regex("(127|10|192\\.168|169\\.254|172\\.(1[6-9]|2\\d|3[01]))\\..*|f[cd][0-9a-f]{2}:.*|fe80:.*")
                .matches(host)
}

internal fun Request.Builder.asPage(referer: String, origin: String, userAgent: String) = apply {
    header("User-Agent", userAgent.ifBlank { "Mozilla/5.0" })
    if (referer.isNotEmpty()) header("Referer", referer)
    if (origin.isNotEmpty()) header("Origin", origin)
}

/** The accounts with which people sign in to other sites, always in a window of their own. */
private val signInHosts =
    setOf(
        "accounts.google.com",
        "appleid.apple.com",
        "www.facebook.com",
        "m.facebook.com",
        "api.twitter.com",
        "api.x.com",
        "x.com",
        "login.microsoftonline.com",
        "login.live.com",
        "discord.com",
        "github.com",
        "id.twitch.tv",
    )

internal fun isSignIn(url: String): Boolean =
    url.toHttpUrlOrNull()?.let { it.isHttps && it.host in signInHosts } == true
