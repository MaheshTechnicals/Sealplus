package com.junkfood.seal.util

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionLimitTest {
    @Test
    fun aLimitIsPassedOnAndAutomaticBeginsWithMore() {
        assertEquals(1, DownloadUtil.connectionsOf(1))
        assertEquals(8, DownloadUtil.connectionsOf(8))
        assertEquals(DownloadUtil.CONNECTIONS_AT_FIRST, DownloadUtil.connectionsOf(0))
    }

    @Test
    fun theScriptTakesEverythingBelowAutomaticAsALimit() {
        val script = File("src/main/assets/fast_ytdlp.py").readText()
        assertTrue("threads if threads < ${DownloadUtil.CONNECTIONS_AT_FIRST} else" in script)
    }
}
