package com.junkfood.seal.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxySwitchTest {
    private fun proxy(id: String, country: String, works: Boolean = true, millis: Long = 100) =
        SavedProxy(ProxyAddress(false, id, 80), id = id, country = country, works = works, millis = millis)

    private fun idsFor(broken: SavedProxy, vararg others: SavedProxy) =
        replacementsFor(broken, listOf(broken) + others).map { group -> group.map { it.id } }

    @Test
    fun aBrokenProxyIsReplacedByOneInTheSameCountry() {
        val broken = proxy("us1", "US")
        assertEquals(
            listOf(listOf("us3", "us2", "us4"), listOf("jp", "de")),
            idsFor(
                broken,
                proxy("de", "DE", millis = 300),
                proxy("us2", "US", millis = 200),
                proxy("us4", "US", works = false, millis = 0),
                proxy("us3", "US", millis = 100),
                proxy("jp", "JP", millis = 200),
            ),
        )
    }

    @Test
    fun withoutACountryAllAreTheSame() {
        assertEquals(
            listOf(emptyList(), listOf("de", "new")),
            idsFor(proxy("x", ""), proxy("new", "", works = false, millis = 0), proxy("de", "DE")),
        )
        assertEquals(listOf(emptyList<String>(), emptyList()), idsFor(proxy("only", "US")))
    }

    @Test
    fun aLongListDoesNotTakeForever() {
        val many = List(80) { proxy("p$it", "US", works = it == 70) }
        val group = replacementsFor(proxy("us1", "US"), many).first()
        assertEquals(15, group.size)
        assertEquals("p70", group.first().id)
        assertTrue(group.none { it.id == "us1" })
    }
}
