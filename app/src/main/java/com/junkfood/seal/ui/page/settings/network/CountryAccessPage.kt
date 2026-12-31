package com.junkfood.seal.ui.page.settings.network

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.DestructiveButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.FilledButtonWithIcon
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PreferenceSingleChoiceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.util.ProxyStore
import com.junkfood.seal.util.ProxyUse
import com.junkfood.seal.util.SavedProxy
import kotlinx.coroutines.launch

/** How to open videos that a site does not show in the country of the user. */
@Composable
fun CountryAccessPage(onNavigateBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val proxies by ProxyStore.flow.collectAsStateWithLifecycle()
    val favouriteId by ProxyStore.favouriteId.collectAsStateWithLifecycle()
    val defaultId = remember(proxies, favouriteId) { ProxyStore.default?.id }
    var use by remember { mutableStateOf(ProxyStore.use) }
    var savesData by remember { mutableStateOf(ProxyStore.savesData) }
    var isTesting by remember { mutableStateOf(false) }
    var isRemovingBroken by remember { mutableStateOf(false) }
    var isAdding by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var edited by remember { mutableStateOf<SavedProxy?>(null) }
    var removed by remember { mutableStateOf<SavedProxy?>(null) }

    SealPage(
        title = stringResource(R.string.country_access),
        onNavigateBack = onNavigateBack,
        actions = {
            if (isTesting) {
                LoadingSpinner(modifier = Modifier.padding(horizontal = 14.dp), size = 20.dp)
            } else if (proxies.isNotEmpty()) {
                IconButton(
                    onClick = {
                        isTesting = true
                        scope.launch {
                            testAndSave(proxies)
                            isTesting = false
                        }
                    }
                ) {
                    Icon(Icons.Outlined.Refresh, stringResource(R.string.proxy_test_all))
                }
            }
        },
    ) {
        item { Explanation(R.string.country_access_why) }

        item { PreferenceSubtitle(text = stringResource(R.string.country_access_proxy)) }
        if (proxies.isEmpty()) item { Explanation(R.string.proxy_none_yet) }
        items(proxies, key = { it.id }) { proxy ->
            ProxyRow(
                proxy = proxy,
                isSelected = proxy.id == defaultId,
                onClick = { ProxyStore.setDefault(proxy.id) },
                modifier = Modifier.animateItem(),
                contentPadding = PaddingValues(start = PageMargin, end = 6.dp),
            ) {
                MoreMenu { close ->
                    SealMenuItem(stringResource(R.string.edit), Icons.Outlined.Edit) {
                        close()
                        edited = proxy
                    }
                    SealMenuItem(
                        stringResource(R.string.delete),
                        Icons.Outlined.Delete,
                        isDestructive = true,
                    ) {
                        close()
                        removed = proxy
                    }
                }
            }
        }
        item {
            FlowRow(
                modifier = Modifier.padding(horizontal = PageMargin, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledButtonWithIcon(
                    icon = Icons.Outlined.Add,
                    text = stringResource(R.string.proxy_add),
                ) {
                    isAdding = true
                }
                TextButton(onClick = { isImporting = true }) {
                    Text(stringResource(R.string.proxy_import))
                }
                if (proxies.size > 1 && proxies.any { !it.works } && !isTesting) {
                    TextButton(onClick = { isRemovingBroken = true }) {
                        Text(stringResource(R.string.proxy_remove_broken))
                    }
                }
            }
        }
        if (proxies.isNotEmpty()) {
            item { Explanation(R.string.proxy_default_desc) }

            item { PreferenceSubtitle(text = stringResource(R.string.proxy_when)) }
            items(ProxyUseTexts) { (choice, textId) ->
                PreferenceSingleChoiceItem(
                    text = stringResource(textId),
                    selected = use == choice,
                ) {
                    use = choice
                    ProxyStore.use = choice
                }
            }
            item {
                PreferenceSwitch(
                    title = stringResource(R.string.proxy_saves_data),
                    description = stringResource(R.string.proxy_saves_data_desc),
                    isChecked = savesData,
                ) {
                    savesData = !savesData
                    ProxyStore.savesData = savesData
                }
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.country_access_vpn)) }
        item { Explanation(R.string.country_access_vpn_desc) }

        item { PreferenceSubtitle(text = stringResource(R.string.country_access_safety)) }
        item { Explanation(R.string.country_access_safety_desc) }
    }

    if (isAdding) ProxyEditDialog(onDismiss = { isAdding = false })
    if (isImporting) ProxyImportDialog(onDismiss = { isImporting = false })
    edited?.let { ProxyEditDialog(proxy = it, onDismiss = { edited = null }) }
    if (isRemovingBroken) {
        DeleteProxyDialog(
            title = stringResource(R.string.proxy_remove_broken_question),
            text = proxies.filterNot { it.works }.joinToString("\n") { it.address.hostAndPort },
            onDismiss = { isRemovingBroken = false },
        ) {
            ProxyStore.removeBroken()
        }
    }
    removed?.let { proxy ->
        DeleteProxyDialog(
            title = stringResource(R.string.proxy_delete_question),
            text = "${proxy.flag} ${proxy.label()}\n${proxy.address.hostAndPort}",
            onDismiss = { removed = null },
        ) {
            ProxyStore.remove(proxy.id)
        }
    }
}

private val ProxyUseTexts =
    listOf(
        ProxyUse.WhenBlocked to R.string.proxy_when_blocked,
        ProxyUse.Always to R.string.proxy_always,
        ProxyUse.Never to R.string.proxy_never,
    )

@Composable
private fun DeleteProxyDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    SealDialog(
        onDismissRequest = onDismiss,
        icon = Icons.Outlined.Delete,
        isDanger = true,
        title = { Text(title) },
        text = { Text(text, maxLines = 12, overflow = TextOverflow.Ellipsis) },
        confirmButton = {
            DestructiveButton(text = stringResource(R.string.delete)) {
                onDelete()
                onDismiss()
            }
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismiss)
        },
    )
}

@Composable
private fun Explanation(textId: Int) =
    Text(
        text = stringResource(textId),
        modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
