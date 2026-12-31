package com.junkfood.seal.ui.page.browser

import android.webkit.HttpAuthHandler
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.junkfood.seal.util.ProxyAddress
import com.junkfood.seal.util.ProxyBridge
import com.junkfood.seal.util.ProxySwitch
import com.junkfood.seal.util.SavedProxy
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Brings the pages of the browser the way that the [ProxySwitch] says. */
internal object BrowserProxy {
    /** What WebView was told last. It has one proxy for all tabs, until the app ends. */
    private var address: ProxyAddress? = null

    val isSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    /** Returns when the pages come through [proxy]. Before that, sites would see the user. */
    suspend fun use(proxy: SavedProxy?) {
        if (proxy?.address == address || !isSupported) return
        address = proxy?.address
        withTimeoutOrNull(5_000) {
            suspendCancellableCoroutine { waiting ->
                val onDone = Runnable { if (waiting.isActive) waiting.resume(Unit) }
                val controller = ProxyController.getInstance()
                if (proxy == null) controller.clearProxyOverride(Runnable::run, onDone)
                else {
                    // WebView cannot sign in to a SOCKS proxy, but to the bridge that this app puts
                    // before it.
                    val target = ProxyBridge.httpAddressOf(proxy.address)
                    val rule = (if (target.isSocks) "socks5://" else "http://") + target.hostAndPort
                    controller.setProxyOverride(
                        ProxyConfig.Builder().addProxyRule(rule).build(),
                        Runnable::run,
                        onDone,
                    )
                }
            }
        }
    }

    /** Answers for the user when it is the proxy that wants an account. */
    fun signIn(site: String, handler: HttpAuthHandler): Boolean {
        val target =
            address?.let(ProxyBridge::httpAddressOf)
                ?.takeIf { it.user.isNotEmpty() && site.startsWith(it.host) } ?: return false
        // Asked again: the account is wrong.
        if (handler.useHttpAuthUsernamePassword()) handler.proceed(target.user, target.password)
        else handler.cancel()
        return true
    }
}
