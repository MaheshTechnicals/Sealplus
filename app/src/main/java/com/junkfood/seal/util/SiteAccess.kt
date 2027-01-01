package com.junkfood.seal.util

import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * What the user typed because a site asked for it: the password of a video, or an account. It is
 * only kept until the app ends. It is not in the task list, which is saved, and not in any log.
 */
object SiteAccess {
    enum class Need {
        VideoPassword,
        /** A name and a password that yt-dlp signs in with by itself. */
        Login,
        /** An account that the user signs in to with the browser of the app. */
        SignIn,
        /** X says the same about a post without a video and about a video that it hides from guests. */
        MaybeSignIn,
        /** Android has to let the app into the home network. See [LocalNetwork]. */
        HomeNetwork,
        /** The site refuses the country. See [CountryAccess]. */
        OtherCountry,
        /** The proxy that is set does not work. */
        WorkingProxy,
        /** The site does not want the users of this proxy. */
        OtherProxy;

        /** Whether choosing a proxy can help. */
        val isAboutProxy: Boolean
            get() = this == OtherCountry || this == WorkingProxy || this == OtherProxy

        /** Whether signing in with the browser of the app can help. */
        val isAboutSignIn: Boolean
            get() = this == SignIn || this == MaybeSignIn
    }

    private class Login(val name: String, val password: String)

    private val videoPasswords = ConcurrentHashMap<String, String>()
    private val logins = ConcurrentHashMap<String, Login>()
    private val browserOnlySites = ConcurrentHashMap.newKeySet<String>()
    private val desktopOnlySites = ConcurrentHashMap.newKeySet<String>()
    private val signedInSites = ConcurrentHashMap.newKeySet<String>()
    private val youtube = Regex("""youtube(-nocookie)?\.com|youtu\.be|^ytsearch""")
    private val unknownPage = Regex("[Uu]nable to (extract|recognize)")
    /** Links whose site has its accounts under another address. */
    private val otherAddresses =
        listOf("twitter.com" to "x.com", "youtu.be" to "www.youtube.com", "fb.watch" to "www.facebook.com")
            .map { (old, current) ->
                val start = """^(https?://)?((www|mobile|m)\.)?""" + Regex.escape(old) + "(?=[/:?#]|$)"
                Regex(start, RegexOption.IGNORE_CASE) to "https://$current"
            }
    private val secretOptions = setOf("--video-password", "--username", "--password", "--proxy", "--geo-verification-proxy")

    /** What would help against this error of yt-dlp for [url], or null. */
    fun needOf(message: String?, url: String = ""): Need? =
        when {
            message == null -> null
            message.contains(LocalNetwork.PERMISSION) -> Need.HomeNetwork
            url.isNotEmpty() && CountryAccess.isProxyUnwelcome(url, message) -> Need.OtherProxy
            message.contains("--video-password") -> Need.VideoPassword
            message.contains("--username") -> Need.Login
            // A warning before the error may name the option as well.
            message.substringAfter("ERROR:", message).contains("--cookies") -> Need.SignIn
            message.contains("No video could be found in this tweet") -> Need.MaybeSignIn
            CountryAccess.isBlocked(message) -> Need.OtherCountry
            CountryAccess.isProxyError(message) -> Need.WorkingProxy
            else -> null
        }

    /** The start page of the site of [url], which has its sign-in, or null if it is no link. */
    fun signInPageOf(url: String): String? =
        currentAddress(url).toHttpUrlOrNull()?.resolve("/")?.toString()

    /**
     * X still opens the links of twitter.com, but its accounts belong to x.com, and yt-dlp asks
     * there. The cookies of twitter.com do not help.
     */
    internal fun currentAddress(url: String): String {
        val (old, current) = otherAddresses.firstOrNull { (old, _) -> old.containsMatchIn(url) } ?: return url
        return url.replaceFirst(old, current)
    }

    /** The user has signed in to the site of [url] after some downloads were added. */
    fun setSignedIn(url: String) {
        signedInSites.add(accountSiteOf(url))
    }

    fun isSignedIn(url: String): Boolean = accountSiteOf(url) in signedInSites

    fun hasSameAccount(url: String, other: String): Boolean = accountSiteOf(url) == accountSiteOf(other)

    /** One account is for "music.youtube.com" and "www.youtube.com". */
    private fun accountSiteOf(url: String): String {
        val address = currentAddress(url)
        // The user may have typed only "instagram.com".
        val link = if ("://" in address) address else "https://$address"
        return link.toHttpUrlOrNull()?.let { it.topPrivateDomain() ?: it.host } ?: url
    }

    fun setVideoPassword(url: String, password: String) {
        videoPasswords[url] = password
    }

    /** An account counts for all links of the site. */
    fun setLogin(url: String, name: String, password: String) {
        logins[siteOf(url)] = Login(name, password)
    }

    /** Whether yt-dlp has said that this site only answers a browser. */
    fun isBrowserOnly(url: String): Boolean = siteOf(url) in browserOnlySites

    /** Returns false if that was known before. */
    fun setBrowserOnly(url: String): Boolean = browserOnlySites.add(siteOf(url))

    /**
     * Whether yt-dlp may say that it is the browser of this phone. Some sites want that together
     * with the cookies of the browser. Others send a page for phones then, which yt-dlp cannot
     * read: with it, no playlist, channel or search of YouTube works.
     */
    fun mayBePhone(url: String): Boolean = !youtube.containsMatchIn(url) && siteOf(url) !in desktopOnlySites

    /** Returns false if that was known before. */
    fun setDesktopOnly(url: String): Boolean = desktopOnlySites.add(siteOf(url))

    /** The site has sent a page that yt-dlp does not know, for example one for phones. */
    fun isUnknownPage(message: String?): Boolean = message != null && unknownPage.containsMatchIn(message)

    fun optionsFor(url: String): List<Pair<String, String>> = buildList {
        videoPasswords[url]?.let { add("--video-password" to it) }
        logins[siteOf(url)]?.let {
            add("--username" to it.name)
            add("--password" to it.password)
        }
    }

    /** The command for the log, without the secrets. */
    fun withoutSecrets(command: List<String>): List<String> =
        command.mapIndexed { index, text ->
            if (index > 0 && command[index - 1] in secretOptions) "***" else text
        }

    /** "www.example.com" and "m.example.com" are both "example.com". "ytsearch5:cats" is no link. */
    private fun siteOf(url: String): String {
        val host = runCatching { URI(url.substringBefore('?')).host }.getOrNull() ?: return url
        return host.lowercase().removePrefix("www.").removePrefix("m.")
    }
}
