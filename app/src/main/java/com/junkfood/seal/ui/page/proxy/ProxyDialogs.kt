package com.junkfood.seal.ui.page.proxy

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.isDigitsOnly
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SingleSelectChip
import com.junkfood.seal.ui.page.settings.DialogDescription
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.CountryAccess
import com.junkfood.seal.util.ProxyAddress
import com.junkfood.seal.util.LocalNetwork
import com.junkfood.seal.util.ProxyStore
import com.junkfood.seal.util.ProxySwitch
import com.junkfood.seal.util.SavedProxy
import com.junkfood.seal.util.proxyErrorText
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** The proxy that the whole app uses now, or null while the switch is off. */
@Composable
internal fun activeProxy(): State<SavedProxy?> =
    ProxySwitch.activeFlow.collectAsStateWithLifecycle(ProxySwitch.active)

/** For every switch in the app that shows it. [onAdd] is called when there is no proxy yet. */
internal fun switchProxy(context: Context, isOn: Boolean, onAdd: () -> Unit) {
    when {
        !isOn -> ProxySwitch.turnOff()
        ProxyStore.selected == null -> onAdd()
        else -> ProxySwitch.connect(context)
    }
}

/** "1.2.3.4:8080 · 320 ms" */
@Composable
internal fun SavedProxy.details(): String =
    listOfNotNull(
            address.hostAndPort,
            "SOCKS5".takeIf { address.isSocks },
            if (works) stringResource(R.string.proxy_millis, millis)
            else stringResource(R.string.proxy_not_working),
        )
        .joinToString(" · ")

/**
 * Adds a proxy, or changes [proxy]. "Save" tests it first, which also finds its country. One that
 * does not work can still be saved.
 */
@Composable
fun ProxyEditDialog(
    proxy: SavedProxy? = null,
    onDismiss: () -> Unit,
    onSaved: (SavedProxy) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSocks by remember { mutableStateOf(proxy?.address?.isSocks ?: false) }
    var host by remember { mutableStateOf(proxy?.address?.host.orEmpty()) }
    var port by remember { mutableStateOf(proxy?.address?.port?.toString().orEmpty()) }
    var user by remember { mutableStateOf(proxy?.address?.user.orEmpty()) }
    var password by remember { mutableStateOf(proxy?.address?.password.orEmpty()) }
    var isPasswordShown by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    /** The last test, and for which address it was. */
    var tested by remember { mutableStateOf<Pair<ProxyAddress, Result<SavedProxy>>?>(null) }

    val address =
        ProxyAddress.parse("${if (host.contains(':')) "[$host]" else host.trim()}:$port")
            ?.copy(isSocks = isSocks, user = user.trim(), password = password)
    val result = tested?.takeIf { it.first == address }?.second

    fun save(checked: SavedProxy) {
        ProxyStore.save(checked)
        onSaved(ProxyStore.list.firstOrNull { it.address == checked.address } ?: checked)
        onDismiss()
    }

    fun test(isForSaving: Boolean) {
        val current = address ?: return
        isTesting = true
        scope.launch {
            val candidate = proxy?.copy(address = current) ?: SavedProxy(address = current)
            LocalNetwork.askAgain()
            LocalNetwork.allows(current.host)
            val outcome = withContext(Dispatchers.IO) { ProxyStore.test(candidate) }
            isTesting = false
            tested = current to outcome
            if (isForSaving) outcome.onSuccess(::save)
        }
    }

    SealDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (proxy == null) R.string.proxy_add else R.string.proxy_edit))
        },
        confirmButton = {
            val hasFailed = result?.isFailure == true
            ConfirmButton(
                text = stringResource(if (hasFailed) R.string.proxy_save_anyway else R.string.save),
                enabled = address != null && !isTesting,
            ) {
                val checked = result?.getOrNull()
                when {
                    checked != null -> save(checked)
                    hasFailed && address != null ->
                        save(
                            (proxy ?: SavedProxy(address = address))
                                .copy(address = address, works = false, country = "")
                        )
                    else -> test(isForSaving = true)
                }
            }
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismiss)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProxyTypeChoice(isSocks = isSocks, onChange = { isSocks = it })
                OutlinedTextField(
                    value = host,
                    onValueChange = { text ->
                        // Providers give the whole address in one piece. While it is typed letter
                        // by letter, the port is not complete yet.
                        val pasted = ProxyAddress.parse(text).takeIf { text.length > host.length + 1 }
                        if (pasted == null) host = text
                        else {
                            host = pasted.host
                            port = pasted.port.toString()
                            if (text.contains("://")) isSocks = pasted.isSocks
                            if (pasted.user.isNotEmpty()) {
                                user = pasted.user
                                password = pasted.password
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.proxy_host)) },
                    singleLine = true,
                    keyboardOptions =
                        KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = port,
                    onValueChange = { if (it.length <= 5 && it.isDigitsOnly()) port = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.proxy_port)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.proxy_user)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.proxy_password)) },
                    singleLine = true,
                    visualTransformation =
                        if (isPasswordShown) VisualTransformation.None
                        else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isPasswordShown = !isPasswordShown }) {
                            Icon(
                                imageVector =
                                    if (isPasswordShown) Icons.Outlined.VisibilityOff
                                    else Icons.Outlined.Visibility,
                                contentDescription = stringResource(R.string.proxy_show_password),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = MaterialTheme.shapes.medium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { test(isForSaving = false) },
                        enabled = address != null && !isTesting,
                    ) {
                        Text(stringResource(R.string.proxy_test))
                    }
                    if (isTesting) {
                        LoadingSpinner(modifier = Modifier.padding(start = 14.dp), size = 18.dp)
                    }
                    result?.let {
                        Text(
                            text =
                                it.fold(
                                    { ok ->
                                        "${ok.flag} ${ok.countryName} · " +
                                            stringResource(R.string.proxy_millis, ok.millis)
                                    },
                                    { error -> context.proxyErrorText(error) },
                                ),
                            modifier = Modifier.weight(1f).padding(start = 14.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                if (it.isSuccess) MaterialTheme.sealColors.success
                                else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun ProxyTypeChoice(isSocks: Boolean, onChange: (Boolean) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false to "HTTP / HTTPS", true to "SOCKS5").forEach { (value, label) ->
            SingleSelectChip(
                selected = isSocks == value,
                onClick = { onChange(value) },
                label = { Text(label) },
            )
        }
    }

/** Adds many proxies at once: from the text of a provider, or from the link to such a text. */
@Composable
fun ProxyImportDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var isSocks by remember { mutableStateOf(false) }
    var isRunning by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    fun import() {
        isRunning = true
        status = null
        scope.launch {
            val addresses =
                withContext(Dispatchers.IO) {
                    runCatching { CountryAccess.readList(downloadIfLink(text.trim()), isSocks) }
                }
            addresses
                .onFailure { status = context.getString(R.string.proxy_list_not_loaded, it.message) }
                .onSuccess { list ->
                    if (list.isEmpty()) status = context.getString(R.string.proxy_list_empty)
                    else {
                        val works = testAndSave(list.map { SavedProxy(address = it) })
                        status = context.getString(R.string.proxy_list_done, works, list.size)
                        text = ""
                    }
                }
            isRunning = false
        }
    }

    SealDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.proxy_import)) },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.proxy_import_button),
                enabled = text.isNotBlank() && !isRunning,
                onClick = ::import,
            )
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.close), onClick = onDismiss)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = stringResource(R.string.proxy_import_desc))
                ProxyTypeChoice(isSocks = isSocks, onChange = { isSocks = it })
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                    placeholder = { Text("host:port:username:password") },
                    minLines = 3,
                    keyboardOptions =
                        KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
                    shape = MaterialTheme.shapes.medium,
                )
                if (isRunning) LoadingSpinner(size = 20.dp)
                status?.let { Text(text = it, color = MaterialTheme.colorScheme.onSurface) }
            }
        },
    )
}

private fun downloadIfLink(text: String): String {
    if (!text.startsWith("https://") || text.lines().size > 1) return text
    val client =
        OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build()
    return client.newCall(Request.Builder().url(text).build()).execute().use {
        check(it.isSuccessful) { "HTTP ${it.code}" }
        it.body!!.string()
    }
}

/** Tests all of [proxies], a few at a time, and saves each result. Returns how many work. */
internal suspend fun testAndSave(proxies: List<SavedProxy>): Int =
    withContext(Dispatchers.IO) {
        proxies.firstOrNull { LocalNetwork.isHomeName(it.address.host) }?.let {
            LocalNetwork.askAgain()
            LocalNetwork.allows(it.address.host)
        }
        val limit = Semaphore(5)
        proxies
            // One that is in the list already stays as it is until it has been tested.
            .map { proxy ->
                ProxyStore.list.firstOrNull { it.address == proxy.address }
                    ?: proxy.also(ProxyStore::save)
            }
            .map { proxy ->
                async {
                    limit.withPermit {
                        val result = ProxyStore.test(proxy)
                        // The user may have removed it in the meantime.
                        ProxyStore.update(result.getOrDefault(proxy.copy(works = false)))
                        result.isSuccess
                    }
                }
            }
            .awaitAll()
            .count { it }
    }

/** One proxy in a list to choose from. */
@Composable
internal fun ProxyRow(
    proxy: SavedProxy,
    isSelected: Boolean,
    isConnecting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp),
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProxyMark(isSelected = isSelected, isConnecting = isConnecting)
        ProxyText(proxy = proxy, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
        actions()
    }
}

/** The first entry of such a list: no proxy. */
@Composable
internal fun ProxyOffRow(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp),
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProxyMark(isSelected = isSelected, isConnecting = false)
        Text(
            text = stringResource(R.string.proxy_without),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun ProxyMark(isSelected: Boolean, isConnecting: Boolean) =
    // Both are as wide, so the text beside them does not move.
    Box(modifier = Modifier.padding(end = 16.dp).size(24.dp), contentAlignment = Alignment.Center) {
        if (isConnecting) LoadingSpinner(size = 20.dp)
        else RadioButton(selected = isSelected, onClick = null)
    }

/** The flag, the country, and the address below it. */
@Composable
private fun ProxyText(proxy: SavedProxy, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text = proxy.flag, style = MaterialTheme.typography.titleLarge)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = proxy.label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = proxy.details(),
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (proxy.works) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Turns on one of the saved proxies, or a new one, for the whole app. The dialog stays open until
 * the proxy has answered: if it does not, the user can take another one.
 *
 * [errorMessage] is what a site said: the proxies in countries that it allows come first.
 */
@Composable
fun ProxyPickerDialog(
    onDismiss: () -> Unit,
    canTurnOff: Boolean = false,
    errorMessage: String? = null,
    onConnected: () -> Unit = {},
) {
    val context = LocalContext.current
    val proxies by ProxyStore.flow.collectAsStateWithLifecycle()
    val active by activeProxy()
    val connectingId by ProxySwitch.connectingId.collectAsStateWithLifecycle()
    var isAdding by remember { mutableStateOf(false) }
    val sorted =
        remember(proxies, errorMessage) {
            proxies.sortedWith(
                compareByDescending<SavedProxy> { CountryAccess.isAvailableIn(it.country, errorMessage) }
                    .thenByDescending { it.works }
            )
        }

    fun connect(proxy: SavedProxy, isTested: Boolean = false) =
        ProxySwitch.connect(context, proxy, isTested) {
            onDismiss()
            onConnected()
        }

    SealDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.proxy_choose)) },
        confirmButton = {
            ConfirmButton(text = stringResource(R.string.proxy_add)) { isAdding = true }
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismiss)
        },
        isList = true,
        text = {
            Column {
                CountryAccess.countriesIn(errorMessage)?.let {
                    DialogDescription(stringResource(R.string.needs_other_country_only, it))
                }
                DialogDescription(
                    stringResource(if (proxies.isEmpty()) R.string.proxy_none_yet else R.string.proxy_on_desc)
                )
                LazyColumn(
                    // The one that is on may be far down the list.
                    state =
                        rememberLazyListState(
                            (sorted.indexOfFirst { it.id == active?.id } - 1).coerceAtLeast(0)
                        )
                ) {
                    if (canTurnOff) {
                        item {
                            ProxyOffRow(
                                isSelected = active == null && connectingId == null,
                                onClick = {
                                    ProxySwitch.turnOff()
                                    onDismiss()
                                },
                            )
                        }
                    }
                    items(sorted, key = { it.id }) { proxy ->
                        ProxyRow(
                            proxy = proxy,
                            isSelected = proxy.id == active?.id,
                            isConnecting = proxy.id == connectingId,
                            onClick = { connect(proxy) },
                        )
                    }
                }
            }
        },
    )
    if (isAdding) {
        ProxyEditDialog(
            onDismiss = { isAdding = false },
            onSaved = { connect(it, isTested = it.works) },
        )
    }
}

/** Shows in one line which proxy is on. A tap opens the list. */
@Composable
fun ProxySelector(
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    onConnected: () -> Unit = {},
) {
    val active by activeProxy()
    var isChoosing by remember { mutableStateOf(false) }
    Surface(
        onClick = { isChoosing = true },
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        // Also visible on a card and in a sheet.
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier =
                Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val proxy = active
            if (proxy == null) {
                Text(
                    text = stringResource(R.string.proxy_choose),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                ProxyText(proxy = proxy, modifier = Modifier.weight(1f))
            }
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = stringResource(R.string.proxy_choose),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (isChoosing) {
        ProxyPickerDialog(
            errorMessage = errorMessage,
            onDismiss = { isChoosing = false },
            onConnected = onConnected,
        )
    }
}
