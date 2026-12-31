package com.junkfood.seal.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CountryAccessTest {
    private val blocked =
        "ERROR: [youtube] abc: The uploader has not made this video available in your country\n" +
            "This video is available in United States, Canada.\n" +
            "You might want to use a VPN or a proxy server (with --proxy) to workaround."

    @Test
    fun blockedVideosAreRecognised() {
        listOf(
                blocked,
                "ERROR: [youtube] x: Video unavailable. This video contains content from SME, who has blocked it in your country on copyright grounds",
                "ERROR: [generic] Unable to download webpage: HTTP Error 451: Unavailable For Legal Reasons",
                "ERROR: [TikTok] 1: Your IP address is blocked from accessing this post",
                "ERROR: [TikTok] 7106594312292453675: Unexpected response from webpage request",
                "ERROR: [x] 1: This content is not available from your location",
                "ERROR: [x] 1: This video is geo-restricted",
            )
            .forEach { assertTrue(it, CountryAccess.isBlocked(it)) }
        listOf(
                null,
                "ERROR: unable to download video data: HTTP Error 403: Forbidden",
                "ERROR: [youtube] x: Video unavailable. This video is private",
                "ERROR: [youtube] x: Requested format is not available",
            )
            .forEach { assertFalse(it.orEmpty(), CountryAccess.isBlocked(it)) }
    }

    @Test
    fun theCountriesAreNamedWhenTheyAreFew() {
        assertEquals("United States, Canada", CountryAccess.countriesIn(blocked))
        assertNull(CountryAccess.countriesIn("This video is available in " + List(40) { "Country" }.joinToString() + "."))
        assertNull(CountryAccess.countriesIn("ERROR: something else"))
        assertEquals(SiteAccess.Need.OtherCountry, SiteAccess.needOf(blocked))
    }

    @Test
    fun aBrokenProxyIsRecognised() {
        listOf(
                "ERROR: [x] a: Unable to download webpage: HTTP Error 407: Proxy Authentication Required",
                "ERROR: [x] a: Unable to download webpage: ('Unable to connect to proxy', NewConnectionError(\"\"))",
                "ERROR: [x] a: Unable to download webpage: SocksHTTPConnection(host='a.com', port=80): Failed to establish a new connection: [Errno 111] Connection refused",
                "ERROR: [x] a: ('[Errno 1] general SOCKS server failure', Socks5Error(1, 'general SOCKS server failure'))",
            )
            .forEach { assertEquals(it, SiteAccess.Need.WorkingProxy, SiteAccess.needOf(it)) }
        assertNull(SiteAccess.needOf("ERROR: [x] a: Unable to download webpage: Connection refused"))
        assertTrue(CountryAccess.isRefusedByProxy("HTTP Error 407: Proxy Authentication Required"))
        assertTrue(CountryAccess.isRefusedByProxy("('Unable to connect to proxy', OSError('Tunnel connection failed: 407 Proxy Authentication Required'))"))
        assertFalse(CountryAccess.isRefusedByProxy("('Unable to connect to proxy', NewConnectionError('Connection refused'))"))
    }

    @Test
    fun aProxyThatHangsUpIsNoticed() {
        listOf(
                "ERROR: [archive.org] x: Unable to download webpage: ('Connection aborted.', RemoteDisconnected('Remote end closed connection without response'))",
                "ERROR: [x] a: Unable to download webpage: The read operation timed out",
                "ERROR: unable to download video data: [Errno 104] Connection reset by peer",
            )
            .forEach { assertTrue(it, CountryAccess.isUnreachable(it)) }
        assertFalse(CountryAccess.isUnreachable("ERROR: unable to download video data: HTTP Error 403: Forbidden"))
        assertFalse(CountryAccess.isUnreachable(null))
    }

    @Test
    fun theCountryOfAProxyIsRead() {
        assertEquals("JP", CountryAccess.countryIn("fl=1\nip=1.2.3.4\nloc=JP\ntls=TLSv1.3\n"))
        assertNull(CountryAccess.countryIn("<html>blocked</html>"))
        assertEquals("Japan", SavedProxy.countryNameOf("JP"))
        assertEquals("🇯🇵", proxy("JP").flag)
        assertEquals("🌐", proxy("").flag)
    }

    private fun proxy(country: String, works: Boolean = true, host: String = "h$country") =
        SavedProxy(ProxyAddress(false, host, 80), id = "$host-$country", country = country, works = works)

    @Test
    fun aProxyFromTheRightCountryIsTaken() {
        val germany = proxy("DE")
        val canada = proxy("CA")
        val brokenUs = proxy("US", works = false)
        val all = listOf(germany, brokenUs, canada)
        // Available in the United States and Canada: the one that works.
        assertEquals(canada, CountryAccess.bestOf(all, "DE", blocked))
        assertEquals(brokenUs, CountryAccess.bestOf(listOf(germany, brokenUs), "DE", blocked))
        // One from another country cannot help, but one that was never tested might.
        assertNull(CountryAccess.bestOf(listOf(germany), "DE", blocked))
        val unknown = proxy("", works = false)
        assertEquals(unknown, CountryAccess.bestOf(listOf(germany, unknown), "DE", blocked))
        // The faster one of two.
        val slowCanada = proxy("CA", host = "slow").copy(millis = 900)
        assertEquals(canada, CountryAccess.bestOf(listOf(slowCanada, canada), "DE", blocked))
        // The site does not say where it is available: the country that the user has chosen.
        assertEquals(slowCanada, CountryAccess.bestOf(listOf(germany, slowCanada), "CA", "geo-restricted"))
        assertEquals(germany, CountryAccess.bestOf(listOf(slowCanada, germany), "", "geo-restricted"))
        // Nobody waits for one that is broken, unless all are.
        assertEquals(canada, CountryAccess.bestOf(listOf(brokenUs, canada), "US", "geo-restricted"))
        assertEquals(brokenUs, CountryAccess.bestOf(listOf(brokenUs), "US", "geo-restricted"))
        assertNull(CountryAccess.bestOf(emptyList(), "US", "geo-restricted"))
    }

    @Test
    fun theListOfAProviderIsRead() {
        val text = "# my list\r\n1.2.3.4:6540:me:secret\r\n\r\n5.6.7.8:80\nsocks5://9.9.9.9:1080\nnot a proxy\n5.6.7.8:80\n"
        assertEquals(
            listOf("http://me:secret@1.2.3.4:6540", "http://5.6.7.8:80", "socks5h://9.9.9.9:1080"),
            CountryAccess.readList(text, isSocks = false).map { it.url },
        )
        assertTrue(CountryAccess.readList("1.2.3.4:80", isSocks = true).single().isSocks)
        assertEquals(emptyList<Any>(), CountryAccess.readList("<html></html>", isSocks = false))
    }

    @Test
    fun theSameProxyIsNotKeptTwice() {
        val first = proxy("DE")
        val list = CountryAccess.run { listOf(first).with(first.copy(id = "other", country = "FR")) }
        assertEquals(listOf(first.copy(country = "FR")), list)
        val renamed = CountryAccess.run { list.with(first.copy(address = first.address.copy(port = 81))) }
        assertEquals(81, renamed.single().address.port)
    }

    @Test
    fun allWaysToWriteAProxyAreUnderstood() {
        assertEquals("http://1.2.3.4:8080", ProxyAddress.parse(" 1.2.3.4:8080 ")?.url)
        assertEquals("http://us.example.com:80", ProxyAddress.parse("HTTP://us.example.com:80/")?.url)
        assertEquals("socks5h://host:1080", ProxyAddress.parse("socks5://host:1080")?.url)
        val account = ProxyAddress(isSocks = false, "host.example", 8000, "me", "p@s:s")
        assertEquals("http://me:p%40s%3As@host.example:8000", account.url)
        assertEquals(account, ProxyAddress.parse(account.url))
        assertEquals(account, ProxyAddress.parse("host.example:8000:me:p@s:s"))
        assertEquals("socks5h://me:a%25b@1.2.3.4:1080", ProxyAddress.parse("socks5://1.2.3.4:1080:me:a%b")?.url)
        assertEquals("me-country-us", ProxyAddress.parse("host:1:me-country-us:pass")?.user)
        assertEquals("100%", ProxyAddress.parse("http://me:100%@host:1")?.password)
        assertEquals("socks5h://[2001:db8::1]:1080", ProxyAddress.parse("socks5://[2001:db8::1]:1080")?.url)
    }

    @Test
    fun otherTextIsNoProxy() {
        listOf("", "host", "host:", "host:0", "host:99999", "https://host:443", "ftp://host:1", "a b:80", "http://")
            .forEach { assertNull(it, ProxyAddress.parse(it)) }
    }

    @Test
    fun theAccountOfAProxyIsNotInTheLog() {
        assertEquals(
            listOf("--proxy", "***", "https://a.com"),
            SiteAccess.withoutSecrets(listOf("--proxy", "http://me:secret@host:1", "https://a.com")),
        )
    }
}
