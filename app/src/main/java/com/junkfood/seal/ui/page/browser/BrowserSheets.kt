@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.junkfood.seal.ui.page.browser

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.page.settings.network.label
import com.junkfood.seal.util.BROWSER_AD_BLOCK
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.makeToast

@Composable
internal fun BrowserSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        // Centred on tablets
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { content() }
    }
}

/** The entries of the menu next to the address. */
@Composable
internal fun BrowserMenu(
    tab: BrowserTab,
    onClose: () -> Unit,
    onNewTab: () -> Unit,
    onSavedPages: () -> Unit,
    onFind: () -> Unit,
    onChooseProxy: () -> Unit,
    onClearData: () -> Unit,
) {
    val context = LocalContext.current
    val bookmarks by BrowserStore.bookmarks.collectAsStateWithLifecycle()
    var blockAds by remember { mutableStateOf(BROWSER_AD_BLOCK.getBoolean()) }

    @Composable
    fun Entry(textId: Int, isChecked: Boolean? = null, onClick: () -> Unit) =
        DropdownMenuItem(
            text = { Text(stringResource(textId)) },
            trailingIcon = isChecked?.let { { Checkbox(checked = it, onCheckedChange = null) } },
            onClick = {
                onClose()
                onClick()
            },
        )

    Entry(R.string.browser_new_tab, onClick = onNewTab)
    Entry(R.string.browser_bookmarks_history, onClick = onSavedPages)
    Entry(R.string.browser_bookmark_page, isChecked = bookmarks.any { it.url == tab.url }) {
        BrowserStore.toggleBookmark(SavedPage(tab.url, tab.title))
    }
    HorizontalDivider()
    Entry(R.string.browser_find, onClick = onFind)
    Entry(R.string.browser_desktop_site, isChecked = tab.isDesktop) {
        tab.showDesktopSite(!tab.isDesktop)
    }
    Entry(R.string.browser_block_ads, isChecked = blockAds) {
        blockAds = !blockAds
        BROWSER_AD_BLOCK.updateBoolean(blockAds)
        tab.webView?.reload()
    }
    if (BrowserProxy.isSupported) {
        DropdownMenuItem(
            text = {
                val proxy = BrowserProxy.current
                Text(
                    if (proxy == null) stringResource(R.string.browser_proxy_off)
                    else stringResource(R.string.browser_proxy_on, "${proxy.flag} ${proxy.label()}")
                )
            },
            onClick = {
                onClose()
                onChooseProxy()
            },
        )
    }
    HorizontalDivider()
    Entry(R.string.share) { context.sharePage(tab.url) }
    Entry(R.string.browser_open_other) { context.openInOtherBrowser(tab.url) }
    Entry(R.string.browser_clear_data, onClick = onClearData)
}

private fun Context.sharePage(url: String) =
    startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url),
            null,
        )
    )

private fun Context.openInOtherBrowser(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { makeToast(R.string.browser_no_app) }
}

/** Shown while the browser is only open to sign in for downloads. */
@Composable
internal fun SignInBar(onDone: () -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.browser_sign_in_hint),
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        TextButton(
            onClick = onDone,
            colors =
                ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
        ) {
            Text(text = stringResource(R.string.browser_done), fontWeight = FontWeight.Bold)
        }
    }
}

/** Searches the text of the page. */
@Composable
internal fun FindBar(tab: BrowserTab, onClose: () -> Unit) {
    val webView = tab.webView
    var text by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    DisposableEffect(webView) {
        webView?.setFindListener { active, count, isDone ->
            if (isDone) matches = if (count == 0) "0/0" else "${active + 1}/$count"
        }
        onDispose { webView?.setFindListener(null) }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                if (it.isEmpty()) matches = ""
                webView?.findAllAsync(it)
            },
            placeholder = { Text(stringResource(R.string.browser_find)) },
            trailingIcon = { Text(matches, modifier = Modifier.padding(end = 12.dp)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { webView?.findNext(true) }),
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        IconButton(onClick = { webView?.findNext(false) }) {
            Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.browser_find_previous))
        }
        IconButton(onClick = { webView?.findNext(true) }) {
            Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.browser_find_next))
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Outlined.Close, stringResource(R.string.close))
        }
    }
}

/** Shown instead of a page whose process ended. The other tabs and the app go on. */
@Composable
internal fun CrashedPage(onReload: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.browser_page_crashed),
            style = MaterialTheme.typography.titleMedium,
        )
        Button(onClick = onReload) { Text(stringResource(R.string.browser_reload)) }
    }
}

private val sheetWidth = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(bottom = 16.dp)

@Composable
private fun SheetTitle(text: String) =
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(horizontal = 16.dp),
    )

/** One page with a button to close or forget it. */
@Composable
private fun PageRow(
    title: String,
    url: String,
    isCurrent: Boolean = false,
    removeText: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    ListItem(
        headlineContent = {
            Text(
                text = title.ifBlank { url },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (isCurrent) FontWeight.Bold else null,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Unspecified,
            )
        },
        supportingContent = { Text(text = url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            IconButton(onClick = onRemove) { Icon(Icons.Outlined.Close, removeText) }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
internal fun TabsContent(onNewTab: () -> Unit, onShow: (BrowserTab) -> Unit) {
    Column(modifier = sheetWidth) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) { SheetTitle(stringResource(R.string.browser_nav_tabs)) }
            TextButton(onClick = onNewTab, modifier = Modifier.padding(end = 8.dp)) {
                Text(stringResource(R.string.browser_new_tab))
            }
        }
        LazyColumn(modifier = Modifier.heightIn(max = listHeight())) {
            items(BrowserSession.tabs, key = { it.id }) { tab ->
                PageRow(
                    title = tab.title,
                    url = tab.url,
                    isCurrent = tab === BrowserSession.current,
                    removeText = stringResource(R.string.close),
                    onClick = { onShow(tab) },
                    onRemove = { BrowserSession.close(tab) },
                )
            }
        }
    }
}

@Composable
private fun listHeight() = (LocalConfiguration.current.screenHeightDp.dp * 0.6f).coerceAtMost(520.dp)

/** Bookmarks and history. */
@Composable
internal fun SavedPagesContent(onOpen: (String) -> Unit) {
    val bookmarks by BrowserStore.bookmarks.collectAsStateWithLifecycle()
    val history by BrowserStore.history.collectAsStateWithLifecycle()
    var selected by remember { mutableIntStateOf(if (bookmarks.isEmpty()) 1 else 0) }
    val pages = if (selected == 0) bookmarks else history
    Column(modifier = sheetWidth) {
        PrimaryTabRow(selectedTabIndex = selected, containerColor = Color.Transparent) {
            listOf(R.string.browser_bookmarks, R.string.browser_history).forEachIndexed { index, title ->
                Tab(
                    selected = selected == index,
                    onClick = { selected = index },
                    text = { Text(stringResource(title)) },
                )
            }
        }
        LazyColumn(modifier = Modifier.heightIn(min = 160.dp, max = listHeight())) {
            if (pages.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.browser_nothing_saved),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
            items(pages, key = { it.url }) { page ->
                PageRow(
                    title = page.title,
                    url = page.url,
                    removeText = stringResource(R.string.remove),
                    onClick = { onOpen(page.url) },
                    onRemove = {
                        if (selected == 0) BrowserStore.removeBookmark(page.url)
                        else BrowserStore.removeFromHistory(page.url)
                    },
                )
            }
        }
    }
}

/** What can be done with a link or an image that the user pressed. */
@Composable
internal fun LongPressContent(
    target: LongPressTarget,
    onOpenInNewTab: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onDownloadLink: (String) -> Unit,
    onDownloadImage: (String) -> Unit,
) {
    @Composable
    fun Entry(textId: Int, onClick: () -> Unit) =
        ListItem(
            headlineContent = { Text(stringResource(textId)) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClick = onClick),
        )
    Column(modifier = sheetWidth) {
        Text(
            text = (target.link ?: target.image).orEmpty().take(300),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        target.link?.let { link ->
            Entry(R.string.browser_open_new_tab) { onOpenInNewTab(link) }
            Entry(R.string.copy_link) { onCopyLink(link) }
            Entry(R.string.browser_download_link) { onDownloadLink(link) }
        }
        target.image?.let { image ->
            Entry(R.string.browser_download_image) { onDownloadImage(image) }
        }
    }
}

/** Name and size of a file that a page offers. */
@Composable
internal fun FileDownloadDialog(
    file: FileToDownload,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember(file) { mutableStateOf(file.name) }
    SealDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            ConfirmButton(text = stringResource(R.string.download), enabled = name.isNotBlank()) {
                onConfirm(name)
            }
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismiss)
        },
        icon = {
            Icon(
                Icons.AutoMirrored.Outlined.InsertDriveFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(text = stringResource(R.string.download)) },
        text = {
            Column {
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
                                Uri.parse(file.url).host,
                                file.sizeBytes?.let { Formatter.formatShortFileSize(context, it) }
                                    ?: stringResource(R.string.browser_size_unknown),
                            )
                            .joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
    )
}

/** Cookies are off at first: they also hold the logins that the app uses for downloads. */
@Composable
internal fun ClearDataDialog(onDismiss: () -> Unit, onCleared: () -> Unit) {
    val context = LocalContext.current
    var clearHistory by remember { mutableStateOf(true) }
    var clearCookies by remember { mutableStateOf(false) }

    @Composable
    fun Choice(textId: Int, isChecked: Boolean, onChange: (Boolean) -> Unit) =
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .toggleable(isChecked, role = Role.Checkbox, onValueChange = onChange)
                    .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = isChecked, onCheckedChange = null)
            Text(text = stringResource(textId), modifier = Modifier.padding(start = 12.dp))
        }

    SealDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.browser_clear),
                enabled = clearHistory || clearCookies,
            ) {
                if (clearHistory) {
                    BrowserStore.clearHistory()
                    onCleared()
                }
                if (clearCookies) {
                    CookieManager.getInstance().removeAllCookies(null)
                    // Many sites keep the login here.
                    WebStorage.getInstance().deleteAllData()
                }
                context.makeToast(R.string.browser_data_cleared)
                onDismiss()
            }
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismiss)
        },
        title = { Text(stringResource(R.string.browser_clear_data)) },
        text = {
            Column {
                Choice(R.string.browser_clear_history, clearHistory) { clearHistory = it }
                Choice(R.string.browser_clear_cookies, clearCookies) { clearCookies = it }
            }
        },
    )
}
