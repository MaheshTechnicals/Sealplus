package com.junkfood.seal.util

import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNetworkTest {
    @Test
    fun theNameSaysThatItIsAtHome() {
        listOf("192.168.1.10", "10.0.2.2", "172.16.0.1", "172.31.255.1", "169.254.1.1", "nas", "nas.local", "jellyfin.lan", "pi.home.arpa", "fd12:3456::1", "fe80::1")
            .forEach { assertTrue(it, LocalNetwork.isHomeName(it)) }
    }

    @Test
    fun addressesOnTheInternetNeedNothing() {
        listOf("example.com", "172.32.0.1", "172.15.0.1", "100.1.2.3", "11.0.0.1", "192.169.1.1", "10tv.com", "10.com", "local.com", "2606:4700::1", "fe.com")
            .forEach { assertFalse(it, LocalNetwork.isHomeName(it)) }
    }

    @Test
    fun aProgramOnThePhoneIsNotInTheNetwork() {
        listOf("localhost", "127.0.0.1", "127.8.8.8", "::1", "app.localhost").forEach {
            assertTrue(it, LocalNetwork.isThisPhone(it))
            assertFalse(it, LocalNetwork.isHomeName(it))
        }
        assertFalse(LocalNetwork.isThisPhone("127.example.com"))
    }

    @Test
    fun aNameCanLeadHome() {
        // Written as numbers, none of them is looked up.
        fun isHome(address: String) = LocalNetwork.isHomeAddress(InetAddress.getByName(address))
        val home = listOf("192.168.1.10", "10.1.1.1", "172.20.1.1", "169.254.3.4", "100.64.0.1", "100.127.255.1", "fd00::1", "fc12::1", "fe80::1")
        assertEquals(home, home.filter(::isHome))
        val internet = listOf("8.8.8.8", "100.63.0.1", "100.128.0.1", "172.32.0.1", "2606:4700::1", "127.0.0.1")
        assertEquals(emptyList<String>(), internet.filter(::isHome))
    }

    @Test
    fun theFailedDownloadSaysWhatIsMissing() {
        assertEquals(SiteAccess.Need.HomeNetwork, SiteAccess.needOf(LocalNetwork.REFUSED, "http://192.168.1.10/v.mp4"))
        // A proxy or an account would not help.
        assertFalse(SiteAccess.Need.HomeNetwork.isAboutProxy || SiteAccess.Need.HomeNetwork.isAboutSignIn)
    }
}
