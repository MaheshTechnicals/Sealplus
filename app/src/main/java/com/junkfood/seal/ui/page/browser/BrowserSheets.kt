@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.junkfood.seal.ui.page.browser

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.EmptyState
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.SearchField
import com.junkfood.seal.ui.component.SegmentedChoice
import com.junkfood.seal.ui.component.TextButtonWithIcon
import com.junkfood.seal.util.BROWSER_AD_BLOCK
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.ProxySwitch
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.shortSizeText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowserSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    SealModalBottomSheet(onDismissRequest = onDismiss, contentPadding = PaddingValues()) {
        content()
    }
}

/** What a sheet is about, with the buttons for the whole sheet. */
@Composable
internal fun SheetHeader(
    title: String,
    count: Int? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = PageMargin, end = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        actions()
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
    fun Entry(textId: Int, icon: ImageVector, onClick: () -> Unit) =
        SealMenuItem(stringResource(textId), icon) {
            onClose()
            onClick()
        }

    @Composable
    fun Switchable(textId: Int, icon: ImageVector, isOn: Boolean, onClick: () -> Unit) =
        SwitchableMenuItem(stringResource(textId), icon, isOn) {
            onClose()
            onClick()
        }

    Entry(R.string.browser_new_tab, Icons.Outlined.Add, onNewTab)
    Entry(R.string.browser_bookmarks_history, Icons.Outlined.Bookmarks, onSavedPages)
    Switchable(
        R.string.browser_bookmark_page,
        Icons.Outlined.BookmarkBorder,
        isOn = bookmarks.any { it.url == tab.url },
    ) {
        BrowserStore.toggleBookmark(SavedPage(tab.url, tab.title))
    }
    MenuDivider()
    Entry(R.string.browser_find, Icons.Outlined.FindInPage, onFind)
    Switchable(
        R.string.browser_desktop_site,
        Icons.Outlined.DesktopWindows,
        isOn = tab.isDesktop,
    ) {
        tab.showDesktopSite(!tab.isDesktop)
    }
    Switchable(R.string.browser_block_ads, Icons.Outlined.Block, isOn = blockAds) {
        blockAds = !blockAds
        BROWSER_AD_BLOCK.updateBoolean(blockAds)
        tab.webView?.reload()
    }
    if (BrowserProxy.isSupported) {
        val proxy = ProxySwitch.active
        SealMenuItem(
            if (proxy == null) stringResource(R.string.browser_proxy_off)
            else stringResource(R.string.browser_proxy_on, "${proxy.flag} ${proxy.label}"),
            Icons.Outlined.Public,
        ) {
            onClose()
            onChooseProxy()
        }
    }
    MenuDivider()
    Entry(R.string.share, Icons.Outlined.Share) { context.sharePage(tab.url) }
    Entry(R.string.browser_open_other, Icons.AutoMirrored.Outlined.OpenInNew) {
        context.openInOtherBrowser(tab.url)
    }
    Entry(R.string.browser_clear_data, Icons.Outlined.DeleteSweep, onClearData)
}

@Composable
private fun MenuDivider() =
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 4.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )

/** Like [SealMenuItem], for what is on or off. */
@Composable
private fun SwitchableMenuItem(
    text: String,
    icon: ImageVector,
    isOn: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text = text, style = MaterialTheme.typography.bodyMedium) },
        onClick = onClick,
        modifier = Modifier.semantics { toggleableState = ToggleableState(isOn) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = { Checkbox(checked = isOn, onCheckedChange = null) },
        colors =
            MenuDefaults.itemColors(
                textColor = MaterialTheme.colorScheme.onSurface,
                leadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
    )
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
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(start = PageMargin, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.browser_sign_in_hint),
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = onDone) { Text(stringResource(R.string.browser_done)) }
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
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchField(
            value = text,
            onValueChange = {
                text = it
                if (it.isEmpty()) matches = ""
                webView?.findAllAsync(it)
            },
            placeholder = stringResource(R.string.browser_find),
            onSearch = { webView?.findNext(true) },
            modifier = Modifier.weight(1f).padding(end = 4.dp),
            focusRequester = focus,
        ) {
            Text(
                text = matches,
                modifier = Modifier.padding(end = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        FindButton(Icons.Outlined.KeyboardArrowUp, R.string.browser_find_previous) {
            webView?.findNext(false)
        }
        FindButton(Icons.Outlined.KeyboardArrowDown, R.string.browser_find_next) {
            webView?.findNext(true)
        }
        FindButton(Icons.Outlined.Close, R.string.close, onClose)
    }
}

@Composable
private fun FindButton(icon: ImageVector, textId: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(textId),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Shown instead of a page whose process ended. The other tabs and the app go on. */
@Composable
internal fun CrashedPage(onReload: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyState(text = stringResource(R.string.browser_page_crashed))
        Button(onClick = onReload) { Text(stringResource(R.string.browser_reload)) }
    }
}

/** One page with a button to close or forget it. */
@Composable
private fun PageRow(
    title: String,
    url: String,
    removeText: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .clip(MaterialTheme.shapes.medium)
                .then(
                    if (isCurrent)
                        Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .semantics { selected = true }
                    else Modifier
                )
                .clickable(onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(
                text = title.ifBlank { url },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = removeText,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun TabsContent(onNewTab: () -> Unit, onShow: (BrowserTab) -> Unit, onCloseAll: () -> Unit) {
    Column {
        SheetHeader(title = stringResource(R.string.browser_nav_tabs), count = BrowserSession.tabs.size) {
            if (BrowserSession.tabs.size > 1) {
                IconButton(onClick = onCloseAll) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = stringResource(R.string.browser_close_all_tabs),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButtonWithIcon(
                icon = Icons.Outlined.Add,
                text = stringResource(R.string.browser_new_tab),
                onClick = onNewTab,
            )
        }
        LazyColumn(
            modifier = Modifier.heightIn(max = listHeight()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(BrowserSession.tabs, key = { it.id }) { tab ->
                PageRow(
                    title = tab.title,
                    url = tab.url,
                    removeText = stringResource(R.string.close),
                    onClick = { onShow(tab) },
                    onRemove = { BrowserSession.close(tab) },
                    modifier = Modifier.animateItem(),
                    isCurrent = tab === BrowserSession.current,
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
    var areBookmarksShown by remember { mutableStateOf(bookmarks.isNotEmpty()) }
    val pages = if (areBookmarksShown) bookmarks else history
    Column {
        SegmentedChoice(
            options = listOf(true, false),
            selected = areBookmarksShown,
            label = {
                stringResource(if (it) R.string.browser_bookmarks else R.string.browser_history)
            },
            onSelect = { areBookmarksShown = it },
            modifier =
                Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(bottom = 8.dp),
        )
        LazyColumn(
            // Never lower than the drawing for an empty list, also when the phone lies on its side.
            modifier = Modifier.heightIn(min = 200.dp, max = listHeight().coerceAtLeast(200.dp))
        ) {
            if (pages.isEmpty()) {
                item { EmptyState(text = stringResource(R.string.browser_nothing_saved)) }
            }
            items(pages, key = { it.url }) { page ->
                PageRow(
                    title = page.title,
                    url = page.url,
                    removeText = stringResource(R.string.remove),
                    onClick = { onOpen(page.url) },
                    onRemove = {
                        if (areBookmarksShown) BrowserStore.removeBookmark(page.url)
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
    fun Entry(textId: Int, icon: ImageVector, onClick: () -> Unit) =
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = PageMargin, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(textId),
                modifier = Modifier.padding(start = 16.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
        }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(
            text = (target.link ?: target.image).orEmpty().take(300),
            modifier = Modifier.padding(horizontal = PageMargin).padding(bottom = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        target.link?.let { link ->
            Entry(R.string.browser_open_new_tab, Icons.AutoMirrored.Outlined.OpenInNew) {
                onOpenInNewTab(link)
            }
            Entry(R.string.copy_link, Icons.Outlined.Link) { onCopyLink(link) }
            Entry(R.string.browser_download_link, Icons.Outlined.FileDownload) {
                onDownloadLink(link)
            }
        }
        target.image?.let { image ->
            Entry(R.string.browser_download_image, Icons.Outlined.Image) { onDownloadImage(image) }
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
        title = { Text(text = stringResource(R.string.download)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                FileNameField(name = name, onNameChange = { name = it })
                Text(
                    text =
                        listOfNotNull(
                                Uri.parse(file.url).host,
                                file.sizeBytes?.let { shortSizeText(context, it) }
                                    ?: stringResource(R.string.browser_size_unknown),
                            )
                            .joinToString(" · "),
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
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = isChecked, onCheckedChange = null)
            Text(
                text = stringResource(textId),
                modifier = Modifier.padding(start = 14.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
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
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Choice(R.string.browser_clear_history, clearHistory) { clearHistory = it }
                Choice(R.string.browser_clear_cookies, clearCookies) { clearCookies = it }
            }
        },
    )
}
