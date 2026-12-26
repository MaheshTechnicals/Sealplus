package com.junkfood.seal.ui.page.browser

import android.webkit.HttpAuthHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.junkfood.seal.util.CountryAccess
import com.junkfood.seal.util.ProxyBridge
import com.junkfood.seal.util.ProxyStore
import com.junkfood.seal.util.ProxyUse
import com.junkfood.seal.util.SavedProxy

/**
 * Lets the pages of the browser come through a proxy of the user, for sites that are blocked in
 * this country. It is one choice for all tabs, because WebView only has one.
 */
internal object BrowserProxy {
    /** The proxy that the pages use now. */
    var current by mutableStateOf<SavedProxy?>(null)
        private set

    /** The user has chosen since the app was started. The settings do not matter any more then. */
    private var isChosen = false

    val isSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    /** Called when the browser opens. The list and the settings may have changed since. */
    fun applySettings() {
        val wanted =
            if (isChosen) ProxyStore.find(current?.id)
            else ProxyStore.default.takeIf { ProxyStore.use == ProxyUse.Always }
        set(wanted) {}
    }

    fun choose(proxy: SavedProxy?, onDone: () -> Unit) {
        isChosen = true
        set(proxy, onDone)
    }

    private fun set(proxy: SavedProxy?, onDone: () -> Unit) {
        val usable = proxy?.takeIf { isSupported }
        if (usable?.address == current?.address) {
            current = usable
            return
        }
        current = usable
        val controller = ProxyController.getInstance()
        if (usable == null) controller.clearProxyOverride(Runnable::run, onDone)
        else {
            // WebView cannot sign in to a SOCKS proxy, but to the bridge that this app puts before it.
            val address = ProxyBridge.httpAddressOf(usable.address)
            val rule = (if (address.isSocks) "socks5://" else "http://") + address.hostAndPort
            controller.setProxyOverride(
                ProxyConfig.Builder().addProxyRule(rule).build(),
                Runnable::run,
                onDone,
            )
        }
    }

    /** Answers for the user when it is the proxy that wants an account. */
    fun signIn(site: String, handler: HttpAuthHandler): Boolean {
        val address =
            current?.let { ProxyBridge.httpAddressOf(it.address) }
                ?.takeIf { it.user.isNotEmpty() && site.startsWith(it.host) } ?: return false
        // Asked again: the account is wrong.
        if (handler.useHttpAuthUsernamePassword()) handler.proceed(address.user, address.password)
        else handler.cancel()
        return true
    }

    /** A download has to take the same way as the page that it was found on. */
    fun carryOver(url: String) {
        val proxy = current
        if (proxy != null) CountryAccess.choose(url, proxy.id)
        else if (ProxyStore.use == ProxyUse.Always) CountryAccess.choose(url, null)
    }
}
