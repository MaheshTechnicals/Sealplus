package com.junkfood.seal.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandLogsTest {
    @Test
    fun eachCommandHasItsOwnLog() {
        CommandLogs.add("a", "[generic] Extracting URL")
        CommandLogs.add("a", "  ")
        CommandLogs.add("a", "[download] 100%\n")
        CommandLogs.add("b", "other")
        assertEquals("[generic] Extracting URL\n[download] 100%\n", CommandLogs["a"])
        // The answer of yt-dlp replaces the lines, but an empty one does not.
        CommandLogs.finish("a", "\n")
        assertEquals("[generic] Extracting URL\n[download] 100%\n", CommandLogs["a"])
        CommandLogs.finish("a", "all of it")
        assertEquals("all of it", CommandLogs["a"])
        CommandLogs.clear("a")
        assertEquals("", CommandLogs["a"])
        assertEquals("other\n", CommandLogs["b"])
    }

    @Test
    fun aLongLogKeepsItsEnd() {
        repeat(3) { CommandLogs.add("long", "$it".repeat(CommandLogs.MAX_LENGTH / 2)) }
        assertEquals(CommandLogs.MAX_LENGTH, CommandLogs["long"].length)
        assertTrue(CommandLogs["long"].endsWith("2\n"))
    }
}
