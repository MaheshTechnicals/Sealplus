package com.junkfood.seal.ui.page.browser

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserTabsTest {
    private var time = 0L
    private val way = WayBack<String> { time }

    private fun step(page: String, after: Long) {
        time += after
        way.step { page }
    }

    @Test
    fun whoLeavesWithSeveralStepsFindsThePageAgain() {
        step("video", after = 60_000)
        step("search", after = 700)
        step("start", after = 700)
        time += 700
        assertEquals("video", way.end())
        // Only once.
        assertNull(way.end())
    }

    @Test
    fun whoStaysOnAnEarlierPageMeansThatOne() {
        step("video", after = 60_000)
        time += 20_000 // reads the page before it, and leaves
        assertNull(way.end())
        step("video", after = 60_000)
        step("list", after = 20_000)
        time += 500
        assertEquals("list", way.end())
    }

    private fun tab(url: String) = SavedTabs.Tab(url)

    @Test
    fun theShownTabIsFoundAgain() {
        val tabs = SavedTabs(listOf(tab("about:blank"), tab("https://a.com"), tab("https://b.com")), shown = 2)
        assertEquals(SavedTabs(listOf(tab("https://a.com"), tab("https://b.com")), shown = 1), tabs.usable())
        assertEquals(0, tabs.copy(shown = 0).usable().shown)
        assertEquals(SavedTabs(), SavedTabs().usable())
    }

    @Test
    fun tabsAreTheSameAfterTheyWereSaved() {
        val tabs = SavedTabs(listOf(SavedTabs.Tab("https://a.com", "A", isDesktop = true), tab("https://b.com")), shown = 1)
        assertEquals(tabs, Json.decodeFromString<SavedTabs>(Json.encodeToString(tabs)))
    }

    @Test
    fun tooManyTabsAndEndlessAddressesAreNotKept() {
        val many = SavedTabs(List(150) { tab("https://a.com/$it") }, shown = 149).usable()
        assertEquals(100, many.tabs.size)
        assertEquals("https://a.com/149", many.tabs[many.shown].url)
        assertEquals(emptyList<Any>(), SavedTabs(listOf(tab("https://a.com/" + "x".repeat(9000)))).usable().tabs)
    }
}
