package com.junkfood.seal.ui.page.browser

import android.net.Uri
import android.webkit.WebResourceResponse
import com.junkfood.seal.util.BROWSER_AD_BLOCK
import com.junkfood.seal.util.PreferenceUtil.getBoolean

/**
 * Blocks requests to well-known advertising networks. A short list of the hosts behind most ads,
 * pop-ups and fake "download" buttons, not a replacement for the large filter lists.
 */
internal object AdBlocker {
    private val adHosts =
        """
        doubleclick.net googlesyndication.com googleadservices.com adservice.google.com
        2mdn.net adnxs.com adsrvr.org amazon-adsystem.com criteo.com criteo.net rubiconproject.com
        pubmatic.com openx.net casalemedia.com indexww.com smartadserver.com adform.net
        advertising.com media.net taboola.com outbrain.com mgid.com revcontent.com zedo.com
        teads.tv yieldmo.com sharethrough.com 33across.com bidswitch.net lijit.com sovrn.com
        inmobi.com applovin.com unityads.unity3d.com vungle.com startappservice.com
        exoclick.com exosrv.com exdynsrv.com magsrv.com realsrv.com pemsrv.com tsyndicate.com
        trafficjunky.net trafficjunky.com trafficfactory.biz trafficstars.com
        adtng.com juicyads.com ero-advertising.com eroadvertising.com plugrush.com adxpansion.com
        vcmdiawe.com livejasmin.com chaturbate-ads.com
        popads.net popcash.net popmyads.com popunder.net propellerads.com propellerclick.com
        onclickads.net onclickalgo.com onclicksuper.com onclickperformance.com onclkds.com
        clickadu.com hilltopads.net hilltopads.com hilltopads.info ad-maven.com admaven.com
        adsterra.com adsterratech.com bellnewyork.org ardance.org highperformanceformat.com
        highperformancedisplayformat.com highperformancecpmgate.com profitabledisplaynetwork.com
        profitablegatecpm.com effectivegatecpm.com effectivecpmgate.com effectiveratecpm.com
        monetag.com adskeeper.com adskeeper.co.uk bidvertiser.com evadav.com galaksion.com
        richads.com rollerads.com zeropark.com adcash.com yllix.com mondiad.com a-ads.com
        coinzilla.com cointraffic.io twinrdengine.com twinrdengine.com.e9.setcache.com
        """
            .trim()
            .split(Regex("\\s+"))
            .toHashSet()

    /**
     * Pages on which nothing is blocked: the app's own site, which pays for its development with
     * ads, and YouTube, which stops playing when it notices a blocker.
     */
    private val allowedSites = setOf("sealplus.in", "youtube.com")

    private fun isHostOrParentIn(host: String, hosts: Set<String>): Boolean {
        var name = host.lowercase()
        while (name.contains('.')) {
            if (name in hosts) return true
            name = name.substringAfter('.')
        }
        return false
    }

    fun isAdHost(host: String): Boolean = isHostOrParentIn(host, adHosts)

    /** True when the page [pageUrl] may not load [url]. Safe to call from any thread. */
    fun isBlocked(url: String, pageUrl: String): Boolean {
        if (!isAdHost(Uri.parse(url).host.orEmpty()) || !BROWSER_AD_BLOCK.getBoolean()) return false
        val pageHost = Uri.parse(pageUrl).host.orEmpty()
        // The user may have opened the site of such a network on purpose.
        return !isAdHost(pageHost) && !isHostOrParentIn(pageHost, allowedSites)
    }

    /** What a page gets instead of an ad. */
    fun emptyResponse() = WebResourceResponse("text/plain", "utf-8", ByteArray(0).inputStream())
}
