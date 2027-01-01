package com.junkfood.seal.util

import android.content.Context
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A proxy that the user has added. */
@Serializable
data class SavedProxy(
    val address: ProxyAddress,
    val id: String = UUID.randomUUID().toString(),
    /** Where sites see its users, as "US". Empty until a test has worked. */
    val country: String = "",
    /** What the last test said. */
    val works: Boolean = false,
    val millis: Long = 0,
) {
    val countryName: String
        get() = countryNameOf(country)

    /** "United States", or the address as long as nobody knows the country. */
    val label: String
        get() = countryName.ifEmpty { address.hostAndPort }

    /** "🇺🇸" */
    val flag: String
        get() = flagOf(country)

    companion object {
        fun flagOf(country: String): String =
            if (country.length != 2) "🌐"
            else country.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

        fun countryNameOf(code: String): String =
            if (code.isEmpty()) ""
            else Locale.Builder().setRegion(code).build().displayCountry.ifEmpty { code }
    }
}

/** The proxies of the user. They are stored in the app only, and are not part of any backup. */
object ProxyStore {
    private val state =
        MutableStateFlow(
            runCatching { Json.decodeFromString<List<SavedProxy>>(PROXIES.getString()) }
                .getOrDefault(emptyList())
        )
    val flow: StateFlow<List<SavedProxy>> = state.asStateFlow()
    val list: List<SavedProxy>
        get() = state.value

    private val selection = MutableStateFlow(PROXY_SELECTED.getString())
    val selectedId: StateFlow<String> = selection.asStateFlow()

    /** The one that was used last. Before that, the best guess. */
    val selected: SavedProxy?
        get() = find(selection.value) ?: list.firstOrNull { it.works } ?: list.firstOrNull()

    /** Only sends through a proxy what needs it. The file often comes without one. */
    var savesData: Boolean
        get() = PROXY_SAVES_DATA.getBoolean()
        set(value) {
            PROXY_SAVES_DATA.updateBoolean(value)
        }

    private const val MAX_CHOICES = 200

    private val savedChoices: MutableMap<String, String> by lazy {
        runCatching { Json.decodeFromString<LinkedHashMap<String, String>>(PROXY_CHOICES.getString()) }
            .getOrDefault(LinkedHashMap())
    }

    /** Remembers [choice] for [url], or forgets it when that is null. The link itself is not saved. */
    fun rememberChoice(url: String, choice: String?) {
        synchronized(savedChoices) {
            val key = keyOf(url)
            if (savedChoices[key] == choice) return
            savedChoices.remove(key)
            if (choice != null) savedChoices[key] = choice
            while (savedChoices.size > MAX_CHOICES) savedChoices.remove(savedChoices.keys.first())
            PROXY_CHOICES.updateString(Json.encodeToString(savedChoices.toMap()))
        }
    }

    fun forgetChoices() =
        synchronized(savedChoices) {
            savedChoices.clear()
            PROXY_CHOICES.updateString("")
        }

    fun recallChoice(url: String): String? = synchronized(savedChoices) { savedChoices[keyOf(url)] }

    private fun keyOf(url: String): String =
        MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).take(10).joinToString("") { "%02x".format(it) }

    fun find(id: String?): SavedProxy? = list.firstOrNull { it.id == id }

    fun select(id: String) {
        selection.value = id
        PROXY_SELECTED.updateString(id)
    }

    /** Adds [proxy], or replaces the one with its id. The same address is not kept twice. */
    fun save(proxy: SavedProxy) = change { list -> CountryAccess.run { list.with(proxy) } }

    /** Changes a proxy that is still in the list. */
    fun update(proxy: SavedProxy) = change { list -> list.map { if (it.id == proxy.id) proxy else it } }

    fun removeBroken() = change { list -> list.filter { it.works } }

    fun remove(id: String) = change { list -> list.filterNot { it.id == id } }

    private fun change(transform: (List<SavedProxy>) -> List<SavedProxy>) {
        state.update(transform)
        App.applicationScope.launch(Dispatchers.IO) {
            // The list as it is now, so the last writer always saves the newest one.
            synchronized(this@ProxyStore) { PROXIES.updateString(Json.encodeToString(state.value)) }
        }
    }

    /** Returns [proxy] with the country in which sites see it. Does not save it. Blocks. */
    fun test(proxy: SavedProxy): Result<SavedProxy> =
        runCatching {
            // Otherwise the test only ends after a long time, without a reason.
            val isReachable = LocalNetwork.isAllowed || !LocalNetwork.isHomeName(proxy.address.host)
            if (!isReachable) throw IOException(LocalNetwork.REFUSED)
            val start = System.nanoTime()
            val country = CountryAccess.countryOf(proxy.address)
            proxy.copy(country = country, works = true, millis = (System.nanoTime() - start) / 1_000_000)
        }
}

/** Why a test failed, in words that help. */
internal fun Context.proxyErrorText(error: Throwable): String {
    val message = error.message.orEmpty()
    return when {
        message.contains("407") || message.contains("authentication", ignoreCase = true) ||
            message.contains("SOCKS: ", ignoreCase = true) -> getString(R.string.proxy_wrong_account)
        message == LocalNetwork.REFUSED -> getString(R.string.needs_home_network)
        else -> getString(R.string.proxy_fails, message.ifEmpty { error.javaClass.simpleName })
    }
}
