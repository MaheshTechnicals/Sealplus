package com.junkfood.seal.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpTextTest {
    @Test
    fun sortingFields_acceptWhatPeoplePaste() {
        assertEquals("res:1080,fps", YtDlpText.sortingFields(" -S \"res:1080,fps\" "))
        assertTrue(YtDlpText.isSortingValid("-S res:1080"))
        assertTrue(YtDlpText.isSortingValid("+size,filesize~1G,codec:avc:m4a"))
        assertTrue(YtDlpText.isSortingValid(""))
        assertFalse(YtDlpText.isSortingValid("res 1080"))
    }

    @Test
    fun outputTemplate_needsCompleteFields() {
        assertTrue(YtDlpText.isTemplateValid("%(uploader)s - %(title).200B [%(id)s].%(ext)s"))
        assertTrue(YtDlpText.isTemplateValid("%(playlist_index)03d %(title)s"))
        assertFalse(YtDlpText.isTemplateValid("%(title)"))
        assertFalse(YtDlpText.isTemplateValid("%(title)s %(id"))
        assertFalse(YtDlpText.isTemplateValid("%(id)s"))
    }

    @Test
    fun subtitleLanguages_areRegularExpressions() {
        assertTrue(YtDlpText.isSubtitleLanguageValid("en.*,ja,-live_chat"))
        assertFalse(YtDlpText.isSubtitleLanguageValid("*"))
        assertFalse(YtDlpText.isSubtitleLanguageValid("en,["))
    }

    @Test
    fun sponsorBlock_dropsWhatCannotBeRemoved() {
        assertEquals("sponsor", YtDlpText.sponsorBlockCategories("sponsor,"))
        assertEquals("all,-filler", YtDlpText.sponsorBlockCategories("all, -filler, poi_highlight"))
        assertEquals("default", YtDlpText.sponsorBlockCategories("typo"))
    }
}
