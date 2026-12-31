package com.junkfood.seal.util

import com.junkfood.seal.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortSizeTest {
    private fun text(bytes: Long): String {
        val (textId, value, digits) = shortSize(bytes)
        val unit = mapOf(R.string.filesize_kb to "KB", R.string.filesize_mb to "MB", R.string.filesize_gb to "GB")[textId]
        return "%.${digits}f ".format(java.util.Locale.US, value) + unit
    }

    /** The same numbers that other download managers show for these files. */
    @Test
    fun aMegabyteHas1024Kilobytes() {
        assertEquals("1.31 GB", text(1_406_600_000))
        assertEquals("656 MB", text(688_285_286))
        assertEquals("59.2 MB", text(62_075_700))
        assertEquals("213 KB", text(218_419))
        assertEquals("1.0 MB", text(1024 * 1024))
        assertEquals("1.00 GB", text(1024L * 1024 * 1024))
    }

    @Test
    fun smallAndEmptyFiles() {
        assertEquals("1 KB", text(12))
        assertEquals("1023 KB", text(1023 * 1024))
        assertEquals("0.0 MB", text(0))
    }
}
