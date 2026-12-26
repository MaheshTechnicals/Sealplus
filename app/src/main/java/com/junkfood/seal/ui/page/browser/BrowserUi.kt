package com.junkfood.seal.ui.page.browser

import android.text.format.Formatter
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog

/** One action in the bottom bar (phones) or the side rail (tablets and landscape). */
internal data class BrowserNavAction(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean,
    val badge: Int = 0,
    val onClick: () -> Unit,
)

/** Icon with an optional count. The badge sits inside the icon box, so it is never cut off. */
@Composable
private fun NavIcon(icon: ImageVector, badge: Int) {
    Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
        Icon(imageVector = icon, contentDescription = null)
        if (badge > 0) {
            Badge(modifier = Modifier.align(Alignment.TopEnd)) {
                Text(text = if (badge > 99) "99+" else badge.toString())
            }
        }
    }
}

@Composable
internal fun BrowserNavigationBar(actions: List<BrowserNavAction>) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        actions.forEach { action ->
            NavigationBarItem(
                selected = false,
                onClick = action.onClick,
                enabled = action.enabled,
                icon = { NavIcon(action.icon, action.badge) },
                label = { Text(text = action.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true,
            )
        }
    }
}

@Composable
internal fun BrowserNavigationRail(actions: List<BrowserNavAction>) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        // The page already leaves room for the system bars.
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        // Scrolls, so that "Downloads" can be reached on a small phone in landscape.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            actions.forEach { action ->
                NavigationRailItem(
                    selected = false,
                    onClick = action.onClick,
                    enabled = action.enabled,
                    icon = { NavIcon(action.icon, action.badge) },
                    label = {
                        Text(text = action.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    alwaysShowLabel = true,
                )
            }
        }
    }
}

/**
 * Rounded address field with a lock for https pages, a reload or stop button and the [menu], which
 * gets a function that closes it.
 */
@Composable
internal fun AddressBar(
    value: String,
    loading: Boolean,
    onValueChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onGo: () -> Unit,
    onReloadOrStop: () -> Unit,
    menu: @Composable (onClose: () -> Unit) -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val secure = value.startsWith("https://", ignoreCase = true)
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    var isFocused by remember { mutableStateOf(false) }
    // The name of the site is at the start. A long address must not hide it.
    if (field.text != value) field = TextFieldValue(value, TextRange(if (isFocused) value.length else 0))
    // As in other browsers, a tap selects the address, so typing or pasting replaces it.
    LaunchedEffect(isFocused) {
        field = field.copy(selection = TextRange(0, if (isFocused) field.text.length else 0))
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).height(52.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (secure) Icons.Outlined.Lock else Icons.Outlined.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint =
                    if (secure) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                BasicTextField(
                    value = field,
                    onValueChange = {
                        field = it
                        if (it.text != value) onValueChange(it.text)
                    },
                    singleLine = true,
                    textStyle =
                        MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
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
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onReloadOrStop) {
                Icon(
                    imageVector = if (loading) Icons.Outlined.Close else Icons.Outlined.Refresh,
                    contentDescription =
                        stringResource(if (loading) R.string.browser_stop else R.string.browser_reload),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Box {
                IconButton(onClick = { isMenuOpen = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.show_more_actions),
                    )
                }
                DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
                    menu { isMenuOpen = false }
                }
            }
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
 * The list of detected files. Tap a card to open the download dialog; nothing downloads until the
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
    val (main, small) = onThisPage.partition { isMainMedia(it) }
    val earlier = onOtherPages.filter { isMainMedia(it) }
    var showSmall by remember { mutableStateOf(false) }
    // Half the screen height at most, so the list stays usable in landscape and on small screens.
    val listMaxHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.5f).coerceAtMost(440.dp)

    Column(
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.browser_detected_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = main.size.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            IconButton(onClick = onClose) {
                Icon(imageVector = Icons.Outlined.Close, contentDescription = stringResource(R.string.close))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(max = listMaxHeight),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            fun files(files: List<SniffedMedia>) =
                items(files, key = { it.key }) { media ->
                    DetectedCard(
                        media = media,
                        onOpen = { onOpen(media) },
                        onCopyLink = { onCopyLink(media) },
                        onRemove = { onRemove(media) },
                    )
                }

            if (onDownloadPage != null) item { DownloadPageCard(pageTitle, onDownloadPage) }
            if (main.isEmpty() && small.isEmpty()) item { DetectedEmptyState() }
            files(main)
            if (small.isNotEmpty()) {
                // Nothing else was found, so one of these may be what the user is looking for.
                if (main.isEmpty() || showSmall) files(small)
                else
                    item {
                        TextButton(onClick = { showSmall = true }) {
                            Text(stringResource(R.string.browser_show_small_files, small.size))
                        }
                    }
            }
            if (earlier.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.browser_earlier_pages),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                files(earlier)
            }
        }
        if (onThisPage.isNotEmpty() || earlier.isNotEmpty()) {
            TextButton(onClick = onClearAll, modifier = Modifier.padding(top = 8.dp)) {
                Text(text = stringResource(R.string.browser_clear_all))
            }
        }
    }
}

/** Large sites send their videos in pieces that cannot be downloaded one by one. yt-dlp knows them. */
@Composable
private fun DownloadPageCard(pageTitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.TravelExplore,
                contentDescription = null,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    text = stringResource(R.string.browser_download_page),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.browser_download_page_desc),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = pageTitle,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DetectedEmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.VideoFile,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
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

/** One detected file. Tapping the card opens the download dialog. */
@Composable
private fun DetectedCard(
    media: SniffedMedia,
    onOpen: () -> Unit,
    onCopyLink: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val sizeText = media.sizeText()
    val partsText = media.segments?.let { stringResource(R.string.browser_parts, it) }
    val qualityText = listOfNotNull(
        media.resolutionLabel ?: media.bitrateLabel ?: media.kind.label(),
        stringResource(R.string.browser_live).takeIf { media.isLive },
    ).joinToString(" · ")
    val details = listOfNotNull(media.host, sizeText, partsText, media.durationLabel).joinToString(" · ")

    Surface(
        onClick = onOpen,
        enabled = !media.isProtected,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = kindIcon(media.kind),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.fileName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        if (media.isProtected) stringResource(R.string.browser_protected) else qualityText,
                    style = MaterialTheme.typography.labelLarge,
                    color =
                        if (media.isProtected) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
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
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(imageVector = Icons.Outlined.MoreVert, contentDescription = null)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.download)) },
                        enabled = !media.isProtected,
                        onClick = {
                            menuOpen = false
                            onOpen()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.copy_link)) },
                        onClick = {
                            menuOpen = false
                            onCopyLink()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.remove)) },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SniffedMedia.sizeText(): String {
    val context = LocalContext.current
    return sizeBytes?.let { (if (sizeIsEstimate) "~" else "") + Formatter.formatShortFileSize(context, it) }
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
        icon = {
            Icon(
                imageVector = kindIcon(media.kind),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(text = stringResource(R.string.download)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.file_name)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text =
                        listOfNotNull(
                                media.resolutionLabel ?: media.bitrateLabel,
                                stringResource(R.string.browser_live).takeIf { media.isLive },
                                media.durationLabel,
                                media.sizeText(),
                            )
                            .joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Text(
                    text = media.host,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!isAudio) {
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .padding(top = 8.dp)
                                .toggleable(audioOnly, role = Role.Switch) { audioOnly = it },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.extract_audio),
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = audioOnly, onCheckedChange = null)
                    }
                }
            }
        },
    )
}

internal fun kindIcon(kind: SniffedKind) =
    when (kind) {
        SniffedKind.Video -> Icons.Outlined.VideoFile
        SniffedKind.Audio -> Icons.Outlined.AudioFile
        SniffedKind.Stream -> Icons.Outlined.LiveTv
    }
