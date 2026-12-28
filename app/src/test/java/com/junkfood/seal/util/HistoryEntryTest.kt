package com.junkfood.seal.util

import com.junkfood.seal.database.objects.DownloadedVideoInfo
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HistoryEntryTest {
    @Before fun useEnglish() = Locale.setDefault(Locale.ENGLISH)

    private fun file(id: Int, title: String, name: String, url: String = "https://a.b/1") =
        DownloadedVideoInfo().copy(id = id, videoTitle = title, videoPath = "/d/$name", videoUrl = url)

    @Test
    fun subtitlesOfOneVideoAreOneRow() {
        val entries =
            listOf(
                    file(9, "Song", "Song.mp3", "https://a.b/2"),
                    file(8, "Film (fr)", "Film.fr.vtt"),
                    file(7, "Film (en)", "Film.en.vtt"),
                    file(6, "Film", "Film.mp4"),
                    file(5, "Film (hi-orig)", "Film.hi-orig.vtt"),
                    file(4, "Other (en)", "Other.en.srt", "https://a.b/3"),
                )
                .toHistoryEntries()
        assertEquals(listOf(listOf(9), listOf(5, 7, 8), listOf(6), listOf(4)), entries.map { e -> e.items.map { it.id } })
        assertTrue(entries[1].isGroup)
        assertEquals("Film", entries[1].title)
        assertEquals(listOf("Hindi (Original)", "English", "French"), entries[1].names)
        // Alone, a subtitle stays as it was.
        assertFalse(entries[3].isGroup)
        assertEquals("Other (en)", entries[3].title)
        assertEquals(4, entries[3].key)
    }

    @Test
    fun aGroupKeepsItsKeyWhenItGrows() {
        val two = listOf(file(2, "Film (en)", "Film.en.vtt"), file(1, "Film (fr)", "Film.fr.vtt"))
        val three = listOf(file(3, "Film (de)", "Film.de.vtt")) + two
        assertEquals(two.toHistoryEntries().single().key, three.toHistoryEntries().single().key)
    }

    @Test
    fun theVideosOfAPlaylistStayApart() {
        val list = "https://a.b/list"
        val entries =
            listOf(
                    file(4, "One.en", "One.en.vtt", list),
                    file(3, "One.hi", "One.hi.vtt", list),
                    file(2, "Two.en", "Two.en.vtt", list),
                    file(1, "Two.hi", "Two.hi.vtt", list),
                )
                .toHistoryEntries()
        assertEquals(listOf("One", "Two"), entries.map { it.title })
    }

    @Test
    fun aSecondCopyHasTheNameOfItsLanguage() {
        assertEquals("English", languageOfSubtitle("en (1)"))
        assertEquals("Hindi (Original)", languageOfSubtitle("hi-orig (2)"))
        assertEquals("Portuguese (Brazil)", languageOfSubtitle("pt-BR"))
        val entry = listOf(file(2, "Film (en (1))", "Film.en (1).srt"), file(1, "Film (en)", "Film.en.vtt")).toHistoryEntries().single()
        assertEquals("Film", entry.title)
    }
}
