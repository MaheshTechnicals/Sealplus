package com.junkfood.seal.ui.common

import android.util.Log
import android.webkit.WebSettings
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

private const val TAG = "ChromeIdentity"

/**
 * WebView adds "; wv" and "Version/4.0" to Chrome's User-Agent. Sites that see either of them hide
 * their media, refuse logins or show an empty page.
 */
internal fun chromeUserAgent(webViewUserAgent: String): String =
    webViewUserAgent.replace(Regex(";\\s*wv\\)"), ")").replace(Regex("\\sVersion/[\\d.]+"), "")

/** The same Chrome version on a Windows computer. */
internal fun desktopUserAgent(mobileUserAgent: String): String =
    mobileUserAgent
        .replaceFirst(Regex("\\([^)]*\\)"), "(Windows NT 10.0; Win64; x64)")
        .replace(" Mobile ", " ")

/**
 * Makes a WebView introduce itself as Chrome, in its User-Agent and in the Sec-CH-UA headers, and
 * not name this app in every request. Scripts cannot change these headers. Returns the User-Agent.
 */
@Suppress("DEPRECATION") // Older WebViews still send the name of the app.
internal fun WebSettings.identifyAsChrome(isDesktop: Boolean = false): String {
    val default = chromeUserAgent(WebSettings.getDefaultUserAgent(com.junkfood.seal.App.context))
    val userAgent = if (isDesktop) desktopUserAgent(default) else default
    userAgentString = userAgent
    if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
        runCatching {
                val current = WebSettingsCompat.getUserAgentMetadata(this)
                val brands =
                    current.brandVersionList.map { version ->
                        if (version.brand != "Android WebView") version
                        else
                            UserAgentMetadata.BrandVersion.Builder()
                                .setBrand("Google Chrome")
                                .setMajorVersion(version.majorVersion)
                                .setFullVersion(version.fullVersion.ifEmpty { version.majorVersion })
                                .build()
                    }
                val metadata =
                    UserAgentMetadata.Builder(current)
                        .setMobile(!isDesktop)
                        .setPlatform(if (isDesktop) "Windows" else "Android")
                if (brands.isNotEmpty()) metadata.setBrandVersionList(brands)
                if (isDesktop) metadata.setPlatformVersion("15.0.0").setModel("")
                WebSettingsCompat.setUserAgentMetadata(this, metadata.build())
            }
            .onFailure { Log.w(TAG, "Cannot change the Sec-CH-UA headers", it) }
    }
    if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
        WebSettingsCompat.setRequestedWithHeaderOriginAllowList(this, emptySet())
    }
    return userAgent
}
