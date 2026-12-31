package com.junkfood.seal.ui.page.proxy

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.VpnKeyOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.WavingFlag
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.ProxyStore
import com.junkfood.seal.util.ProxySwitch
import com.junkfood.seal.util.SavedProxy
import kotlinx.coroutines.launch

/** The switch for proxies, which counts for the whole app, and the list of them. */
@Composable
fun ProxyPage(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val proxies by ProxyStore.flow.collectAsStateWithLifecycle()
    val active by activeProxy()
    val connectingId by ProxySwitch.connectingId.collectAsStateWithLifecycle()
    var savesData by remember { mutableStateOf(ProxyStore.savesData) }
    var isTesting by remember { mutableStateOf(false) }
    var isRemovingBroken by remember { mutableStateOf(false) }
    var isAdding by remember { mutableStateOf(false) }
    /** The user wanted to turn it on, but there was none. */
    var isAddingFirst by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var edited by remember { mutableStateOf<SavedProxy?>(null) }
    var removed by remember { mutableStateOf<SavedProxy?>(null) }

    // What the card says has to be true now, not when the app was last used.
    LaunchedEffect(Unit) { ProxySwitch.check() }

    SealPage(
        title = stringResource(R.string.proxy),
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
                            if (ProxySwitch.active?.works == false) ProxySwitch.check()
                        }
                    }
                ) {
                    Icon(Icons.Outlined.Refresh, stringResource(R.string.proxy_test_all))
                }
            }
        },
    ) {
        item {
            SwitchCard(
                active = active,
                connecting = proxies.firstOrNull { it.id == connectingId },
                next = remember(proxies, active) { ProxyStore.selected },
                modifier = Modifier.padding(horizontal = PageMargin).padding(top = 8.dp, bottom = 6.dp),
            ) {
                switchProxy(context, it, onAdd = { isAddingFirst = true })
            }
        }
        item { Explanation(R.string.proxy_about) }

        item { PreferenceSubtitle(text = stringResource(R.string.proxy_yours)) }
        if (proxies.isEmpty()) item { Explanation(R.string.proxy_none_yet) }
        else {
            item(key = "off") {
                ProxyOffRow(
                    isSelected = active == null && connectingId == null,
                    onClick = ProxySwitch::turnOff,
                    contentPadding = PaddingValues(start = PageMargin, end = 6.dp),
                )
            }
        }
        items(proxies, key = { it.id }) { proxy ->
            ProxyRow(
                proxy = proxy,
                isSelected = proxy.id == active?.id,
                isConnecting = proxy.id == connectingId,
                onClick = { ProxySwitch.connect(context, proxy) },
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
            item { PreferenceSubtitle(text = stringResource(R.string.settings)) }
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

        item { PreferenceSubtitle(text = stringResource(R.string.proxy_or_vpn)) }
        item { Explanation(R.string.proxy_or_vpn_desc) }

        item { PreferenceSubtitle(text = stringResource(R.string.proxy_safety)) }
        item { Explanation(R.string.proxy_safety_desc) }
    }

    if (isAdding) ProxyEditDialog(onDismiss = { isAdding = false })
    if (isAddingFirst) {
        ProxyEditDialog(
            onDismiss = { isAddingFirst = false },
            onSaved = { ProxySwitch.connect(context, it, isTested = it.works) },
        )
    }
    if (isImporting) ProxyImportDialog(onDismiss = { isImporting = false })
    edited?.let { ProxyEditDialog(proxy = it, onDismiss = { edited = null }) }
    if (isRemovingBroken) {
        DeleteProxyDialog(
            title = stringResource(R.string.proxy_remove_broken_question),
            text = proxies.filterNot { it.works }.joinToString("\n") { it.address.hostAndPort },
            onDismiss = { isRemovingBroken = false },
        ) {
            if (active?.works == false) ProxySwitch.turnOff()
            ProxyStore.removeBroken()
        }
    }
    removed?.let { proxy ->
        DeleteProxyDialog(
            title = stringResource(R.string.proxy_delete_question),
            text = "${proxy.flag} ${proxy.label}\n${proxy.address.hostAndPort}",
            onDismiss = { removed = null },
        ) {
            if (proxy.id == active?.id || proxy.id == connectingId) ProxySwitch.turnOff()
            ProxyStore.remove(proxy.id)
        }
    }
}

/** Says whether the proxy is on. The whole card is the switch. */
@Composable
private fun SwitchCard(
    active: SavedProxy?,
    connecting: SavedProxy?,
    next: SavedProxy?,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit,
) {
    val isOn = active != null || connecting != null
    val shown = connecting ?: active
    val title =
        when {
            connecting != null -> R.string.proxy_connecting
            active != null -> R.string.proxy_on
            else -> R.string.proxy_off
        }
    val description =
        when {
            shown != null && shown === active && !shown.works -> stringResource(R.string.proxy_not_working)
            shown != null && shown === active ->
                shown.label + " · " + stringResource(R.string.proxy_millis, shown.millis)
            shown != null -> shown.label
            next != null -> stringResource(R.string.proxy_next, next.label)
            else -> stringResource(R.string.proxy_off_desc)
        }
    val isBroken = connecting == null && active?.works == false
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .toggleable(value = isOn, role = Role.Switch, onValueChange = onChange),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProxyBadge(proxy = shown, isConnecting = connecting != null)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(text = stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                        if (isBroken) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(checked = isOn, onCheckedChange = null)
        }
    }
}

/** The flag of [proxy] in a circle, or a key while there is none. */
@Composable
private fun ProxyBadge(proxy: SavedProxy?, isConnecting: Boolean) {
    val color by
        animateColorAsState(
            if (proxy != null && !isConnecting) MaterialTheme.sealColors.success.copy(alpha = 0.16f)
            else MaterialTheme.colorScheme.surfaceContainerHighest,
            label = "badge",
        )
    Surface(modifier = Modifier.size(44.dp), shape = CircleShape, color = color) {
        AnimatedContent(
            targetState = if (isConnecting) null else proxy?.flag.orEmpty(),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentAlignment = Alignment.Center,
            label = "flag",
        ) { flag ->
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                when {
                    flag == null -> LoadingSpinner(size = 20.dp)
                    flag.isEmpty() ->
                        Icon(
                            imageVector = Icons.Outlined.VpnKey,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    else -> Text(text = flag, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

/** For the top of Home: says whether the proxy is on, and opens its page. */
@Composable
fun ProxyButton(onClick: () -> Unit) {
    val active by activeProxy()
    val connectingId by ProxySwitch.connectingId.collectAsStateWithLifecycle()
    val proxy = active
    val text =
        when {
            connectingId != null -> stringResource(R.string.proxy_connecting)
            proxy == null -> stringResource(R.string.proxy_off)
            else -> stringResource(R.string.proxy_on) + ", " + proxy.label
        }
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = text }) {
        AnimatedContent(
            // Not again when only the time of the last test has changed.
            targetState = if (connectingId != null) null else proxy?.run { country.ifEmpty { "?" } to works } ?: ("" to true),
            transitionSpec = { fadeIn() + scaleIn(initialScale = 0.7f) togetherWith fadeOut() },
            contentAlignment = Alignment.Center,
            label = "proxy",
        ) { shown ->
            when {
                shown == null -> LoadingSpinner(size = 20.dp)
                shown.first.isEmpty() -> Icon(Icons.Outlined.VpnKey, contentDescription = null)
                !shown.second ->
                    Icon(Icons.Outlined.VpnKeyOff, null, tint = MaterialTheme.colorScheme.error)
                // It is on, but nobody knows where.
                shown.first == "?" ->
                    Icon(Icons.Outlined.VpnKey, null, tint = MaterialTheme.sealColors.success)
                else -> WavingFlag(flag = SavedProxy.flagOf(shown.first))
            }
        }
    }
}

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
