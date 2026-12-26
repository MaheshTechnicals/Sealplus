package com.junkfood.seal.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Colors after an update from 3.2.0 or older. */
class SealColorsTest {
    @Test
    fun `who never chose anything gets the new look`() {
        assertTrue(hadSealColors(isGradientOn = true, hasChosenColors = false, isAlwaysDark = true))
        assertTrue(hadSealColors(isGradientOn = true, hasChosenColors = false, isAlwaysDark = false))
    }

    @Test
    fun `chosen colors of a light theme stay`() {
        assertFalse(hadSealColors(isGradientOn = true, hasChosenColors = true, isAlwaysDark = false))
    }

    @Test
    fun `who had turned the purple theme off keeps the own colors`() {
        assertFalse(hadSealColors(isGradientOn = false, hasChosenColors = true, isAlwaysDark = true))
        assertFalse(hadSealColors(isGradientOn = false, hasChosenColors = false, isAlwaysDark = false))
    }

    @Test
    fun `colors that the purple theme had hidden do not come back by surprise`() {
        assertTrue(hadSealColors(isGradientOn = true, hasChosenColors = true, isAlwaysDark = true))
    }
}
