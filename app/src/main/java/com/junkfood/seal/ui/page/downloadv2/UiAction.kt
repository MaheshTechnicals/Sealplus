package com.junkfood.seal.ui.page.downloadv2

/** What the user can do with a download of the queue. */
sealed interface UiAction {
    data class OpenFile(val filePath: String?) : UiAction

    data class ShareFile(val filePath: String?) : UiAction

    data class OpenThumbnailURL(val url: String) : UiAction

    data object CopyVideoURL : UiAction

    data class OpenVideoURL(val url: String) : UiAction

    data object Pause : UiAction

    data object Cancel : UiAction

    data object Delete : UiAction

    data object Resume : UiAction

    data object Retry : UiAction

    /** The site refuses this country, or the proxy did not work. */
    data object ChooseProxy : UiAction

    /** The site only shows this to people with an account. */
    data object SignIn : UiAction

    /** Opens the page where the link of a file was, with the browser of the app. */
    data class OpenPage(val url: String) : UiAction

    data class CopyErrorReport(val throwable: Throwable) : UiAction

    data object ShowDetails : UiAction

    /** What yt-dlp has written for a custom command. */
    data object ShowLog : UiAction
}
