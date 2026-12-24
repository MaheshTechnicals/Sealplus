package com.junkfood.seal.ui.page.home

import com.junkfood.seal.util.findURLsFromString

/**
 * One line that says why a download failed, or null when [message] says nothing.
 *
 * This is the first "ERROR:" line of the yt-dlp output, without that prefix. Messages written by
 * the app itself have no such line, so their first line that is not a warning is used.
 */
internal fun errorSummary(message: String?): String? {
    val lines = message.orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }
    val line =
        lines.firstOrNull { it.startsWith("ERROR:") }
            ?: lines.firstOrNull { !it.startsWith("WARNING:") }
    return line?.removePrefix("ERROR:")?.trim()?.ifEmpty { null }
}

/**
 * The link in what the user typed or pasted. "Look at this https://…" gives only the link. Text
 * without spaces is kept as it is, because the link pattern does not know every valid character.
 */
internal fun urlFromInput(text: String): String {
    val trimmed = text.trim()
    if (trimmed.none { it.isWhitespace() }) return trimmed
    return findURLsFromString(trimmed, firstMatchOnly = true).firstOrNull() ?: trimmed
}
