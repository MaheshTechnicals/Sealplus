package com.junkfood.seal.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FindUrlsTest {
    private fun assertFound(url: String, text: String = "Look at this $url now") =
        assertEquals(listOf(url), findURLsFromString(text))

    @Test
    fun linksOfAllLanguagesAreComplete() {
        assertFound("https://life.ru/t/новости/213035")
        assertFound("https://www.nicovideo.jp/tag/ドキュメンタリー")
        assertFound("https://hi.example.com/वीडियो/१२३?q=गाना")
        assertFound("https://www.пример.рф/видео")
        assertFound("https://user:pass@example.com:8080/a?b=c&d[e]=f#g=h:1")
        assertFound("http://www.empflix.com/videos/[AROMA][ARMD-718]-Aoi-Yoshino-25826.html")
        assertFound("http://www.20min.ch/videoplayer.html?params=client@twentyDE|videoId@523629")
        assertFound("https://www.retrocrush.tv/details/1/Space-Adventure-COBRA-(Original-Japanese)")
    }

    @Test
    fun theTextAroundIsNotPartOfTheLink() {
        val url = "https://example.com/watch?v=abc"
        for (text in listOf("$url.", "$url, ok", "($url)", "(see $url).", "\"$url\"", "<$url>", "[$url]", "$url!", "*$url*"))
            assertFound(url, text)
        assertFound("http://xhslink.com/abc", "看看 http://xhslink.com/abc，复制本条信息")
        assertFound("https://b23.tv/xYz", "【标题】https://b23.tv/xYz。")
        assertEquals(
            listOf("https://a.example/1", "https://b.example/2"),
            findURLsFromString("https://a.example/1\nhttps://b.example/2"),
        )
    }
}
