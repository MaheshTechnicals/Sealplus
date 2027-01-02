package com.junkfood.seal.ui.component

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.util.Format
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.toBitrateText
import com.junkfood.seal.util.toDurationText
import com.junkfood.seal.util.toFileSizeText
import com.junkfood.seal.util.totalSize

/**
 * Returns a short, human-readable title for a [Format] card.
 *
 * Priority:
 * 1. Explicit width × height metadata  → e.g. "1080×1920"
 * 2. `resolution` field (when not "audio only") → e.g. "1280×720"
 * 3. Resolution extracted from the raw `format` string via regex
 * 4. Audio-only formats → formatNote if set, otherwise "Audio"
 * 5. Fallback → formatId
 */
@Composable
private fun Format.toDisplayTitle(): String {
    // 1. Explicit dimensions
    val w = width?.toInt()
    val h = height?.toInt()
    if (w != null && h != null && w > 0 && h > 0) {
        return "${w}\u00d7${h}" + if (isPremium) " Premium" else ""
    }

    // 2. resolution field
    val res = resolution?.trim()
    if (!res.isNullOrBlank() && !res.equals("audio only", ignoreCase = true)) return res

    // 3. Extract "WxH" from the raw format string
    val raw = format ?: ""
    val match = """(\d{3,4})x(\d{3,4})""".toRegex().find(raw)
    if (match != null) return "${match.groupValues[1]}\u00d7${match.groupValues[2]}"

    // 4. Audio-only
    if (isAudioOnly())
        return soundTitle(formatNote)?.takeIf { it.isNotBlank() } ?: stringResource(R.string.audio)

    // 5. Fallback
    return formatId ?: raw.ifBlank { stringResource(R.string.unknown) }
}

/** "English (US) original (default), medium" is too long for a card. */
internal fun soundTitle(formatNote: String?): String? =
    formatNote?.replace("original (default)", "original")

/** The video that a page is about, with what else can be done with it in its menu. */
@Composable
fun FormatVideoPreview(
    modifier: Modifier = Modifier,
    title: String,
    author: String,
    thumbnailUrl: String,
    duration: Int,
    isSplittingVideo: Boolean,
    isClippingVideo: Boolean,
    isClippingAvailable: Boolean = false,
    isSplitByChapterAvailable: Boolean = false,
    @StringRes renameText: Int = R.string.rename,
    onRename: () -> Unit = {},
    onOpenThumbnail: () -> Unit = {},
    onClippingToggled: () -> Unit = {},
    onSplittingToggled: () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaThumbnail(model = thumbnailUrl, width = 120.dp, label = duration.toDurationText())
        Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (author != "playlist" && author != "null") {
                Text(
                    text = author,
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        MoreMenu { close ->
            SealMenuItem(stringResource(renameText), Icons.Outlined.Edit) {
                close()
                onRename()
            }
            SealMenuItem(stringResource(R.string.thumbnail), Icons.Outlined.Image) {
                close()
                onOpenThumbnail()
            }
            if (isClippingAvailable && !isClippingVideo && !isSplittingVideo) {
                SealMenuItem(stringResource(R.string.clip_video), Icons.Outlined.ContentCut) {
                    close()
                    onClippingToggled()
                }
            }
            if (isSplitByChapterAvailable && !isClippingVideo && !isSplittingVideo) {
                SealMenuItem(stringResource(R.string.split_video), Icons.Outlined.VerticalSplit) {
                    close()
                    onSplittingToggled()
                }
            }
        }
    }
}

/** What yt-dlp would take by itself. */
@Composable
fun SuggestedFormatItem(
    modifier: Modifier = Modifier,
    videoInfo: VideoInfo,
    overrideFormats: List<Format>? = null,
    selected: Boolean = false,
    onClick: () -> Unit = {},
) {
    val formats =
        overrideFormats
            ?: videoInfo.requestedFormats
            ?: videoInfo.requestedDownloads?.map { it.toFormat() }
            ?: emptyList()
    val codec =
        codecText(
            vcodec = overrideFormats?.firstOrNull()?.vcodec ?: videoInfo.vcodec,
            acodec = overrideFormats?.lastOrNull()?.acodec ?: videoInfo.acodec,
        )
    FormatRow(
        title = formats.map { it.toDisplayTitle() }.joinToString(separator = " + "),
        details =
            detailsOf(
                overrideFormats?.firstOrNull()?.ext ?: videoInfo.ext,
                codec,
                formats.sumOf { it.tbr ?: 0.0 }.toBitrateText(),
            ),
        size =
            formats
                .totalSize(videoInfo.duration ?: 0.0)
                .toFileSizeText(isEstimate = formats.any { it.fileSize == null }),
        selected = selected,
        modifier = modifier,
        onLongClick = null,
        onClick = onClick,
    )
}

private val codecNames =
    mapOf(
        "avc1" to "H264",
        "avc3" to "H264",
        "hev1" to "H265",
        "hvc1" to "H265",
        "vp09" to "VP9",
        "vp08" to "VP8",
        "av01" to "AV1",
        "mp4a" to "AAC",
    )

/** "(H264 AAC)", or "(opus)" for a sound file. yt-dlp calls the codec of a missing part "none". */
internal fun codecText(vcodec: String?, acodec: String?): String =
    listOfNotNull(vcodec, acodec)
        .map { it.substringBefore(delimiter = ".") }
        .filter { it.isNotBlank() && it != "none" }
        .map { codecNames[it.lowercase()] ?: it }
        .joinToString(separator = " ")
        .let { if (it.isEmpty()) "" else "($it)" }

/** "MP4 · H264 AAC · 2.4 Mbps" */
private fun detailsOf(ext: String?, codec: String, bitrate: String): String =
    listOf(ext.orEmpty().uppercase(), codec.trim('(', ')').uppercase(), bitrate)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

/**
 * One format to choose.
 *
 * @param soundFormat the sound that is downloaded with a picture that has none
 * @param listView a row over the whole width instead of a card in a grid
 */
@Composable
fun FormatItem(
    modifier: Modifier = Modifier,
    formatInfo: Format,
    soundFormat: Format? = null,
    duration: Double,
    selected: Boolean = false,
    listView: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit = {},
) {
    // The download consists of both.
    val parts = listOfNotNull(formatInfo, soundFormat)
    val codec = codecText(formatInfo.vcodec, (soundFormat ?: formatInfo).acodec)
    val bitrate = parts.mapNotNull { it.tbr }.sum().toBitrateText()
    val size =
        parts.totalSize(duration).toFileSizeText(isEstimate = parts.any { it.fileSize == null })
    val title = formatInfo.toDisplayTitle()
    if (listView) {
        FormatRow(title, detailsOf(formatInfo.ext, codec, bitrate), size, selected, modifier, onLongClick, onClick)
    } else {
        FormatCard(
            title = title,
            // Only names of sounds need a second line. All of them have it, so that they line up.
            titleLines = if (formatInfo.isAudioOnly()) 2 else 1,
            size = listOf(size, bitrate).filter { it.isNotEmpty() }.joinToString(" · "),
            details = detailsOf(formatInfo.ext, codec, ""),
            selected = selected,
            modifier = modifier,
            onLongClick = onLongClick,
            onClick = onClick,
        )
    }
}

/**
 * The surface of both: quiet, and with a line of ink around it when it is chosen. One animation for
 * all of it. With one for each color, a new card was so much work that the list got stuck while it
 * scrolled.
 */
@Composable
private fun Modifier.choice(selection: Float, isSelected: Boolean, onLongClick: (() -> Unit)?, onClick: () -> Unit) =
    this.fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .border(
            width = 1.5.dp,
            color =
                lerp(
                    MaterialTheme.colorScheme.surfaceContainer,
                    MaterialTheme.colorScheme.primary,
                    selection,
                ),
            shape = MaterialTheme.shapes.medium,
        )
        .semantics { selected = isSelected }
        .combinedClickable(
            role = Role.RadioButton,
            onClick = onClick,
            onLongClick = onLongClick,
            onLongClickLabel = stringResource(R.string.copy_link),
        )

@Composable
private fun CheckMark(selection: Float, modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .graphicsLayer {
                    alpha = selection
                    scaleX = 0.6f + selection * 0.4f
                    scaleY = scaleX
                }
                .size(18.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
private fun FormatCard(
    title: String,
    titleLines: Int,
    size: String,
    details: String,
    selected: Boolean,
    modifier: Modifier,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
) {
    val selection by animateFloatAsState(if (selected) 1f else 0f, tween(150), label = "format")
    Column(
        modifier =
            modifier.choice(selection, selected, onLongClick, onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                minLines = titleLines,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            CheckMark(selection, Modifier.padding(start = 6.dp))
        }
        Text(
            text = size,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = details,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FormatRow(
    title: String,
    details: String,
    size: String,
    selected: Boolean,
    modifier: Modifier,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
) {
    val selection by animateFloatAsState(if (selected) 1f else 0f, tween(150), label = "format")
    Row(
        modifier =
            modifier
                .choice(selection, selected, onLongClick, onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = size,
            modifier = Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
        )
        CheckMark(selection)
    }
}
