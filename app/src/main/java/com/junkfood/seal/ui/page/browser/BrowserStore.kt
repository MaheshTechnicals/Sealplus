package com.junkfood.seal.ui.page.browser

import com.junkfood.seal.App
import com.junkfood.seal.util.BROWSER_BOOKMARKS
import com.junkfood.seal.util.BROWSER_HISTORY
import com.junkfood.seal.util.PRIVATE_MODE
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable internal data class SavedPage(val url: String, val title: String = "")

private const val MAX_HISTORY = 300
private const val MAX_URL_LENGTH = 2000

/** Moves a page that was visited before to the top. */
internal fun List<SavedPage>.withVisit(page: SavedPage): List<SavedPage> =
    (listOf(page) + filterNot { it.url == page.url }).take(MAX_HISTORY)

/** Bookmarks and visited pages of the in-app browser, newest first. */
internal object BrowserStore {
    private class SavedList(private val key: String) {
        private val state =
            MutableStateFlow(
                runCatching { Json.decodeFromString<List<SavedPage>>(key.getString()) }
                    .getOrDefault(emptyList())
            )
        val flow: StateFlow<List<SavedPage>> = state.asStateFlow()

        fun update(transform: (List<SavedPage>) -> List<SavedPage>) {
            state.update(transform)
            App.applicationScope.launch(Dispatchers.IO) {
                // The list as it is now, so the last writer always saves the newest one.
                synchronized(this@SavedList) { key.updateString(Json.encodeToString(state.value)) }
            }
        }
    }

    private val savedBookmarks = SavedList(BROWSER_BOOKMARKS)
    private val savedHistory = SavedList(BROWSER_HISTORY)
    val bookmarks = savedBookmarks.flow
    val history = savedHistory.flow

    fun toggleBookmark(page: SavedPage) = savedBookmarks.update { list ->
        if (list.any { it.url == page.url }) list.filterNot { it.url == page.url }
        else listOf(page) + list
    }

    fun removeBookmark(url: String) =
        savedBookmarks.update { list -> list.filterNot { it.url == url } }

    /** Called again when the title becomes known. Nothing is written in incognito mode. */
    fun addToHistory(page: SavedPage) {
        // Pages can give themselves addresses of any length, and settings are stored in the same place.
        if (page.url.length > MAX_URL_LENGTH || !page.url.startsWith("http")) return
        if (PRIVATE_MODE.getBoolean()) return
        savedHistory.update { it.withVisit(page.copy(title = page.title.take(200))) }
    }

    fun removeFromHistory(url: String) =
        savedHistory.update { list -> list.filterNot { it.url == url } }

    fun clearHistory() = savedHistory.update { emptyList() }
}
