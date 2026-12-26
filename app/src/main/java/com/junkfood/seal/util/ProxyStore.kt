package com.junkfood.seal.util

import com.junkfood.seal.App
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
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

    /** "🇺🇸" */
    val flag: String
        get() =
            if (country.length != 2) "🌐"
            else country.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

    companion object {
        fun countryNameOf(code: String): String =
            if (code.isEmpty()) ""
            else Locale.Builder().setRegion(code).build().displayCountry.ifEmpty { code }
    }
}

/** When a proxy is used without being asked for. The numbers are saved. */
enum class ProxyUse(val id: Int) {
    Never(0),
    WhenBlocked(1),
    Always(2),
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

    private val favourite = MutableStateFlow(PROXY_DEFAULT.getString())
    val favouriteId: StateFlow<String> = favourite.asStateFlow()

    /** The one to use when nobody has chosen. */
    val default: SavedProxy?
        get() = find(favourite.value) ?: list.firstOrNull { it.works } ?: list.firstOrNull()

    var use: ProxyUse
        get() = ProxyUse.entries.firstOrNull { it.id == PROXY_USE.getInt() } ?: ProxyUse.WhenBlocked
        set(value) {
            PROXY_USE.updateInt(value.id)
        }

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

    fun recallChoice(url: String): String? = synchronized(savedChoices) { savedChoices[keyOf(url)] }

    private fun keyOf(url: String): String =
        MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).take(10).joinToString("") { "%02x".format(it) }

    fun find(id: String?): SavedProxy? = list.firstOrNull { it.id == id }

    fun setDefault(id: String) {
        favourite.value = id
        PROXY_DEFAULT.updateString(id)
    }

    /** Adds [proxy], or replaces the one with its id. The same address is not kept twice. */
    fun save(proxy: SavedProxy) = change { list -> CountryAccess.run { list.with(proxy) } }

    /** Changes a proxy that is still in the list. */
    fun update(proxy: SavedProxy) = change { list -> list.map { if (it.id == proxy.id) proxy else it } }

    /** For [proxy] after a download could not use it. It is tested again: it may just have been busy. */
    fun reportBroken(proxy: SavedProxy) {
        update(proxy.copy(works = false))
        App.applicationScope.launch(Dispatchers.IO) {
            val tested = test(proxy).getOrNull() ?: return@launch
            // The user may have changed it in the meantime.
            if (find(proxy.id)?.address == proxy.address) update(tested)
        }
    }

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
            val start = System.nanoTime()
            val country = CountryAccess.countryOf(proxy.address)
            proxy.copy(country = country, works = true, millis = (System.nanoTime() - start) / 1_000_000)
        }
}
