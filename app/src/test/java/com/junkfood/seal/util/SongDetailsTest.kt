package com.junkfood.seal.util

import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SongDetailsTest {
    @get:Rule val folder = TemporaryFolder()

    private fun check(name: String, channel: String, title: String, artist: String) =
        assertEquals(name, title to artist, SongNames.of(name, channel))

    @Test
    fun theNameOfAVideoBecomesTitleAndArtist() {
        check("Ed Sheeran - Shape of You (Official Music Video)", "Ed Sheeran", "Shape of You", "Ed Sheeran")
        check("Adele - Hello (Official Music Video) [4K]", "AdeleVEVO", "Hello", "Adele")
        check("Coldplay – Yellow [Official Video] HD", "Coldplay Official", "Yellow", "Coldplay")
        check("The Weeknd - Blinding Lights (Official Audio)", "TheWeekndVEVO", "Blinding Lights", "The Weeknd")
        check("Despacito ft. Daddy Yankee (Video Oficial)", "LuisFonsiVEVO", "Despacito ft. Daddy Yankee", "Luis Fonsi")
        check("Travis Scott - goosebumps (prod. by Cardo) Lyrics", "Some Lyrics", "goosebumps", "Travis Scott")
        check("Drake - Nonstop [Prod. Tay Keith]", "Drake", "Nonstop", "Drake")
        check("Queen - Bohemian Rhapsody | Official Video", "Queen Official", "Bohemian Rhapsody", "Queen")
        check("Song Name Official Lyric Video", "My Band - Topic", "Song Name", "My Band")
        check("Shakira - Waka Waka (Official Video) #shakira #music", "Shakira", "Waka Waka", "Shakira")
    }

    @Test
    fun filmSongsLoseTheirCredits() {
        check("Full Video: Kesariya | Brahmastra | Ranbir Kapoor | Pritam | Arijit Singh", "Sony Music India", "Kesariya", "Sony Music India")
        check("Lyrical: Tum Hi Ho | Aashiqui 2 | Aditya Roy Kapur | Mithoon", "T-Series", "Tum Hi Ho", "T-Series")
        check("LYRICAL VIDEO: Raabta", "T-Series", "Raabta", "T-Series")
        check("New Song 2026 | New Hindi Song | Fariyad | Official Music Video | A Singer | New Song", "A Singer", "Fariyad", "A Singer")
        check("#Video | Ae Raja | #Some One | Another One | New Bhojpuri Song", "Films", "Ae Raja", "Films")
        check("Bigul (Official Video) R Nait | Deepak Dhillon | Isha Sharma | Latest Punjabi Songs 2026", "R Nait", "Bigul", "R Nait")
        check("Muntazir (Music Video) Kaifi Khalil | Feat. Kinza Hashmi | Latest Song 2026", "Kaifi Khalil", "Muntazir Feat. Kinza Hashmi", "Kaifi Khalil")
        check("Ankhiyon Se 8K Video Song | Film | Actor | Singer", "T-Series", "Ankhiyon Se", "T-Series")
        check("#Shorts | #Some One | Ae Raja | Bhojpuri Song", "Films", "Ae Raja", "Films")
        check("Aaja Sohniya (4K Music Video) | Singer One, Singer Two | Latest Punjabi Song", "Label", "Aaja Sohniya", "Label")
        check("DESIRE - Official Music Video | JalRaj | New Hindi Song 2026", "JalRaj", "DESIRE", "JalRaj")
        check("OutStation - Dilhaara (Official Music Video) | New Song 2026", "OutStation ", "Dilhaara", "OutStation")
    }

    @Test
    fun anotherRecordingStaysOne() {
        check("Adele - Hello (Live at the NRJ Awards)", "Adele", "Hello (Live at the NRJ Awards)", "Adele")
        check("Nirvana - Lithium (Official Live Video)", "Nirvana", "Lithium (Live)", "Nirvana")
        check("Dua Lipa - Levitating (feat. DaBaby) [Official Music Video]", "Dua Lipa", "Levitating (feat. DaBaby)", "Dua Lipa")
        check("Alan Walker - Faded (Remix)", "NCS", "Faded (Remix)", "Alan Walker")
        check("Song (Slowed + Reverb)", "Chill", "Song (Slowed + Reverb)", "Chill")
        check("Eagles - Hotel California (2013 Remaster)", "Eagles", "Hotel California (2013 Remaster)", "Eagles")
    }

    @Test
    fun namesThatAreAlreadyGoodStay() {
        check("Shape of You", "Ed Sheeran - Topic", "Shape of You", "Ed Sheeran")
        check("Jay-Z - 99 Problems", "JAY-Z", "99 Problems", "Jay-Z")
        check("The Buggles - Video Killed the Radio Star", "The Buggles", "Video Killed the Radio Star", "The Buggles")
        check("Video Games", "Lana Del Rey", "Video Games", "Lana Del Rey")
        check("Madonna - Music", "Madonna", "Music", "Madonna")
        check("India.Arie - Video", "India.Arie", "Video", "India.Arie")
        check("Don't Stop 'Til You Get Enough", "Michael Jackson", "Don't Stop 'Til You Get Enough", "Michael Jackson")
        check("How I built a house", "Some Guy", "How I built a house", "Some Guy")
        check("(Official Video)", "Someone", "(Official Video)", "Someone")
        check("", "", "", "")
    }

    @Test
    fun otherOrdersAreUnderstood() {
        check("Hello - Adele", "Adele", "Hello", "Adele")
        check("BTS (방탄소년단) 'Dynamite' Official MV", "HYBE LABELS", "Dynamite", "BTS (방탄소년단)")
        check("NewJeans (뉴진스) 'OMG' Official MV (Performance ver.1)", "HYBE LABELS", "OMG (Performance ver.1)", "NewJeans (뉴진스)")
        check("ATEEZ(에이티즈) - 'BAD (Japanese Ver.)' Official MV", "KQ", "BAD (Japanese Ver.)", "ATEEZ(에이티즈)")
        check("TWICE \"What is Love?\" M/V", "JYP", "What is Love?", "TWICE")
        check("I Want 'It' That Way", "A Band", "I Want 'It' That Way", "A Band")
        check("Dua Lipa - Levitating [Official Video] feat. DaBaby", "Dua Lipa", "Levitating feat. DaBaby", "Dua Lipa")
        check("YOASOBI「アイドル」 Official Music Video", "Ayase / YOASOBI", "YOASOBI「アイドル」", "Ayase / YOASOBI")
        check("【MV】Song", "Band", "Song", "Band")
    }

    @Test
    fun aSiteThatKnowsTheSongIsRight() {
        val info = VideoInfo(title = "x (Official Video)", uploader = "Label", track = "Real", artist = "Her", album = "Disc")
        assertEquals(SongDetails("Real", "Her", "Disc"), SongDetails.of(info))
        assertEquals("Her - Real", SongDetails.of(info).fileTitle)
        assertEquals("x (Official Video)", SongDetails.asOnSite(info).title)
    }

    @Test
    fun theFileNameFollowsTheTemplate() {
        val song = SongDetails("Hello", "Adele")
        assertEquals(mapOf("title" to "Adele - Hello"), song.fieldsFor("%(title).200B.%(ext)s"))
        assertEquals(
            mapOf("title" to "Hello", "uploader" to "Adele"),
            song.fieldsFor("%(uploader)s - %(title)s.%(ext)s"),
        )
        assertEquals(
            mapOf("title" to "Hello", "artist" to "Adele", "uploader" to "Adele", "album" to "Hello"),
            song.fieldsFor("%(artist,uploader)s/%(album)s/%(title)s.%(ext)s"),
        )
        assertEquals(mapOf("title" to "Hello"), SongDetails("Hello").fieldsFor("%(uploader)s %(title)s"))
    }

    @Test
    fun theIdIsOnlyNeededForASecondFile() {
        val song = SongDetails("Hello: Live?", "Adele")
        val withId = DownloadUtil.OUTPUT_TEMPLATE_ID
        fun template(task: String, template: String = withId) =
            DownloadUtil.songTemplate(template, song, folder.root, task)
        assertEquals(DownloadUtil.OUTPUT_TEMPLATE_DEFAULT, template("one"))
        // The same download again, for example after a pause
        assertEquals(DownloadUtil.OUTPUT_TEMPLATE_DEFAULT, template("one"))
        // Another one that is not finished yet
        assertEquals(withId, template("two"))
        // yt-dlp has its own signs for those that a file name cannot have.
        folder.newFile("Adele - Hello： Live？.opus")
        assertEquals(withId, template("one"))
        assertEquals("%(uploader)s/$withId", template("one", "%(uploader)s/$withId"))
        assertEquals("%(title)s.%(ext)s", template("three", "%(title)s.%(ext)s"))
    }

    @Test
    fun onlySoundFilesGetNames() {
        val info = VideoInfo(title = "Adele - Hello (Official Video)", uploader = "Adele")
        val settings = DownloadPreferences.EMPTY.copy(extractAudio = true)
        assertNull(settings.songOf(info))
        assertEquals("Hello", settings.copy(cleanSongNames = true).songOf(info)?.title)
        assertNull(settings.copy(cleanSongNames = true, extractAudio = false).songOf(info))
        val own = SongDetails("Mine", "Me")
        assertEquals(own, settings.copy(cleanSongNames = true, song = own).songOf(info))
        assertEquals("Mine" to "Me", info.withSong(own).run { title to uploader })
        assertEquals("Adele", info.withSong(SongDetails("Mine")).uploader)
        val picture = folder.newFile("cover.jpg").path
        val withCover = own.copy(cover = SongDetails.Cover.Own, ownCover = picture)
        assertEquals("file://$picture", info.withSong(withCover).thumbnail)
        // A picture that is gone is not waited for.
        assertEquals(SongDetails.Cover.Original, own.copy(cover = SongDetails.Cover.Own, ownCover = "/no").usableCover)
    }
}
