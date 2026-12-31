package com.junkfood.seal.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.ThemedToastManager
import com.junkfood.seal.ui.common.ToastKind
import com.junkfood.seal.ui.common.toastKindOf
import java.util.regex.Pattern
import kotlin.math.roundToInt

fun Context.makeToast(stringId: Int) {
    // The context knows the language of the app.
    ThemedToastManager.showToast(getString(stringId), toastKindOf(stringId))
}

fun Context.makeToast(message: String, kind: ToastKind = ToastKind.Info) {
    ThemedToastManager.showToast(message, kind)
}

private const val GIGA_BYTES = 1024f * 1024f * 1024f
private const val MEGA_BYTES = 1024f * 1024f
private const val KILO_BYTES = 1024f

@Composable
fun Number?.toFileSizeText(): String {
    if (this == null) return stringResource(id = R.string.unknown)

    return this.toFloat().run {
        when {
            this > GIGA_BYTES -> stringResource(R.string.filesize_gb).format(this / GIGA_BYTES)
            // "0.03 MB" says less than "31 KB".
            this < MEGA_BYTES / 10 -> stringResource(R.string.filesize_kb).format(this / KILO_BYTES)
            else -> stringResource(R.string.filesize_mb).format(this / MEGA_BYTES)
        }
    }
}

/** "12 KB", "8.2 MB", "560 MB" or "1.35 GB". 1 MB is 1024 KB, as in other download managers. */
fun shortSizeText(context: Context, bytes: Long): String {
    val (textId, value, digits) = shortSize(bytes)
    // The texts have a number of digits of their own.
    return context.getString(textId).replace(Regex("%\\.\\df"), "%.${digits}f").format(value)
}

/** The text for the unit, the number in front of it, and how many digits that has after the point. */
internal fun shortSize(bytes: Long): Triple<Int, Float, Int> {
    val megaBytes = bytes / MEGA_BYTES
    return when {
        megaBytes >= 1000 -> Triple(R.string.filesize_gb, megaBytes / 1024, 2)
        megaBytes >= 100 -> Triple(R.string.filesize_mb, megaBytes, 0)
        // Subtitles, for example. "0.0 MB" says nothing.
        megaBytes < 1 && bytes > 0 -> Triple(R.string.filesize_kb, maxOf(bytes / KILO_BYTES, 1f), 0)
        else -> Triple(R.string.filesize_mb, megaBytes, 1)
    }
}

/**
 * "~755 MB" instead of "754.62 MB" if yt-dlp only calculated the size from the bitrate. Such a size
 * is often too large by a third.
 */
@Composable
fun Number?.toFileSizeText(isEstimate: Boolean): String {
    if (this == null || !isEstimate) return toFileSizeText()
    val megaBytes = toFloat() / MEGA_BYTES
    return if (megaBytes > 1000)
        "~" + stringResource(R.string.filesize_gb).replace("%.2f", "%.1f").format(megaBytes / 1024)
    else "~" + stringResource(R.string.filesize_mb).replace("%.2f", "%.0f").format(megaBytes)
}

/**
 * Same as [toFileSizeText] but also formats small files (under 1 MB, e.g. thumbnails) in KB
 * instead of showing a fraction like "0.08 MB". Kept as a separate function rather than
 * changing [toFileSizeText] itself, since that one is shared across many video/audio file-size
 * displays elsewhere in the app where sizes are practically always >= 1 MB.
 */
@Composable
fun Number?.toFileSizeTextAuto(): String {
    if (this == null) return stringResource(id = R.string.unknown)

    return this.toFloat().run {
        when {
            this > GIGA_BYTES -> stringResource(R.string.filesize_gb).format(this / GIGA_BYTES)
            this >= MEGA_BYTES -> stringResource(R.string.filesize_mb).format(this / MEGA_BYTES)
            else -> stringResource(R.string.filesize_kb).format(this / KILO_BYTES)
        }
    }
}

/** Convert time in **seconds** to `hh:mm:ss` or `mm:ss` */
fun Int.toDurationText(): String =
    this.run {
        if (this >= 3600) "%d:%02d:%02d".format(this / 3600, (this % 3600) / 60, this % 60)
        else "%02d:%02d".format(this / 60, this % 60)
    }

fun String.isNumberInRange(start: Int, end: Int): Boolean {
    val num = this.toIntOrNull() ?: return false
    return num in start..end
}

private const val LETTERS = "\\p{L}\\p{M}\\p{N}_"

/**
 * Letters of all languages belong to a link, and also "( ) [ ] { } | ! ; * $ '" inside it. At its
 * end they belong to the text around it, as do the full stops and commas of all languages.
 */
private const val URL_REGEX_PATTERN =
    "(?i)https?://(?:[$LETTERS\\-.~%!$&'*+;=:]+@)?[$LETTERS\\-]+(?:\\.[$LETTERS\\-]+)+" +
        "(?:[$LETTERS\\-.,@?^=%&:/~+#()\\[\\]{}|!;*$']*[$LETTERS\\-@?^=%&/~+#)])?"

fun String.isNumberInRange(range: IntRange): Boolean = this.isNumberInRange(range.first, range.last)

fun ClosedFloatingPointRange<Float>.toIntRange() =
    IntRange(start.roundToInt(), endInclusive.roundToInt())

fun String?.toHttpsUrl(): String =
    this?.run { if (matches(Regex("^(http:).*"))) replaceFirst("http", "https") else this } ?: ""

fun Context.matchUrlFromClipboard(string: String, isMatchingMultiLink: Boolean = false): String {
    findURLsFromString(string, !isMatchingMultiLink).joinToString(separator = "\n").run {
        if (isEmpty()) makeToast(R.string.paste_fail_msg)
        else makeToast(R.string.paste_msg)
        return this
    }
}

fun Context.matchUrlFromSharedText(s: String): String {
    findURLsFromString(s, true).joinToString(separator = "\n").run {
        if (isEmpty()) makeToast(R.string.share_fail_msg)
        //            else makeToast(R.string.share_success_msg)
        return this
    }
}

fun Number?.toBitrateText(): String {
    val br = this?.toFloat() ?: return ""
    return when {
        br <= 0f -> "" // i don't care
        br < 1000f -> "%.1f Kbps".format(br)

        else -> "%.2f Mbps".format(br / 1000f)
    }
}

fun getErrorReport(th: Throwable, url: String): String =
    App.getVersionReport() + "\nURL: ${url}\n${th.message}"

fun findURLsFromString(input: String, firstMatchOnly: Boolean = false): List<String> {
    val result = mutableListOf<String>()
    val pattern = Pattern.compile(URL_REGEX_PATTERN)

    with(pattern.matcher(input)) {
        if (!firstMatchOnly) {
            while (find()) {
                result += group().withoutLooseBracket()
            }
        } else {
            if (find()) result += group().withoutLooseBracket()
        }
    }
    return result
}

/** In "(see https://example.com/a)" the last bracket is not part of the link. */
private fun String.withoutLooseBracket(): String {
    var link = this
    while (link.endsWith(')') && link.count { it == ')' } > link.count { it == '(' }) {
        link = link.dropLast(1).trimEnd('.', ',', ':', ';', '!', '\'', '*', ']', '}', '|')
    }
    return link
}

fun connectWithDelimiter(vararg strings: String?, delimiter: String): String =
    strings
        .toList()
        .filter { !it.isNullOrBlank() }
        .joinToString(separator = delimiter) { it.toString() }

