package com.junkfood.seal.ui.page.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomePageHelpersTest {
    @Test
    fun errorSummary_showsTheErrorAndNotTheWarnings() {
        val output =
            "WARNING: [Instagram] x: No CSRF token set by Instagram API\n" +
                "ERROR: [Instagram] x: This content isn't available to everyone\n"
        assertEquals("[Instagram] x: This content isn't available to everyone", errorSummary(output))
    }

    @Test
    fun errorSummary_keepsMessagesOfTheAppItself() {
        assertEquals("Cookies setup failed", errorSummary("Cookies setup failed\n\nGo to Settings"))
        assertNull(errorSummary(null))
        assertNull(errorSummary("  \n"))
    }

    @Test
    fun urlFromInput_takesTheLinkOutOfASentence() {
        assertEquals("https://youtu.be/abc", urlFromInput("Look at this https://youtu.be/abc now"))
        assertEquals("https://e.com/a_(b)", urlFromInput(" https://e.com/a_(b) "))
        assertEquals("just text", urlFromInput("just text"))
    }
}
