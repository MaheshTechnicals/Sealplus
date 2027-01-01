package com.junkfood.seal.util

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.junkfood.seal.App
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Other devices in the home network, such as a media server. From version 17 on, Android asks the
 * user before an app may reach them. Until then, every connection to them just hangs.
 *
 * The question comes when something from there is opened or downloaded, and never before. See
 * LocalNetworkPrompt for the part on the screen.
 */
object LocalNetwork {
    const val PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK
    private const val FIRST_VERSION = 37

    /** [SiteAccess] finds the name of the permission in it. */
    const val REFUSED = "Android does not let this app reach devices in the home network ($PERMISSION)"

    class Question {
        internal val answer = CompletableDeferred<Boolean>()
        var isShown = false

        fun answer(isAllowed: Boolean) = answer.complete(isAllowed)
    }

    private val openQuestion = MutableStateFlow<Question?>(null)

    /** What a screen has to ask the user now. */
    val question: StateFlow<Question?> = openQuestion.asStateFlow()

    private val asking = Mutex()
    private val screens = AtomicInteger()
    @Volatile private var refusedAt = 0L

    /** Older versions do not ask. */
    val isNeeded: Boolean
        get() = Build.VERSION.SDK_INT >= FIRST_VERSION

    val isAllowed: Boolean
        get() =
            !isNeeded ||
                ContextCompat.checkSelfPermission(App.context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun onScreenShown() = screens.incrementAndGet()

    fun onScreenHidden() = screens.decrementAndGet()

    /** For when the user tries something again. Otherwise one "no" counts for a while. */
    fun askAgain() {
        refusedAt = 0
    }

    /** Whether Android lets the app reach [host]. Asks the user first if it is at home. */
    suspend fun allows(host: String): Boolean = isAllowed || !isAtHome(host) || ask()

    /** The same for a link, which may come through a proxy that is at home. */
    suspend fun allowsLink(url: String): Boolean =
        isAllowed || allows(ProxySwitch.active?.address?.host ?: hostOf(url) ?: return true)

    /** Returns false at once when the app is not on the screen. */
    suspend fun ask(): Boolean =
        asking.withLock {
            if (isAllowed) return@withLock true
            // For example for the other downloads of a list
            val wasRefused = refusedAt != 0L && SystemClock.elapsedRealtime() - refusedAt < 60_000
            if (wasRefused || screens.get() == 0) return@withLock false
            val question = Question()
            openQuestion.value = question
            try {
                question.answer.await().also { if (!it) refusedAt = SystemClock.elapsedRealtime() }
            } finally {
                openQuestion.value = null
            }
        }

    private suspend fun isAtHome(host: String): Boolean =
        when {
            isThisPhone(host) -> false
            isHomeName(host) -> true
            // "jellyfin.example.com" can be a computer at home too.
            else ->
                runCatching {
                        runInterruptible(Dispatchers.IO) { InetAddress.getAllByName(host).any(::isHomeAddress) }
                    }
                    .getOrDefault(false)
        }

    private fun hostOf(url: String): String? =
        (if ("://" in url) url else "https://$url").toHttpUrlOrNull()?.host

    /** A program on the phone itself, which needs no permission. */
    internal fun isThisPhone(host: String): Boolean =
        host == "localhost" || host.endsWith(".localhost") || host == "::1" || host.matches(Regex("127(\\.\\d+){3}"))

    /** Whether the name alone says that it is at home: "192.168.1.10", "nas.local" or only "nas". */
    internal fun isHomeName(host: String): Boolean =
        host.matches(privateAddress) ||
            homeEndings.any(host::endsWith) ||
            '.' !in host && ':' !in host && host != "localhost" && host.isNotEmpty()

    private val homeEndings = listOf(".local", ".lan", ".home", ".home.arpa", ".internal")
    private val privateAddress =
        Regex("(10|192\\.168|169\\.254|172\\.(1[6-9]|2\\d|3[01]))(\\.\\d+)+|f[cd][0-9a-f]{2}:.*|fe[89ab][0-9a-f]:.*")

    internal fun isHomeAddress(address: InetAddress): Boolean =
        address.isSiteLocalAddress ||
            address.isLinkLocalAddress ||
            address is Inet6Address && address.address[0].toInt() and 0xFE == 0xFC ||
            // 100.64.0.0/10, behind some routers
            address is Inet4Address && address.address.let { it[0].toInt() == 100 && it[1].toInt() and 0xC0 == 64 }
}
