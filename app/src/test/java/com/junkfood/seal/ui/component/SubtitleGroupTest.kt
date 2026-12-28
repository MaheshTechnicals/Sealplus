package com.junkfood.seal.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleGroupTest {
    @Test
    fun rowsComeAndGoAFewAtATime() {
        assertEquals(12, rowsAfterFrame(8, isOpen = true))
        assertEquals(45, rowsAfterFrame(49, isOpen = false))
        assertEquals(8, rowsAfterFrame(9, isOpen = false))
        // A short list keeps its rows until it is closed.
        assertEquals(8, rowsAfterFrame(8, isOpen = false))
        assertEquals(3, rowsAfterFrame(3, isOpen = false))
        assertEquals(0, rowsAfterFrame(0, isOpen = false))
    }
}
