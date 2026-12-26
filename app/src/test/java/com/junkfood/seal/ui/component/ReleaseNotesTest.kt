package com.junkfood.seal.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {
    private val notes =
        releaseNotes(
            """
            ## ✨ Seal Plus v3.2.0 - In-App Browser

            ---

            ### 🌐 In-App Browser

            * **Smart File Names** — Downloads get the title of the page
            - See [CHANGELOG.md](https://example.com/CHANGELOG.md) for more

            ### 📦 Installation

            - **Universal APK**: Works on all devices
            ---
            Commit: 95e34650
            """
                .trimIndent()
        )

    @Test
    fun `marks are gone and the text stays`() {
        assertTrue(notes.text.startsWith("In-App Browser"))
        assertTrue(notes.text.contains("•  Smart File Names — Downloads get the title of the page"))
        assertTrue(notes.text.contains("•  See CHANGELOG.md for more"))
        assertFalse(notes.text.contains("**") || notes.text.contains("#") || notes.text.contains("]("))
    }

    @Test
    fun `the title and what is about the files is left out`() {
        listOf("v3.2.0", "Universal", "Commit", "---").forEach { assertFalse(it, notes.text.contains(it)) }
    }

    @Test
    fun `names are bold`() {
        assertEquals(
            listOf("In-App Browser", "Smart File Names"),
            notes.spanStyles.map { notes.text.substring(it.start, it.end) },
        )
    }

    @Test
    fun `plain text is not changed`() {
        assertEquals("Bug fixes", releaseNotes("Bug fixes").text)
        assertEquals("", releaseNotes("").text)
    }

    @Test
    fun `only the title is left out, not other headings`() {
        val text = releaseNotes("## Fixes\n* One\n## Installation of updates\n* Two").text
        assertFalse(text.contains("Fixes"))
        assertTrue(text.contains("Installation of updates") && text.contains("Two"))
    }
}
