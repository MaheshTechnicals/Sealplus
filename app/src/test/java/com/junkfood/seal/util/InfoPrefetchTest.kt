package com.junkfood.seal.util

import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class InfoPrefetchTest {
    @get:Rule val folder = TemporaryFolder()

    private var time = 1_000L
    private val prefetch by lazy { InfoPrefetch(folder.root) { time } }
    private val options = listOf("--no-playlist")
    private val choice = listOf("-S", "res")

    private fun find(url: String = "a", options: List<String> = this.options) =
        prefetch.find(url, options)?.file?.readText()

    @Test
    fun aLinkIsReadOnlyOnce() {
        var count = 0
        repeat(3) { prefetch.start("a", options, choice) { "{${++count}}" } }
        assertEquals("{1}", find())
        assertNull(find(url = "b"))
        // With cookies, for example, a site can answer something else.
        assertNull(find(options = options + "-4"))
    }

    @Test
    fun aFailureIsNotKept() {
        prefetch.start("a", options, choice) { error("no network") }
        assertNull(find())
        prefetch.start("a", options, choice) { "{}" }
        assertEquals("{}", find())
    }

    @Test
    fun oldLinksAreReadAgain() {
        prefetch.start("a", options, choice) { "{}" }
        time += 6 * 60 * 1000L
        assertNull(find())
    }

    @Test
    fun waitsForALinkThatIsBeingRead() {
        val isStarted = CountDownLatch(1)
        val mayEnd = CountDownLatch(1)
        thread {
            prefetch.start("a", options, choice) {
                isStarted.countDown()
                mayEnd.await()
                "{late}"
            }
        }
        isStarted.await()
        thread {
            Thread.sleep(50)
            mayEnd.countDown()
        }
        assertEquals("{late}", find())
    }
}
