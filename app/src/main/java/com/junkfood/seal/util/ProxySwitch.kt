package com.junkfood.seal.util

import android.content.Context
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.ToastKind
import com.junkfood.seal.util.CountryAccess.via
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * The one switch for proxies. While it is on, everything that the user downloads or opens comes
 * through [active]. While it is off, nothing does. Home, the browser and the download sheet all
 * show and change this switch, and none of them has a choice of its own.
 */
object ProxySwitch {
    // Unit tests have no settings.
    private val isOn = MutableStateFlow(runCatching { wasOn() }.getOrDefault(false))
    private val connecting = MutableStateFlow<String?>(null)

    /** The proxy that is tested before it is used. */
    val connectingId: StateFlow<String?> = connecting.asStateFlow()

    /** The proxy that is used now. Null while the switch is off, or if it was removed. */
    val active: SavedProxy?
        get() = if (isOn.value) ProxyStore.find(ProxyStore.selectedId.value) else null

    val activeFlow: Flow<SavedProxy?> by lazy {
        combine(isOn, ProxyStore.flow, ProxyStore.selectedId) { _, _, _ -> active }.distinctUntilChanged()
    }

    private var connection: Job? = null
    private var check: Job? = null

    /** Version 4.0 had the setting "For all downloads and the browser" instead. */
    private fun wasOn(): Boolean {
        if (!PreferenceUtil.containsKey(PROXY_ON)) {
            val proxy = ProxyStore.selected.takeIf { PROXY_USE.getInt() == PROXY_USE_ALWAYS }
            proxy?.let { ProxyStore.select(it.id) }
            PROXY_ON.updateBoolean(proxy != null)
        }
        return PROXY_ON.getBoolean()
    }

    /**
     * Turns the switch on with [proxy], or with the last one if that is null. Until the proxy has
     * answered, everything stays as it was. When the last one does not work any more, another one
     * takes its place. One that the user has just chosen is not replaced.
     */
    @Synchronized
    fun connect(
        context: Context,
        proxy: SavedProxy? = null,
        isTested: Boolean = false,
        onConnected: () -> Unit = {},
    ) {
        val wanted = proxy ?: ProxyStore.selected ?: return
        connection?.cancel()
        connecting.value = wanted.id
        connection =
            App.applicationScope.launch(Dispatchers.IO) {
                LocalNetwork.askAgain()
                LocalNetwork.allows(wanted.address.host)
                val error = if (isTested) null else test(wanted).exceptionOrNull()
                val working =
                    when {
                        error == null -> wanted
                        proxy == null -> findReplacement(wanted)
                        else -> null
                    }
                finish {
                    if (working != null) {
                        // What was tried for a link before does not count any more.
                        CountryAccess.forgetWays()
                        use(working)
                    }
                    connecting.value = null
                }
                if (working == null) context.makeToast(context.proxyErrorText(error!!), ToastKind.Error)
                else {
                    if (working !== wanted) context.sayReplaced(wanted, working)
                    withContext(Dispatchers.Main) { onConnected() }
                }
            }
    }

    @Synchronized
    fun turnOff() {
        connection?.cancel()
        connecting.value = null
        isOn.value = false
        PROXY_ON.updateBoolean(false)
        CountryAccess.forgetWays()
    }

    /**
     * Finds out whether the proxy still works, for example after a download has failed. If not,
     * another one takes its place. That one has to work, so it was not just the internet.
     */
    @Synchronized
    fun check(): Job? {
        val proxy = active ?: return null
        check?.takeIf { it.isActive }?.let { return it }
        if (connecting.value != null || !PreferenceUtil.isNetworkAvailable()) return null
        // It is not broken. The next download asks the user.
        if (!LocalNetwork.isAllowed && LocalNetwork.isHomeName(proxy.address.host)) return null
        val job =
            App.applicationScope.launch(Dispatchers.IO) {
                if (test(proxy).isSuccess) return@launch
                val other = findReplacement(proxy) ?: return@launch
                var isReplaced = false
                finish {
                    // The user may have been faster.
                    isReplaced = connecting.value == null && active?.id == proxy.id
                    if (isReplaced) use(other)
                }
                if (isReplaced) App.context.sayReplaced(proxy, other)
            }
        check = job
        return job
    }

    /** Waits for [check]. Returns whether another proxy is on now. */
    fun replaceIfBroken(): Boolean {
        val before = active ?: return false
        runBlocking { check()?.join() }
        return active.let { it != null && it.id != before.id }
    }

    /** For one that is not on, after a download could not use it. It may just have been busy. */
    fun reportBroken(proxy: SavedProxy) {
        ProxyStore.update(proxy.copy(works = false))
        App.applicationScope.launch(Dispatchers.IO) { test(proxy) }
    }

    private fun use(proxy: SavedProxy) {
        ProxyStore.select(proxy.id)
        isOn.value = true
        PROXY_ON.updateBoolean(true)
    }

    /** [change] does not happen when the user has done something else in the meantime. */
    private fun CoroutineScope.finish(change: () -> Unit) =
        synchronized(this@ProxySwitch) {
            ensureActive()
            change()
        }

    private fun Context.sayReplaced(old: SavedProxy, new: SavedProxy) =
        makeToast(getString(R.string.proxy_replaced, old.label, new.label))

    private suspend fun test(proxy: SavedProxy): Result<SavedProxy> {
        val result = runInterruptible { ProxyStore.test(proxy) }
        currentCoroutineContext().ensureActive()
        // The user may have changed it in the meantime.
        if (ProxyStore.find(proxy.id)?.address == proxy.address)
            ProxyStore.update(result.getOrDefault(proxy.copy(works = false)))
        return result
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun findReplacement(broken: SavedProxy): SavedProxy? =
        replacementsFor(broken, ProxyStore.list).firstNotNullOfOrNull { group ->
            group
                .asFlow()
                .flatMapMerge(concurrency = 5) { proxy -> flow { emit(proxy.takeIf { test(it).isSuccess }) } }
                .firstOrNull { it != null }
        }
}

/**
 * Those that may take the place of [broken]: first the ones in the same country, then the others.
 * Long lists are full of dead ones, so the ones that worked before come first.
 */
internal fun replacementsFor(broken: SavedProxy, proxies: List<SavedProxy>): List<List<SavedProxy>> =
    proxies
        .filter { it.id != broken.id }
        .partition { broken.country.isNotEmpty() && it.country == broken.country }
        .toList()
        .map { group ->
            group.sortedWith(compareByDescending<SavedProxy> { it.works }.thenBy { it.millis }).take(15)
        }

/**
 * A client for requests of the app itself that belong to what the user opens, such as pictures. It
 * follows the [ProxySwitch] from one request to the next.
 */
class SwitchedClient(create: () -> OkHttpClient) : Call.Factory {
    private val direct by lazy(create)
    @Volatile private var last: Pair<ProxyAddress, OkHttpClient>? = null

    /** The client for now. Do not keep it. */
    val current: OkHttpClient
        get() {
            val address = ProxySwitch.active?.address ?: return direct
            last?.let { (its, client) -> if (its == address) return client }
            return direct.newBuilder().via(address).build().also { last = address to it }
        }

    override fun newCall(request: Request): Call = current.newCall(request)
}
