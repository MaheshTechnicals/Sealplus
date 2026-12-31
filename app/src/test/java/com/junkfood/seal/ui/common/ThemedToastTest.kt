package com.junkfood.seal.ui.common

import com.junkfood.seal.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemedToastTest {
    @Test
    fun `a long message stays longer, but never for ever`() {
        val short = toastDuration("Copied")
        val long = toastDuration("Downloads are restricted to WiFi only. Please connect to WiFi.")
        assertEquals(2200L, short)
        assertTrue(long > short)
        assertEquals(5000L, toastDuration("x".repeat(500)))
    }

    @Test
    fun `the icon tells whether it worked`() {
        assertEquals(ToastKind.Success, toastKindOf(R.string.link_copied))
        assertEquals(ToastKind.Error, toastKindOf(R.string.file_unavailable))
        assertEquals(ToastKind.Info, toastKindOf(R.string.fetching_playlist_info))
    }
}
