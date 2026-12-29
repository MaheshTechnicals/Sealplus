package com.junkfood.seal.ui.component

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.page.home.fileTypeOf
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.shortSizeText
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** From the edge of the page to the middle of the picture, where the line to the parts starts. */
internal val LineStart = PageMargin + 52.dp

/** Where the parts of a group start: right behind the line, or below the titles without a picture. */
internal val PartStart = LineStart + 18.dp
internal val TextStart = PageMargin + 104.dp + 14.dp

private const val OPEN_MILLIS = 280
private const val CLOSE_MILLIS = 220

/** As many rows as fit on a high screen. Those behind them do not have to move. */
private const val MOVING_ROWS = 20

/** The rows that a group needs while [openness] of it is open. */
internal fun rowsWhileMoving(openness: Float): Int =
    if (openness <= 0f) 0 else (ceil(openness * MOVING_ROWS).toInt() + 1).coerceAtMost(MOVING_ROWS)

/** How much of the row [index] of [count] is visible while [openness] of the group is open. */
internal fun visiblePartOfRow(index: Int, count: Int, openness: Float): Float =
    if (openness >= 1f) 1f else (openness * minOf(count, MOVING_ROWS) - index).coerceIn(0f, 1f)

/** Whether one group of a list is open, and how far while it moves. */
@Stable
class GroupState internal constructor(isOpen: Boolean) {
    var isOpen by mutableStateOf(isOpen)
        internal set

    internal val openness = Animatable(if (isOpen) 1f else 0f)

    /** The most rows that the list may have for it now. */
    internal var rows by mutableIntStateOf(if (isOpen) Int.MAX_VALUE else 0)
    internal var job: Job? = null
}

/** The groups of a list. */
@Stable
class OpenGroups internal constructor(
    private val openKeys: SnapshotStateList<String>,
    private val scope: CoroutineScope,
) {
    private val states = HashMap<String, GroupState>()
    private var moving by mutableIntStateOf(0)

    operator fun get(key: String): GroupState = states.getOrPut(key) { GroupState(key in openKeys) }

    fun toggle(key: String) {
        val group = get(key)
        group.isOpen = !group.isOpen
        openKeys.remove(key)
        if (group.isOpen) openKeys.add(key)
        group.job?.cancel()
        group.job = scope.launch(start = CoroutineStart.UNDISPATCHED) { move(group) }
    }

    private suspend fun move(group: GroupState) {
        moving++
        try {
            val millis = if (group.isOpen) OPEN_MILLIS else CLOSE_MILLIS
            group.rows = rowsWhileMoving(group.openness.value)
            group.openness.animateTo(
                targetValue = if (group.isOpen) 1f else 0f,
                animationSpec = tween(millis, easing = FastOutSlowInEasing),
            ) {
                // A few more in each frame. Making all of them in the first one would stop it.
                group.rows = rowsWhileMoving(value)
            }
            group.rows = if (group.isOpen) Int.MAX_VALUE else 0
            // The last step has to be drawn before the rows may move by themselves again.
            repeat(2) { withFrameMillis {} }
        } finally {
            moving--
        }
    }

    /**
     * For every row of the list. While a group opens or closes, the rows below it stay right behind
     * it. Their own animation would let them trail behind and overlap.
     */
    fun rowAnimation(list: LazyItemScope): Modifier =
        with(list) {
            if (moving > 0) Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
            else Modifier.animateItem()
        }

    /** For the part [index] of [count] of the group [key]. It appears from the top of the group on. */
    fun partAnimation(list: LazyItemScope, key: String, index: Int, count: Int): Modifier {
        val group = get(key)
        val isAtRest = group.rows == Int.MAX_VALUE
        return if (isAtRest) rowAnimation(list)
        else
            Modifier.clipToBounds()
                .layout { measurable, constraints ->
                    val row = measurable.measure(constraints)
                    val visible = visiblePartOfRow(index, count, group.openness.value)
                    layout(row.width, (row.height * visible).roundToInt()) { row.place(0, 0) }
                }
                .graphicsLayer { alpha = visiblePartOfRow(index, count, group.openness.value) }
    }
}

@Composable
fun rememberOpenGroups(): OpenGroups {
    val keys =
        rememberSaveable(
            saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })
        ) {
            mutableStateListOf<String>()
        }
    val scope = rememberCoroutineScope()
    return remember { OpenGroups(keys, scope) }
}

/** One row of a list with groups: the [entry] itself, or one of its parts when [part] is not -1. */
internal data class GroupedRow<out T>(val entry: T, val part: Int = -1) {
    val isPart: Boolean
        get() = part >= 0
}

/**
 * The rows for these entries. The parts of a group are rows of the list as well, so that a playlist
 * with a thousand videos opens as fast as one with three.
 *
 * @param groupKey null for an entry that is no group
 */
internal fun <T> List<T>.toRows(
    groups: OpenGroups,
    groupKey: (T) -> String?,
    partCount: (T) -> Int,
): List<GroupedRow<T>> = buildList {
    this@toRows.forEach { entry ->
        add(GroupedRow(entry))
        val key = groupKey(entry) ?: return@forEach
        repeat(minOf(groups[key].rows, partCount(entry))) { add(GroupedRow(entry, it)) }
    }
}

/** "Playlist" or "Batch", in front of the text about a group. */
@Composable
fun GroupTag(@StringRes textId: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(textId),
        modifier =
            modifier
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

/** A picture with the edges of two more behind it. */
@Composable
internal fun StackedThumbnail(model: Any?, icon: ImageVector, modifier: Modifier = Modifier) {
    val near = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val far = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    MediaThumbnail(
        model = model,
        icon = icon,
        modifier =
            modifier.drawBehind {
                fun edge(color: Color, inset: Dp, top: Dp) =
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(inset.toPx(), -top.toPx()),
                        size = Size(size.width - 2 * inset.toPx(), 12.dp.toPx()),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                edge(far, inset = 12.dp, top = 5.dp)
                edge(near, inset = 6.dp, top = 2.5.dp)
            },
    )
}

/** Draws the line from the picture of a group to its first part. */
@Composable
internal fun Modifier.lineToParts(group: GroupState): Modifier {
    val color = MaterialTheme.colorScheme.outlineVariant
    return drawBehind {
        val openness = group.openness.value
        if (openness == 0f) return@drawBehind
        fromStart {
            val middle = size.height / 2
            drawLine(
                color = color.copy(alpha = color.alpha * openness),
                start = Offset(LineStart.toPx(), middle),
                end = Offset(LineStart.toPx(), middle + middle * openness),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
}

/** Draws the branch to a part of a group, which starts at [end]. */
@Composable
internal fun Modifier.branchToPart(isLast: Boolean, end: Dp = PartStart): Modifier {
    val color = MaterialTheme.colorScheme.outlineVariant
    return drawBehind {
        fromStart {
            val x = LineStart.toPx()
            val middle = size.height / 2
            val corner = 10.dp.toPx()
            if (end <= LineStart) {
                // Nothing to point at.
                drawLine(color, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                return@fromStart
            }
            val branch =
                Path().apply {
                    moveTo(x, 0f)
                    lineTo(x, middle - corner)
                    quadraticTo(x, middle, x + corner, middle)
                    lineTo(end.toPx() - 6.dp.toPx(), middle)
                }
            drawPath(branch, color, style = Stroke(1.dp.toPx()))
            if (!isLast) {
                drawLine(color, Offset(x, middle - corner), Offset(x, size.height), 1.dp.toPx())
            }
        }
    }
}

/** For languages that are written from right to left, the lines are on the other side. */
private fun DrawScope.fromStart(draw: DrawScope.() -> Unit) {
    if (layoutDirection == LayoutDirection.Rtl) scale(scaleX = -1f, scaleY = 1f, block = draw) else draw()
}

/** What a tap on a group does, for people who do not see it. */
@Composable
internal fun Modifier.groupToggle(
    group: GroupState,
    onToggle: () -> Unit,
    onLongClick: (() -> Unit)? = null,
): Modifier {
    val state = stringResource(if (group.isOpen) R.string.expanded else R.string.collapsed)
    return combinedClickable(
            onClickLabel = stringResource(if (group.isOpen) R.string.collapse else R.string.expand),
            onLongClickLabel = onLongClick?.let { stringResource(R.string.multiselect_mode) },
            onLongClick = onLongClick,
            onClick = onToggle,
        )
        .semantics { stateDescription = state }
}

@Composable
internal fun GroupArrow(group: GroupState, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onToggle, modifier = modifier) {
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = stringResource(if (group.isOpen) R.string.collapse else R.string.expand),
            modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = 180f * group.openness.value },
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Several finished files that belong together, for example the videos of a playlist. A tap shows
 * them below it.
 *
 * @param tagId what kind of group it is. Null when the [note] already says it
 * @param selection how many of its files are chosen, while files are being chosen. Otherwise null
 */
@Composable
fun FileGroup(
    title: String,
    note: String,
    thumbnailUrl: String,
    icon: ImageVector,
    group: GroupState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes tagId: Int? = null,
    selection: ToggleableState? = null,
    onSelectAll: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (selection != null)
                        Modifier.triStateToggleable(
                            state = selection,
                            role = Role.Checkbox,
                            onClick = onSelectAll,
                        )
                    else Modifier.groupToggle(group, onToggle, onLongClick)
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
                    .lineToParts(group)
                    .padding(start = PageMargin, end = 6.dp)
                    .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StackedThumbnail(model = thumbnailUrl, icon = icon)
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (tagId != null) GroupTag(tagId)
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            GroupArrow(group, onToggle)
        }
    }
}

/**
 * One file of a [FileGroup]. A tap opens it.
 *
 * @param isLast the line ends here
 * @param fileSize null while the size is still being read, 0 when the file is gone
 * @param thumbnailUrl null when all files of the group are for the same video
 */
@Composable
fun FileGroupItem(
    title: String,
    path: String,
    fileSize: Long?,
    isLast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumbnailUrl: String? = null,
    isSelectEnabled: Boolean = false,
    isSelected: Boolean = false,
    onSelect: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val isMissing = fileSize == 0L
    val start = if (thumbnailUrl != null) PartStart else TextStart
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
                    .branchToPart(isLast, end = if (thumbnailUrl != null) start else start - 6.dp)
                    .heightIn(min = 52.dp)
                    .padding(start = start, end = 6.dp)
                    .alpha(if (isMissing) 0.6f else 1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (thumbnailUrl != null) {
                MediaThumbnail(
                    model = thumbnailUrl,
                    icon = mediaIcon(path),
                    width = PartThumbnailWidth,
                )
            }
            Column(
                modifier =
                    Modifier.weight(1f).padding(start = if (thumbnailUrl != null) 10.dp else 0.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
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

internal val PartThumbnailWidth = 60.dp

@Preview
@Composable
private fun FileGroupPreview() {
    SealTheme {
        Surface {
            Column {
                FileGroup(
                    title = "Music for a long drive",
                    note = "12 videos",
                    thumbnailUrl = "",
                    icon = mediaIcon("a.mp4"),
                    group = remember { GroupState(isOpen = true) },
                    onToggle = {},
                    tagId = R.string.playlist,
                )
                repeat(3) {
                    FileGroupItem(
                        title = stringResource(R.string.video_title_sample_text),
                        path = "a.mp4",
                        fileSize = 12_000_000,
                        isLast = it == 2,
                        onClick = {},
                        thumbnailUrl = "",
                    )
                }
            }
        }
    }
}
