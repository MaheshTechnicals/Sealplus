package com.junkfood.seal.ui.page.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSwitchItem
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.DownloadButton
import com.junkfood.seal.ui.component.DrawerSheetSubtitle
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.shortSizeText

/** One action in the bottom bar (phones) or the side rail (tablets and landscape). */
internal data class BrowserNavAction(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean,
    val badge: Int = 0,
    /** Its number is what can be downloaded, so it has the color of downloads. */
    val leadsToDownload: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
private fun NavItem(action: BrowserNavAction, modifier: Modifier) {
    val color =
        if (action.enabled) MaterialTheme.colorScheme.onSurfaceVariant
        else MaterialTheme.colorScheme.outline
    Column(
        modifier =
            modifier.clickable(
                enabled = action.enabled,
                role = Role.Button,
                onClick = action.onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Wide enough for the number, so it is never cut off.
        Box(modifier = Modifier.size(44.dp, 24.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = color,
            )
            if (action.badge > 0) {
                Badge(
                    modifier = Modifier.align(Alignment.TopEnd),
                    containerColor =
                        if (action.leadsToDownload) MaterialTheme.sealColors.action
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor =
                        if (action.leadsToDownload) MaterialTheme.sealColors.onAction
                        else MaterialTheme.colorScheme.onSurface,
                ) {
                    Text(text = if (action.badge > 99) "99+" else action.badge.toString())
                }
            }
        }
        Text(
            text = action.label,
            modifier = Modifier.padding(top = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun BrowserNavigationBar(actions: List<BrowserNavAction>) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.systemBars.only(
                                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                            )
                        )
                        .height(56.dp)
            ) {
                actions.forEach { NavItem(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

/** The page already leaves room for the system bars, so the rail does not. */
@Composable
internal fun BrowserNavigationRail(actions: List<BrowserNavAction>) {
    Row {
        // Scrolls, so that "Downloads" can be reached on a small phone in landscape.
        Column(
            modifier = Modifier.fillMaxHeight().width(76.dp).verticalScroll(rememberScrollState())
        ) {
            actions.forEach { NavItem(it, Modifier.fillMaxWidth().height(58.dp)) }
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * The address with a lock for https pages, a reload or stop button and the [menu], which gets a
 * function that closes it.
 */
@Composable
internal fun AddressBar(
    value: String,
    loading: Boolean,
    onValueChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onGo: () -> Unit,
    onReloadOrStop: () -> Unit,
    onExit: () -> Unit,
    menu: @Composable (onClose: () -> Unit) -> Unit,
) {
    val secure = value.startsWith("https://", ignoreCase = true)
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    var isFocused by remember { mutableStateOf(false) }
    // The name of the site is at the start. A long address must not hide it.
    if (field.text != value) field = TextFieldValue(value, TextRange(if (isFocused) value.length else 0))
    // As in other browsers, a tap selects the address, so typing or pasting replaces it.
    LaunchedEffect(isFocused) {
        field = field.copy(selection = TextRange(0, if (isFocused) field.text.length else 0))
    }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .height(48.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (secure) Icons.Outlined.Lock else Icons.Outlined.Search,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier.weight(1f).padding(start = 10.dp, end = 4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = field,
                onValueChange = {
                    field = it
                    if (it.text != value) onValueChange(it.text)
                },
                singleLine = true,
                textStyle =
                    MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
                modifier =
                    Modifier.fillMaxWidth().onFocusChanged {
                        isFocused = it.isFocused
                        onFocusChanged(it.isFocused)
                    },
            )
            if (value.isEmpty()) {
                Text(
                    text = stringResource(R.string.browser_address_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onReloadOrStop, modifier = Modifier.size(40.dp)) {
            Icon(
                // The cross beside it leaves the browser.
                imageVector = if (loading) Icons.Outlined.Stop else Icons.Outlined.Refresh,
                contentDescription =
                    stringResource(if (loading) R.string.browser_stop else R.string.browser_reload),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MoreMenu { close -> menu(close) }
        IconButton(onClick = onExit, modifier = Modifier.padding(end = 4.dp).size(40.dp)) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.browser_exit),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * How much of a page is there, from 0 to 100. The line keeps its place when it is gone. Without
 * that, the page would move at the end of each load.
 */
@Composable
internal fun PageProgress(progress: Int) {
    val shown = remember { Animatable(progress / 100f) }
    LaunchedEffect(progress) {
        val target = progress / 100f
        // The next page starts at the beginning again.
        if (target < shown.value) shown.snapTo(target) else shown.animateTo(target, tween(200))
    }
    Box(modifier = Modifier.fillMaxWidth().height(2.dp)) {
        AnimatedVisibility(
            visible = progress < 100,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(250)),
        ) {
            LinearProgressIndicator(
                progress = { shown.value },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent,
                strokeCap = StrokeCap.Butt,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun SniffedKind.label(): String =
    when (this) {
        SniffedKind.Video -> stringResource(R.string.browser_kind_video)
        SniffedKind.Audio -> stringResource(R.string.browser_kind_audio)
        SniffedKind.Stream -> stringResource(R.string.browser_kind_stream)
    }

/**
 * The list of detected files. A tap on one opens the download dialog; nothing downloads until the
 * user confirms there. [onDownloadPage] is null when the tab shows no web page.
 */
@Composable
internal fun DetectedFilesContent(
    onThisPage: List<SniffedMedia>,
    onOtherPages: List<SniffedMedia>,
    pageTitle: String,
    onDownloadPage: (() -> Unit)?,
    onOpen: (SniffedMedia) -> Unit,
    onCopyLink: (SniffedMedia) -> Unit,
    onRemove: (SniffedMedia) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit,
) {
    val files = remember(onThisPage) { onThisPage.inOrder() }
    val main = files.main
    val small = files.other
    val earlier =
        remember(onOtherPages) { onOtherPages.groupBy { it.pageUrl }.values.flatMap { it.inOrder().main } }
    var showSmall by remember { mutableStateOf(false) }
    // About half of the screen at most, so that the page stays visible behind the sheet.
    val listMaxHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.55f).coerceAtMost(480.dp)

    Column {
        SheetHeader(
            title = stringResource(R.string.browser_detected_title),
            count = main.size.takeIf { it > 0 },
        ) {
            if (onThisPage.isNotEmpty() || earlier.isNotEmpty()) {
                IconButton(onClick = onClearAll) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = stringResource(R.string.browser_clear_all),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.close),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = listMaxHeight)) {
            fun files(files: List<SniffedMedia>) =
                items(files, key = { it.key }) { media ->
                    DetectedRow(
                        media = media,
                        onOpen = { onOpen(media) },
                        onCopyLink = { onCopyLink(media) },
                        onRemove = { onRemove(media) },
                        modifier = Modifier.animateItem(),
                    )
                }

            if (onDownloadPage != null) item { DownloadPage(pageTitle, onDownloadPage) }
            if (main.isEmpty() && small.isEmpty()) item { NothingDetected() }
            files(main)
            if (small.isNotEmpty()) {
                // Nothing else was found, so one of these may be what the user is looking for.
                if (main.isEmpty() || showSmall) files(small)
                else
                    item {
                        TextButton(
                            onClick = { showSmall = true },
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            Text(stringResource(R.string.browser_show_small_files, small.size))
                        }
                    }
            }
            if (earlier.isNotEmpty()) {
                item {
                    DrawerSheetSubtitle(
                        modifier = Modifier.padding(horizontal = PageMargin),
                        text = stringResource(R.string.browser_earlier_pages),
                    )
                }
                files(earlier)
            }
        }
    }
}

/** Large sites send their videos in pieces that cannot be downloaded one by one. yt-dlp knows them. */
@Composable
private fun DownloadPage(pageTitle: String, onClick: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = PageMargin).padding(bottom = 12.dp)) {
        Text(
            text = pageTitle,
            modifier = Modifier.padding(bottom = 10.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        DownloadButton(
            text = stringResource(R.string.browser_download_page),
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.browser_download_page_desc),
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NothingDetected() {
    Column(
        modifier = Modifier.padding(horizontal = PageMargin, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.browser_no_media_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.browser_no_media_tips),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One detected file. The names of such files say little, so the quality and the size come first.
 *
 * There is no picture: loading it would be a request of the app next to those of the browser.
 */
@Composable
private fun DetectedRow(
    media: SniffedMedia,
    onOpen: () -> Unit,
    onCopyLink: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val details =
        listOfNotNull(
                stringResource(R.string.browser_live).takeIf { media.isLive },
                // Nobody knows how long a live stream goes on.
                if (media.isLive) null else media.sizeText(),
                media.durationLabel,
                media.format ?: media.kind.label(),
                stringResource(R.string.browser_silent).takeIf { media.isSilent },
            )
            .joinToString(" · ")
    val partsText = media.segments?.let { stringResource(R.string.browser_parts, it) }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(enabled = !media.isProtected, onClick = onOpen)
                .heightIn(min = 60.dp)
                .padding(start = PageMargin, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QualityTile(media)
        Column(
            modifier = Modifier.weight(1f).padding(start = 14.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = details,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = media.name.ifBlank { media.fileName },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    if (media.isProtected) stringResource(R.string.browser_protected)
                    else listOfNotNull(media.host, partsText).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (media.isProtected) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MoreMenu { close ->
            SealMenuItem(
                stringResource(R.string.download),
                Icons.Outlined.FileDownload,
                enabled = !media.isProtected,
            ) {
                close()
                onOpen()
            }
            SealMenuItem(stringResource(R.string.copy_link), Icons.Outlined.Link) {
                close()
                onCopyLink()
            }
            SealMenuItem(
                stringResource(R.string.remove),
                Icons.Outlined.Delete,
                isDestructive = true,
            ) {
                close()
                onRemove()
            }
        }
    }
}

/**
 * "1080p" in front of a row, or the picture for its kind when the quality is not known. It has the
 * color of a download, except for what cannot be downloaded.
 */
@Composable
private fun QualityTile(media: SniffedMedia) {
    val color =
        if (media.isProtected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.sealColors.action
    val contentColor =
        if (media.isProtected) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.sealColors.onAction
    Box(
        modifier =
            Modifier.widthIn(min = 56.dp)
                .height(36.dp)
                .background(color, MaterialTheme.shapes.small)
                .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        val quality = media.qualityLabel ?: media.bitrateLabel
        if (quality != null) {
            Text(text = quality, color = contentColor, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        } else {
            Icon(
                imageVector = kindIcon(media.kind),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = contentColor,
            )
        }
    }
}

@Composable
private fun SniffedMedia.sizeText(): String {
    val context = LocalContext.current
    return sizeBytes?.let { (if (sizeIsEstimate) "~" else "") + shortSizeText(context, it) }
        ?: stringResource(R.string.browser_size_unknown)
}

/** Name and details of one detected file. Confirm starts the download. */
@Composable
internal fun SniffedDownloadDialog(
    media: SniffedMedia,
    onConfirm: (name: String, audioOnly: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val isAudio = media.kind == SniffedKind.Audio
    var name by remember(media) { mutableStateOf(suggestedName(media)) }
    var audioOnly by remember(media) { mutableStateOf(isAudio) }
    SealDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            ConfirmButton(text = stringResource(R.string.download), enabled = name.isNotBlank()) {
                onConfirm(name, audioOnly)
            }
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismiss)
        },
        title = { Text(text = stringResource(R.string.download)) },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                FileNameField(
                    name = name,
                    onNameChange = { name = it },
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Text(
                    text =
                        listOfNotNull(
                                media.resolutionLabel ?: media.qualityLabel ?: media.bitrateLabel,
                                stringResource(R.string.browser_live).takeIf { media.isLive },
                                media.durationLabel,
                                media.sizeText(),
                            )
                            .joinToString(" · "),
                    modifier = Modifier.padding(horizontal = 24.dp).padding(top = 12.dp),
                )
                Text(
                    text = media.host,
                    modifier =
                        Modifier.padding(horizontal = 24.dp).padding(top = 2.dp, bottom = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!isAudio) {
                    DialogSwitchItem(
                        text = stringResource(R.string.extract_audio),
                        value = audioOnly,
                        onValueChange = { audioOnly = it },
                    )
                }
            }
        },
    )
}

/** The name that a file gets. It can be long, so it is not cut off after one line. */
@Composable
internal fun FileNameField(
    name: String,
    onNameChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.file_name)) },
        maxLines = 3,
        shape = MaterialTheme.shapes.medium,
    )
}

internal fun kindIcon(kind: SniffedKind) =
    when (kind) {
        SniffedKind.Video -> Icons.Outlined.VideoFile
        SniffedKind.Audio -> Icons.Outlined.AudioFile
        SniffedKind.Stream -> Icons.Outlined.LiveTv
    }
