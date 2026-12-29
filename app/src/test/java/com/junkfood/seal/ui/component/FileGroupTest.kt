package com.junkfood.seal.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileGroupTest {
    @Test
    fun aGroupOpensFromTheTopOn() {
        assertEquals(0f, visiblePartOfRow(0, count = 4, openness = 0f), 0f)
        assertEquals(1f, visiblePartOfRow(0, count = 4, openness = 0.5f), 0f)
        assertEquals(0.5f, visiblePartOfRow(2, count = 4, openness = 0.625f), 0.001f)
        assertEquals(0f, visiblePartOfRow(3, count = 4, openness = 0.5f), 0f)
        // Far below the screen, but there when it is open.
        assertEquals(0f, visiblePartOfRow(400, count = 1000, openness = 0.99f), 0f)
        assertEquals(1f, visiblePartOfRow(400, count = 1000, openness = 1f), 0f)
    }

    @Test
    fun onlyTheVisibleRowsAreMadeWhileItMoves() {
        assertEquals(0, rowsWhileMoving(0f))
        assertEquals(2, rowsWhileMoving(0.01f))
        assertTrue(rowsWhileMoving(1f) <= 20)
        // Every row that is partly visible is there.
        for (percent in 1..99) {
            val openness = percent / 100f
            val rows = rowsWhileMoving(openness)
            assertEquals(0f, visiblePartOfRow(rows, count = 1000, openness = openness), 0f)
        }
    }
}
