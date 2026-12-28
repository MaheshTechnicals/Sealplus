package com.junkfood.seal.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.page.home.fileTypeOf
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.shortSizeText
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

/** From the edge of the page to the middle of the picture, where the line to the languages starts. */
private val LineStart = PageMargin + 52.dp

/** Where the titles start in all lists of files. */
private val TextStart = PageMargin + 104.dp + 14.dp

private const val OPEN_MILLIS = 280
private const val CLOSE_MILLIS = 220

private const val FIRST_ROWS = 8
private const val ROWS_PER_FRAME = 4

/** While it closes, the first rows stay until the end, because they are still on the screen. */
internal fun rowsAfterFrame(rows: Int, isOpen: Boolean): Int =
    if (isOpen) rows + ROWS_PER_FRAME else maxOf(rows - ROWS_PER_FRAME, minOf(rows, FIRST_ROWS))

/** Which [SubtitleGroup]s of a list are open. */
@Stable
class OpenGroups(private val keys: SnapshotStateList<String>, private val scope: CoroutineScope) {
    private var isMoving by mutableStateOf(false)
    private var move: Job? = null

    fun isOpen(key: Any): Boolean = key in keys

    fun toggle(key: Any) {
        if (!keys.remove(key)) keys.add(key.toString())
        move?.cancel()
        isMoving = true
        move =
            scope.launch {
                waitForFrames(OPEN_MILLIS)
                isMoving = false
            }
    }

    /**
     * For every row of the list. While a group opens or closes, the rows below it stay right behind
     * it. Their own animation would let them trail behind and overlap.
     */
    fun rowAnimation(list: LazyItemScope): Modifier =
        with(list) {
            if (isMoving) Modifier.animateItem(placementSpec = null) else Modifier.animateItem()
        }
}

/**
 * Waits until an animation of this length has drawn its last frame. A clock would be over too early
 * when the phone is busy, because an animation only starts with its first frame.
 */
private suspend fun waitForFrames(millis: Int) {
    // The user can make all animations slower or faster in the settings of the phone.
    val length = millis * (currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f)
    val start = withFrameMillis { it }
    while (withFrameMillis { it } - start < length) Unit
    repeat(2) { withFrameMillis {} }
}

@Composable
fun rememberOpenGroups(): OpenGroups {
    val keys = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        mutableStateListOf<String>()
    }
    val scope = rememberCoroutineScope()
    return remember { OpenGroups(keys, scope) }
}

/**
 * All subtitles of one video in a list of files. A tap shows one row for each language below it.
 *
 * @param names the languages, in the order of the rows
 * @param selection how many of them are chosen, while several files are being chosen. Otherwise null
 * @param row the row of the language with this index, a [SubtitleItem] inside of a "key"
 */
@Composable
fun SubtitleGroup(
    title: String,
    thumbnailUrl: String,
    names: List<String>,
    isOpen: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    selection: ToggleableState? = null,
    onSelectAll: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    row: @Composable (index: Int) -> Unit,
) {
    val openness by
        animateFloatAsState(
            targetValue = if (isOpen) 1f else 0f,
            animationSpec = tween(if (isOpen) OPEN_MILLIS else CLOSE_MILLIS, easing = FastOutSlowInEasing),
            label = "subtitles",
        )
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val state = stringResource(if (isOpen) R.string.expanded else R.string.collapsed)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .then(
                        if (selection != null)
                            Modifier.triStateToggleable(
                                state = selection,
                                role = Role.Checkbox,
                                onClick = onSelectAll,
                            )
                        else
                            Modifier.combinedClickable(
                                    onClickLabel =
                                        stringResource(if (isOpen) R.string.collapse else R.string.expand),
                                    onLongClickLabel =
                                        onLongClick?.let { stringResource(R.string.multiselect_mode) },
                                    onLongClick = onLongClick,
                                    onClick = onToggle,
                                )
                                .semantics { stateDescription = state }
                    ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(visible = selection != null) {
                TriStateCheckbox(
                    state = selection ?: ToggleableState.Off,
                    onClick = null,
                    modifier = Modifier.padding(start = PageMargin),
                )
            }
            Row(
                modifier =
                    Modifier.weight(1f)
                        // Joins the picture with the line of the rows.
                        .drawBehind {
                            fromStart {
                                val middle = size.height / 2
                                drawLine(
                                    color = lineColor.copy(alpha = lineColor.alpha * openness),
                                    start = Offset(LineStart.toPx(), middle),
                                    end = Offset(LineStart.toPx(), middle + middle * openness),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            }
                        }
                        .padding(start = PageMargin, end = 6.dp)
                        .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediaThumbnail(model = thumbnailUrl, icon = Icons.Outlined.Subtitles)
                Column(
                    modifier = Modifier.weight(1f).padding(start = 14.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            pluralStringResource(R.plurals.subtitle_count, names.size, names.size) +
                                " · " +
                                names.joinToString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = Icons.Outlined.ExpandMore,
                        contentDescription =
                            stringResource(if (isOpen) R.string.collapse else R.string.expand),
                        modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = 180f * openness },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // Making or removing all rows in one frame would stop the animation: some videos have more
        // than a hundred. Those that are missing for a moment are far below the screen.
        var rows by remember { mutableIntStateOf(if (isOpen) names.size else 0) }
        LaunchedEffect(isOpen, names.size) {
            if (isOpen) {
                rows = rows.coerceAtLeast(FIRST_ROWS)
                while (rows < names.size) {
                    withFrameMillis {}
                    rows = rowsAfterFrame(rows, isOpen = true)
                }
            } else {
                while (openness > 0f) {
                    withFrameMillis {}
                    rows = rowsAfterFrame(rows, isOpen = false)
                }
                rows = 0
            }
        }
        if (rows > 0) {
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val content = measurable.measure(constraints)
                            layout(content.width, (content.height * openness).roundToInt()) {
                                content.place(0, 0)
                            }
                        }
                        .graphicsLayer {
                            alpha = ((openness - 0.1f) / 0.6f).coerceIn(0f, 1f)
                            // Without a picture of its own, which would be as high as all rows.
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                        .padding(bottom = 6.dp)
            ) {
                repeat(rows.coerceAtMost(names.size)) { row(it) }
            }
        }
    }
}

/**
 * One language of a [SubtitleGroup]. A tap opens its file.
 *
 * @param isLast the line ends here
 * @param fileSize null while the size is still being read, 0 when the file is gone
 */
@Composable
fun SubtitleItem(
    name: String,
    path: String,
    fileSize: Long?,
    isLast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelectEnabled: Boolean = false,
    isSelected: Boolean = false,
    onSelect: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val isMissing = fileSize == 0L
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (isSelectEnabled)
                        Modifier.toggleable(
                            value = isSelected,
                            role = Role.Checkbox,
                            onValueChange = { onSelect() },
                        )
                    else
                        Modifier.combinedClickable(
                            onClickLabel = stringResource(R.string.open_file),
                            onLongClickLabel =
                                onLongClick?.let { stringResource(R.string.multiselect_mode) },
                            onLongClick = onLongClick,
                            onClick = onClick,
                        )
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(visible = isSelectEnabled) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = null,
                modifier = Modifier.padding(start = PageMargin),
            )
        }
        Row(
            modifier =
                Modifier.weight(1f)
                    .drawBehind {
                        fromStart {
                            val x = LineStart.toPx()
                            val middle = size.height / 2
                            val corner = 10.dp.toPx()
                            val branch =
                                Path().apply {
                                    moveTo(x, 0f)
                                    lineTo(x, middle - corner)
                                    quadraticTo(x, middle, x + corner, middle)
                                    lineTo(TextStart.toPx() - 12.dp.toPx(), middle)
                                }
                            drawPath(branch, lineColor, style = Stroke(1.dp.toPx()))
                            if (!isLast) {
                                drawLine(lineColor, Offset(x, middle - corner), Offset(x, size.height), 1.dp.toPx())
                            }
                        }
                    }
                    .heightIn(min = 52.dp)
                    .padding(start = TextStart, end = 6.dp)
                    .alpha(if (isMissing) 0.6f else 1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        if (isMissing) stringResource(R.string.file_unavailable)
                        else
                            listOfNotNull(
                                    fileTypeOf(path),
                                    fileSize?.let { shortSizeText(context, it) },
                                )
                                .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (isMissing) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedVisibility(visible = !isSelectEnabled) { actions() }
        }
    }
}

/** For languages that are written from right to left, the lines are on the other side. */
private fun DrawScope.fromStart(draw: DrawScope.() -> Unit) {
    if (layoutDirection == LayoutDirection.Rtl) scale(scaleX = -1f, scaleY = 1f, block = draw) else draw()
}

@Preview
@Composable
private fun SubtitleGroupPreview() {
    val names = listOf("English", "French", "Hindi (Original)")
    SealTheme {
        Surface {
            SubtitleGroup(
                title = stringResource(R.string.video_title_sample_text),
                thumbnailUrl = "",
                names = names,
                isOpen = true,
                onToggle = {},
            ) {
                SubtitleItem(names[it], "a.vtt", 12_000, isLast = it == names.lastIndex, onClick = {})
            }
        }
    }
}
