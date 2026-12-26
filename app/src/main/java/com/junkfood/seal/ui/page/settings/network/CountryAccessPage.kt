package com.junkfood.seal.ui.page.settings.network

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.PreferenceSingleChoiceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.util.ProxyStore
import com.junkfood.seal.util.ProxyUse
import com.junkfood.seal.util.SavedProxy
import kotlinx.coroutines.launch

/** How to open videos that a site does not show in the country of the user. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryAccessPage(onNavigateBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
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

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.country_access)) },
                navigationIcon = { BackButton { onNavigateBack() } },
                actions = {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 16.dp).size(20.dp),
                            strokeWidth = 2.dp,
                        )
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
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(contentPadding = padding) {
            item { Explanation(R.string.country_access_why) }
            item { PreferenceSubtitle(text = stringResource(R.string.country_access_proxy)) }
            if (proxies.isEmpty()) item { Explanation(R.string.proxy_none_yet) }
            items(proxies, key = { it.id }) { proxy ->
                ProxyRow(
                    proxy = proxy,
                    isSelected = proxy.id == defaultId,
                    onClick = { ProxyStore.setDefault(proxy.id) },
                    modifier = Modifier.padding(start = 6.dp, end = 4.dp),
                ) {
                    IconButton(onClick = { edited = proxy }) {
                        Icon(Icons.Outlined.Edit, stringResource(R.string.edit))
                    }
                    IconButton(onClick = { removed = proxy }) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
                    }
                }
            }
            item {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(onClick = { isAdding = true }) {
                        Icon(Icons.Outlined.Add, null, Modifier.padding(end = 8.dp).size(18.dp))
                        Text(stringResource(R.string.proxy_add))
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
                listOf(
                        ProxyUse.WhenBlocked to R.string.proxy_when_blocked,
                        ProxyUse.Always to R.string.proxy_always,
                        ProxyUse.Never to R.string.proxy_never,
                    )
                    .forEach { (choice, textId) ->
                        item {
                            PreferenceSingleChoiceItem(
                                text = stringResource(textId),
                                selected = use == choice,
                                contentPadding = PaddingValues(12.dp),
                            ) {
                                use = choice
                                ProxyStore.use = choice
                            }
                        }
                    }
                item {
                    PreferenceSwitch(
                        title = stringResource(R.string.proxy_saves_data),
                        description = stringResource(R.string.proxy_saves_data_desc),
                        icon = Icons.Outlined.DataSaverOn,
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
    }

    if (isAdding) ProxyEditDialog(onDismiss = { isAdding = false })
    if (isImporting) ProxyImportDialog(onDismiss = { isImporting = false })
    if (isRemovingBroken) {
        SealDialog(
            onDismissRequest = { isRemovingBroken = false },
            title = { Text(stringResource(R.string.proxy_remove_broken_question)) },
            text = { Text(proxies.filterNot { it.works }.joinToString("\n") { it.address.hostAndPort }, maxLines = 12) },
            confirmButton = {
                ConfirmButton(text = stringResource(R.string.delete)) {
                    ProxyStore.removeBroken()
                    isRemovingBroken = false
                }
            },
            dismissButton = {
                DismissButton(text = stringResource(R.string.cancel)) { isRemovingBroken = false }
            },
        )
    }
    edited?.let { ProxyEditDialog(proxy = it, onDismiss = { edited = null }) }
    removed?.let { proxy ->
        SealDialog(
            onDismissRequest = { removed = null },
            title = { Text(stringResource(R.string.proxy_delete_question)) },
            text = { Text("${proxy.flag} ${proxy.label()}\n${proxy.address.hostAndPort}") },
            confirmButton = {
                ConfirmButton(text = stringResource(R.string.delete)) {
                    ProxyStore.remove(proxy.id)
                    removed = null
                }
            },
            dismissButton = {
                DismissButton(text = stringResource(R.string.cancel)) { removed = null }
            },
        )
    }
}

@Composable
private fun Explanation(textId: Int) =
    Text(
        text = stringResource(textId),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
