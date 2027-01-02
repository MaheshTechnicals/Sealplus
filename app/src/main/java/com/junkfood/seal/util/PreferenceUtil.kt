package com.junkfood.seal.util

import com.junkfood.seal.ui.theme.hadSealColors
import android.os.Build
import androidx.annotation.DeprecatedSinceApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.google.android.material.color.DynamicColors
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.applicationScope
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.App.Companion.isDebugBuild
import com.junkfood.seal.App.Companion.isFDroidBuild
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.decodeTaskList
import com.junkfood.seal.download.encodeTaskList
import com.junkfood.seal.ui.theme.DEFAULT_SEED_COLOR
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.kyant.monet.PaletteStyle
import com.tencent.mmkv.MMKV
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val CUSTOM_COMMAND = "custom_command"
/** Only for settings of older versions, see [PreferenceUtil.connectionLimit]. */
private const val CONCURRENT = "concurrent_fragments"
private const val CONNECTION_LIMIT = "connection_limit"
const val EXTRACT_AUDIO = "extract_audio"
const val THUMBNAIL = "create_thumbnail"
const val YT_DLP_VERSION = "yt-dlp_init"
const val YT_DLP_AUTO_UPDATE = "yt-dlp_update"
const val DEBUG = "debug"
const val CONFIGURE = "configure"
/** The dialog about the battery on Home is shown once. */
const val BATTERY_POPUP_HIDDEN = "battery_popup_hidden"
/** Home shows only downloads with a higher id. Set by "Clear all". */
const val RECENT_CLEARED_ID = "recent_cleared_id"
const val AUDIO_CONVERT_MIGRATED = "audio_convert_migrated"
const val DARK_THEME_VALUE = "dark_theme_value"
const val AUDIO_CONVERT = "audio_convert"
const val AUDIO_CONVERSION_FORMAT = "audio_convert_format"
const val AUDIO_FORMAT = "audio_format_preferred"
const val AUDIO_QUALITY = "audio_quality"
const val VIDEO_FORMAT = "video_format"
const val VIDEO_QUALITY = "quality"

const val FORMAT_SORTING = "format_sorting"
const val SORTING_FIELDS = "sorting_fields"

const val ONBOARDING_COMPLETED = "onboarding_completed"
const val VIDEO_DIRECTORY = "download_dir"
const val AUDIO_DIRECTORY = "audio_dir"
const val COMMAND_DIRECTORY = "command_directory"
const val SDCARD_DOWNLOAD = "sdcard_download"
const val SDCARD_URI = "sd_card_uri"
const val SUBDIRECTORY_EXTRACTOR = "sub-directory"
const val SUBDIRECTORY_PLAYLIST_TITLE = "subdirectory_playlist_title"
const val PLAYLIST_NUMBERS = "playlist_numbers"
const val PLAYLIST = "playlist"
private const val LANGUAGE = "language"
const val NOTIFICATION = "notification"
private const val THEME_COLOR = "theme_color"
const val PALETTE_STYLE = "palette_style"
const val SUBTITLE = "subtitle"
const val EMBED_SUBTITLE = "embed_subtitle"
const val KEEP_SUBTITLE_FILES = "keep_subtitle"
const val SUBTITLE_LANGUAGE = "sub_lang"
const val AUTO_SUBTITLE = "auto_subtitle"
const val CONVERT_SUBTITLE = "convert_subtitle"
const val AUTO_TRANSLATED_SUBTITLES = "translated_subs"

const val TEMPLATE_ID = "template_id"
const val SPONSORBLOCK = "sponsorblock"
const val SPONSORBLOCK_CATEGORIES = "sponsorblock_categories"
const val ARIA2C = "aria2c"
const val COOKIES = "cookies"
const val USER_AGENT = "user_agent"
const val USER_AGENT_STRING = "user_agent_string"
const val AUTO_UPDATE = "auto_update"
const val UPDATE_CHANNEL = "update_channel"
const val PRIVATE_MODE = "private_mode"
const val BROWSER_AD_BLOCK = "browser_ad_block"
const val SERVICE_WORKERS_REMOVED = "service_workers_removed"
const val BROWSER_BOOKMARKS = "browser_bookmarks"
const val BROWSER_HISTORY = "browser_history"
const val BROWSER_TABS = "browser_tabs"
private const val DYNAMIC_COLOR = "dynamic_color"
const val RATE_LIMIT = "rate_limit"
const val MAX_RATE = "max_rate"
private const val HIGH_CONTRAST = "high_contrast"
/** The app's own colors, and not those of the user or of the wallpaper. */
private const val SEAL_COLORS = "seal_colors"
/** Until 3.2.0: the purple dark theme. The light theme had the colors of the user or the wallpaper. */
private const val OLD_GRADIENT_DARK = "gradient_dark_mode"
const val DISABLE_PREVIEW = "disable_preview"
const val PRIVATE_DIRECTORY = "private_directory"
const val CROP_ARTWORK = "crop_artwork"

/** What happens to the title and the artist of a song. */
const val SONG_DETAILS = "song_details"
const val SONG_AS_ON_SITE = 0
const val SONG_CLEAN = 1
/** The user changes them before the download. Where nobody can be asked, this is [SONG_CLEAN]. */
const val SONG_EDIT = 2
const val EMBED_THUMBNAIL = "embed_thumbnail"
const val FORMAT_SELECTION = "format_selection"
const val VIDEO_CLIP = "video_clip"
const val SHOW_SPONSOR_MSG = "sponsor_msg_v1"
const val OUTPUT_TEMPLATE = "output_template"
const val CUSTOM_OUTPUT_TEMPLATE = "custom_output_template"
const val DOWNLOAD_ARCHIVE = "download_archive"
const val EMBED_METADATA = "embed_metadata"
const val RESTRICT_FILENAMES = "restrict_filenames"
const val AV1_HARDWARE_ACCELERATED = "av1_hardware_accelerated"
const val FORCE_IPV4 = "force_ipv4"
const val PROXIES = "proxies"
const val PROXY_ON = "proxy_on"
const val PROXY_SELECTED = "proxy_default"
/** Only for those who come from version 4.0. */
const val PROXY_USE = "proxy_use"
const val PROXY_USE_ALWAYS = 2
const val PROXY_SAVES_DATA = "proxy_saves_data"
const val PROXY_CHOICES = "proxy_choices"
const val NO_CHECK_CERTIFICATE = "no_check_certificate"
const val MERGE_OUTPUT_MKV = "merge_to_mkv"
const val USE_CUSTOM_AUDIO_PRESET = "custom_audio_preset"

const val MERGE_MULTI_AUDIO_STREAM = "multi_audio_stream"

const val DOWNLOAD_TYPE_INITIALIZATION = "download_type_init"
private const val DOWNLOAD_TYPE = "download_type"

// Network Type Restriction
const val NETWORK_TYPE_RESTRICTION = "network_type_restriction"
const val NETWORK_PAUSE_DELAY_SECONDS = "network_pause_delay_seconds"

// Download Control
const val MAX_CONCURRENT_DOWNLOADS = "max_concurrent_downloads"

// Format Selection Layout
const val FORMAT_LIST_VIEW = "format_list_view"

// When true, the format-selection screen only lists MP4-family formats
// (mp4 video / m4a audio). Falls back to showing all formats if a site has none.
const val FORMAT_MP4_ONLY = "format_mp4_only"

// When true, a text file with video metadata (title, description, tags) is saved
const val DOWNLOAD_DOCS = "download_docs"

// Smart Notifications
const val NOTIFICATION_SOUND = "notification_sound"
const val NOTIFICATION_VIBRATE = "notification_vibrate"
const val NOTIFICATION_LED = "notification_led"
const val NOTIFICATION_SUCCESS_SOUND = "notification_success_sound"
const val NOTIFICATION_ERROR_SOUND = "notification_error_sound"

// Sponsor Support Dialog
const val SPONSOR_DIALOG_FREQUENCY = "sponsor_dialog_frequency"  // 0=Off, 1=Weekly, 2=Monthly
const val SPONSOR_DIALOG_LAST_SHOWN = "sponsor_dialog_last_shown"
const val SPONSOR_FREQ_OFF = 0
const val SPONSOR_FREQ_WEEKLY = 1
const val SPONSOR_FREQ_MONTHLY = 2

// Battery Optimization Dialog
// NOTE: there is intentionally NO dismissal flag or cooldown here. The home-screen dialog is
// re-evaluated fresh every time the app is opened/resumed purely from the live
// BatteryUtil.isIgnoringBatteryOptimizations() check — if it's still not disabled, the dialog
// shows again, every single time, no matter how many times it was dismissed before. Earlier
// versions of this feature used a permanent "don't show again" flag (optionally with a
// regression-detection workaround), which failed to re-show the dialog for anyone who dismissed
// it while battery optimization was already restricted (there's no state transition to detect
// there). Since disabling battery optimization is required for reliable background downloads,
// this reminder must not be permanently silenceable.
const val YT_DLP_UPDATE_CHANNEL = "yt-dlp_update_channel"
const val YT_DLP_UPDATE_TIME = "yt-dlp_last_update"
const val YT_DLP_UPDATE_INTERVAL = "yt-dlp_update_interval"

private const val INTERVAL_DAY = 86_400_000L
private const val INTERVAL_WEEK = 86_400_000L * 7
private const val INTERVAL_MONTH = 86_400_000L * 30

const val DEFAULT_INTERVAL = INTERVAL_DAY // every day

val UpdateIntervalList =
    mapOf(
        INTERVAL_DAY to R.string.every_day,
        INTERVAL_WEEK to R.string.every_week,
        INTERVAL_MONTH to R.string.every_month,
    )

const val NOT_SPECIFIED = 0
const val DEFAULT = NOT_SPECIFIED
const val SYSTEM_DEFAULT = NOT_SPECIFIED
const val NOT_CONVERT = NOT_SPECIFIED

const val NONE = NOT_SPECIFIED
const val USE_PREVIOUS_SELECTION = 1

/** The last one that was used is saved as its number, so new ones go to the end. */
enum class DownloadType {
    Audio,
    Video,
    Playlist,
    Command,
    /** Only the subtitles, without the video. */
    Subtitles,
}

const val CONVERT_ASS = 1
const val CONVERT_LRC = 2
const val CONVERT_SRT = 3
const val CONVERT_VTT = 4

const val STABLE = 0
const val PRE_RELEASE = 1

const val YT_DLP_STABLE = 0
const val YT_DLP_NIGHTLY = 1

const val OPUS = 1
const val M4A = 2

const val FORMAT_COMPATIBILITY = 1
const val FORMAT_QUALITY = 2

const val CONVERT_MP3 = 0
const val CONVERT_M4A = 1

const val HIGH = 1
const val MEDIUM = 2
const val LOW = 3
const val ULTRA_LOW = 4

const val RES_HIGHEST = 0
const val RES_2160P = 1
const val RES_1440P = 2
const val RES_1080P = 3
const val RES_720P = 4
const val RES_480P = 5
const val RES_360P = 6
const val RES_LOWEST = 7

const val TEMPLATE_EXAMPLE = """--no-mtime -S "ext""""


const val TASK_LIST = "task_list"
const val SAVED_LINKS = "saved_links"

val paletteStyles =
    listOf(
        PaletteStyle.TonalSpot,
        PaletteStyle.Spritz,
        PaletteStyle.FruitSalad,
        PaletteStyle.Vibrant,
        PaletteStyle.Monochrome,
    )

const val STYLE_TONAL_SPOT = 0
const val STYLE_SPRITZ = 1
const val STYLE_FRUIT_SALAD = 2
const val STYLE_VIBRANT = 3
const val STYLE_MONOCHROME = 4

// Network Type Restriction Options
const val NETWORK_ANY = 0
const val NETWORK_WIFI_ONLY = 1
const val NETWORK_MOBILE_ONLY = 2

private val StringPreferenceDefaults =
    mapOf(
        SPONSORBLOCK_CATEGORIES to "default",
        MAX_RATE to "1000",
        SUBTITLE_LANGUAGE to "en.*,.*-orig",
        OUTPUT_TEMPLATE to DownloadUtil.OUTPUT_TEMPLATE_ID,
        CUSTOM_OUTPUT_TEMPLATE to DownloadUtil.OUTPUT_TEMPLATE_ID,
    )

private val BooleanPreferenceDefaults =
    mapOf(
        FORMAT_SELECTION to true,
        CONFIGURE to true,
        BATTERY_POPUP_HIDDEN to false,
        YT_DLP_AUTO_UPDATE to true,
        NOTIFICATION to true,
        EMBED_METADATA to true,
        USE_CUSTOM_AUDIO_PRESET to false,
        AUTO_UPDATE to true,
        NOTIFICATION_SOUND to true,
        NOTIFICATION_VIBRATE to true,
        NOTIFICATION_LED to true,
        NOTIFICATION_SUCCESS_SOUND to true,
        NOTIFICATION_ERROR_SOUND to true,
        ONBOARDING_COMPLETED to false,
        FORMAT_LIST_VIEW to false,
        FORMAT_MP4_ONLY to true,
        DOWNLOAD_DOCS to false,
        USER_AGENT to true,
        PROXY_SAVES_DATA to true,
        BROWSER_AD_BLOCK to true,
    )

private val IntPreferenceDefaults =
    mapOf(
        TEMPLATE_ID to 0,
        // Parts of a file at the same time. More are added while a server is slow.
        LANGUAGE to SYSTEM_DEFAULT,
        PALETTE_STYLE to 0,
        DARK_THEME_VALUE to DarkThemePreference.ON,
        AUDIO_CONVERSION_FORMAT to NOT_SPECIFIED,
        VIDEO_QUALITY to NOT_SPECIFIED,
        VIDEO_FORMAT to FORMAT_QUALITY,
        UPDATE_CHANNEL to STABLE,
        SHOW_SPONSOR_MSG to 0,
        CONVERT_SUBTITLE to NOT_SPECIFIED,
        DOWNLOAD_TYPE_INITIALIZATION to USE_PREVIOUS_SELECTION,
        YT_DLP_UPDATE_CHANNEL to YT_DLP_STABLE,
        DOWNLOAD_TYPE to DownloadType.Video.ordinal,
        NETWORK_TYPE_RESTRICTION to NETWORK_ANY,
        NETWORK_PAUSE_DELAY_SECONDS to 25,
        MAX_CONCURRENT_DOWNLOADS to 1,
        SPONSOR_DIALOG_FREQUENCY to SPONSOR_FREQ_WEEKLY,
    )

private val LongPreferenceDefaults = mapOf(
    YT_DLP_UPDATE_INTERVAL to DEFAULT_INTERVAL,
    SPONSOR_DIALOG_LAST_SHOWN to 0L,
)

fun String.getStringDefault() = StringPreferenceDefaults.getOrElse(this) { "" }

object PreferenceUtil {
    private val kv: MMKV = MMKV.defaultMMKV()
    fun String.getInt(default: Int = IntPreferenceDefaults.getOrElse(this) { 0 }): Int =
        kv.decodeInt(this, default)

    fun String.getString(
        default: String = StringPreferenceDefaults.getOrElse(this) { "" }
    ): String = kv.decodeString(this) ?: default

    fun String.getBoolean(
        default: Boolean = BooleanPreferenceDefaults.getOrElse(this) { false }
    ): Boolean = kv.decodeBool(this, default)

    fun String.getLong(default: Long = LongPreferenceDefaults.getOrElse(this) { 0L }) =
        kv.decodeLong(this, default)

    fun String.updateString(newString: String) = kv.encode(this, newString)

    fun String.updateInt(newInt: Int) = kv.encode(this, newInt)

    fun String.updateLong(newLong: Long) = kv.encode(this, newLong)

    fun String.updateBoolean(newValue: Boolean) = kv.encode(this, newValue)

    fun updateValue(key: String, b: Boolean) = key.updateBoolean(b)

    fun encodeInt(key: String, int: Int) = key.updateInt(int)

    fun encodeString(key: String, string: String) = key.updateString(string)

    fun containsKey(key: String) = kv.containsKey(key)

    fun getAudioConvertFormat(): Int = AUDIO_CONVERSION_FORMAT.getInt()

    fun getVideoResolution(): Int = VIDEO_QUALITY.getInt()

    fun getAudioQuality(): Int = AUDIO_QUALITY.getInt()

    fun getVideoFormat(): Int = VIDEO_FORMAT.getInt()

    fun getAudioFormat(): Int = AUDIO_FORMAT.getInt()

    fun getDownloadType(
        usePreviousType: Boolean = DOWNLOAD_TYPE_INITIALIZATION.getInt() == USE_PREVIOUS_SELECTION
    ): DownloadType? {
        return if (usePreviousType) {
            DownloadType.entries.firstOrNull { it.ordinal == DOWNLOAD_TYPE.getInt() }
                ?: DownloadType.Video
        } else {
            null
        }
    }

    fun updateDownloadType(type: DownloadType) = DOWNLOAD_TYPE.updateInt(type.ordinal)

    fun isNetworkAvailable(): Boolean {
        val connectivityManager = App.connectivityManager
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isNetworkAvailableForDownload(): Boolean =
        isNetworkAvailable() &&
            isNetworkTypeAllowed(App.connectivityManager.run { getNetworkCapabilities(activeNetwork) })

    /**
     * Whether "Network type restriction" allows downloads over a network with [capabilities]. It
     * is about the type, not whether the network is metered: a phone hotspot is Wi-Fi too.
     */
    fun isNetworkTypeAllowed(capabilities: android.net.NetworkCapabilities?): Boolean {
        val isMobile =
            capabilities?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) == true
        return when (NETWORK_TYPE_RESTRICTION.getInt()) {
            NETWORK_WIFI_ONLY -> !isMobile
            NETWORK_MOBILE_ONLY -> isMobile
            else -> true
        }
    }

    fun getNetworkPauseDelayMs(): Long {
        val seconds = NETWORK_PAUSE_DELAY_SECONDS.getInt().coerceIn(5, 120)
        return seconds.toLong() * 1000L
    }

    fun getNetworkErrorMessage(): Int {
        if (!isNetworkAvailable()) {
            return R.string.network_unavailable
        }
        
        return when (NETWORK_TYPE_RESTRICTION.getInt()) {
            NETWORK_WIFI_ONLY -> R.string.wifi_only_restriction_message
            NETWORK_MOBILE_ONLY -> R.string.mobile_only_restriction_message
            else -> R.string.network_unavailable
        }
    }

    fun isAutoUpdateEnabled(): Boolean {
        return when {
            isFDroidBuild() -> false
            isDebugBuild() -> false
            else -> AUTO_UPDATE.getBoolean()
        }
    }

    @DeprecatedSinceApi(api = 33)
    fun getLocaleFromPreference(): Locale? {
        val languageCode = LANGUAGE.getInt()
        return LocaleLanguageCodeMap.entries.find { it.value == languageCode }?.key
    }

    fun saveLocalePreference(locale: Locale?) {
        if (Build.VERSION.SDK_INT >= 33) {
            // No op
        } else {
            LANGUAGE.updateInt(LocaleLanguageCodeMap[locale] ?: SYSTEM_DEFAULT)
        }
    }

    /**
     * How many connections a download may have at most. 0: the app finds out how many help.
     *
     * An older version asked with how many a download begins. Only 1 had the meaning of a limit.
     */
    var connectionLimit: Int
        get() = CONNECTION_LIMIT.getInt(if (CONCURRENT.getInt() == 1) 1 else 0)
        set(value) {
            CONNECTION_LIMIT.updateInt(value)
        }

    fun getSponsorBlockCategories(): String = SPONSORBLOCK_CATEGORIES.getString()

    const val COOKIE_HEADER =
        "# Netscape HTTP Cookie File\n" + "# Auto-generated by Seal built-in WebView\n"

    val templateListStateFlow: StateFlow<List<CommandTemplate>> =
        DatabaseUtil.getTemplateFlow()
            .stateIn(applicationScope, started = SharingStarted.Eagerly, emptyList())

    private val List<CommandTemplate>.selectedTemplate: CommandTemplate?
        get() = find { it.id == TEMPLATE_ID.getInt() }

    fun getTemplate(): CommandTemplate {
        return templateListStateFlow.value.selectedTemplate
            ?: templateListStateFlow.value.firstOrNull()
            // The list is still loading right after a start.
            ?: CommandTemplate(id = 0, name = "", template = "")
    }

    suspend fun initializeTemplateSample() {
        TEMPLATE_ID.updateInt(
            DatabaseUtil.insertTemplate(
                    CommandTemplate(
                        id = 0,
                        name = context.getString(R.string.custom_command_template),
                        template = TEMPLATE_EXAMPLE,
                    )
                )
                .toInt()
        )
    }

    data class AppSettings(
        val darkTheme: DarkThemePreference = DarkThemePreference(),
        val isDynamicColorEnabled: Boolean = false,
        val seedColor: Int = DEFAULT_SEED_COLOR,
        val paletteStyleIndex: Int = 0,
        val isSealColorEnabled: Boolean = true,
    )

    fun getMaxDownloadRate(): String = MAX_RATE.getString()

    /** Someone who has chosen colors in an older version keeps them. Decided once and then saved. */
    private fun readSealColors(): Boolean {
        if (kv.containsKey(SEAL_COLORS)) return kv.decodeBool(SEAL_COLORS, true)
        val isEnabled =
            hadSealColors(
                isGradientOn = kv.decodeBool(OLD_GRADIENT_DARK, true),
                hasChosenColors =
                    kv.containsKey(THEME_COLOR) ||
                        (kv.containsKey(DYNAMIC_COLOR) && kv.decodeBool(DYNAMIC_COLOR, false)),
                isAlwaysDark =
                    kv.decodeInt(DARK_THEME_VALUE, DarkThemePreference.ON) == DarkThemePreference.ON,
            )
        kv.encode(SEAL_COLORS, isEnabled)
        return isEnabled
    }

    private val mutableAppSettingsStateFlow =
        MutableStateFlow(
            AppSettings(
                DarkThemePreference(
                    darkThemeValue =
                        kv.decodeInt(DARK_THEME_VALUE, DarkThemePreference.ON),
                    isHighContrastModeEnabled = kv.decodeBool(HIGH_CONTRAST, false),
                ),
                isDynamicColorEnabled =
                    kv.decodeBool(DYNAMIC_COLOR, DynamicColors.isDynamicColorAvailable()),
                seedColor = kv.decodeInt(THEME_COLOR, DEFAULT_SEED_COLOR),
                paletteStyleIndex = kv.decodeInt(PALETTE_STYLE, 0),
                isSealColorEnabled = readSealColors(),
            )
        )
    val AppSettingsStateFlow = mutableAppSettingsStateFlow.asStateFlow()

    fun modifyDarkThemePreference(
        darkThemeValue: Int = AppSettingsStateFlow.value.darkTheme.darkThemeValue,
        isHighContrastModeEnabled: Boolean =
            AppSettingsStateFlow.value.darkTheme.isHighContrastModeEnabled,
    ) {
        applicationScope.launch(Dispatchers.IO) {
            mutableAppSettingsStateFlow.update {
                it.copy(
                    darkTheme =
                        AppSettingsStateFlow.value.darkTheme.copy(
                            darkThemeValue = darkThemeValue,
                            isHighContrastModeEnabled = isHighContrastModeEnabled,
                        )
                )
            }
            kv.encode(DARK_THEME_VALUE, darkThemeValue)
            kv.encode(HIGH_CONTRAST, isHighContrastModeEnabled)
        }
    }

    fun modifyThemeSeedColor(colorArgb: Int, paletteStyleIndex: Int) {
        applicationScope.launch(Dispatchers.IO) {
            mutableAppSettingsStateFlow.update {
                it.copy(seedColor = colorArgb, paletteStyleIndex = paletteStyleIndex)
            }
            kv.encode(THEME_COLOR, colorArgb)
            kv.encode(PALETTE_STYLE, paletteStyleIndex)
        }
    }

    fun switchDynamicColor(
        enabled: Boolean = !mutableAppSettingsStateFlow.value.isDynamicColorEnabled
    ) {
        applicationScope.launch(Dispatchers.IO) {
            mutableAppSettingsStateFlow.update { it.copy(isDynamicColorEnabled = enabled) }
            kv.encode(DYNAMIC_COLOR, enabled)
        }
    }

    fun switchSealColors(
        enabled: Boolean = !mutableAppSettingsStateFlow.value.isSealColorEnabled
    ) {
        applicationScope.launch(Dispatchers.IO) {
            mutableAppSettingsStateFlow.update { it.copy(isSealColorEnabled = enabled) }
            kv.encode(SEAL_COLORS, enabled)
        }
    }

    fun encodeTaskListBackup(map: Map<Task, Task.State>) {
        kv.encode(TASK_LIST, encodeTaskList(map))
    }

    fun decodeTaskListBackup(): Map<Task, Task.State> =
        kv.decodeString(TASK_LIST)?.let(::decodeTaskList).orEmpty()

    fun getSavedLinks(): Set<String> = kv.decodeStringSet(SAVED_LINKS) ?: emptySet()

    fun updateSavedLinks(links: Set<String>) = kv.encode(SAVED_LINKS, links)

    private const val TAG = "PreferenceUtil"
}

data class DarkThemePreference(
    val darkThemeValue: Int = ON,
    val isHighContrastModeEnabled: Boolean = false,
) {
    companion object {
        const val FOLLOW_SYSTEM = 1
        const val ON = 2
        const val OFF = 3
    }

    @Composable
    fun isDarkTheme(): Boolean {
        return if (darkThemeValue == FOLLOW_SYSTEM) isSystemInDarkTheme() else darkThemeValue == ON
    }

    @Composable
    fun getDarkThemeDesc(): String {
        return when (darkThemeValue) {
            FOLLOW_SYSTEM -> stringResource(R.string.follow_system)
            ON -> stringResource(R.string.on)
            else -> stringResource(R.string.off)
        }
    }
}

object PreferenceStrings {
    fun getSubtitleFileType(subtitleFormat: Int): String =
        when (subtitleFormat) {
            CONVERT_LRC -> "LRC"
            CONVERT_ASS -> "ASS"
            CONVERT_SRT -> "SRT"
            CONVERT_VTT -> "VTT"
            else -> context.getString(R.string.subtitles_original_file_type)
        }

    fun getSubtitleConversionFormat(subtitleFormat: Int = CONVERT_SUBTITLE.getInt()): String =
        when (subtitleFormat) {
            CONVERT_LRC -> context.getString(R.string.convert_to, "lrc")
            CONVERT_ASS -> context.getString(R.string.convert_to, "ass")
            CONVERT_SRT -> context.getString(R.string.convert_to, "srt")
            CONVERT_VTT -> context.getString(R.string.convert_to, "vtt")
            else -> context.getString(R.string.not_convert)
        }

    @Composable
    fun getAudioFormatDesc(audioFormatCode: Int = PreferenceUtil.getAudioFormat()): String =
        when (audioFormatCode) {
            M4A -> "M4A"
            OPUS -> "OPUS"
            else -> stringResource(R.string.not_specified)
        }

    @Composable
    fun getAudioQualityDesc(audioQualityCode: Int = PreferenceUtil.getAudioQuality()): String =
        when (audioQualityCode) {
            NOT_SPECIFIED -> stringResource(R.string.best_quality)
            HIGH -> "192 Kbps"
            MEDIUM -> "128 Kbps"
            LOW -> "64 Kbps"
            ULTRA_LOW -> "32 Kbps"
            else -> stringResource(R.string.lowest_bitrate)
        }

    @Composable
    fun getAudioConvertDesc(audioFormatCode: Int = PreferenceUtil.getAudioConvertFormat()): String {
        return when (audioFormatCode) {
            0 -> stringResource(R.string.convert_to).format("mp3")
            else -> stringResource(R.string.convert_to).format("m4a")
        }
    }

    @Composable
    fun getVideoFormatDescComp(videoFormatCode: Int = PreferenceUtil.getVideoFormat()): String {
        return when (videoFormatCode) {
            FORMAT_COMPATIBILITY -> stringResource(R.string.prefer_compatibility_desc)
            FORMAT_QUALITY -> stringResource(R.string.prefer_quality_desc)
            else -> stringResource(R.string.not_specified)
        }
    }

    @Composable
    fun getVideoResolutionDesc(
        videoQualityCode: Int = PreferenceUtil.getVideoResolution()
    ): String {
        return when (videoQualityCode) {
            1 -> "2160p"
            2 -> "1440p"
            3 -> "1080p"
            4 -> "720p"
            5 -> "480p"
            6 -> "360p"
            7 -> stringResource(R.string.lowest_quality)
            else -> stringResource(R.string.best_quality)
        }
    }

    @Composable
    fun getVideoFormatLabel(videoFormatPreference: Int = PreferenceUtil.getVideoFormat()): String {
        return when (videoFormatPreference) {
            FORMAT_COMPATIBILITY -> stringResource(id = R.string.legacy)
            else -> stringResource(id = R.string.quality)
        }
    }

    @Composable
    fun getUpdateIntervalText(interval: Long): String {
        return stringResource(
            id =
                when (interval) {
                    INTERVAL_DAY -> R.string.every_day
                    INTERVAL_WEEK -> R.string.every_week
                    INTERVAL_MONTH -> R.string.every_month
                    else -> R.string.disabled
                }
        )
    }

    @Composable
    fun getAudioPresetText(preferences: DownloadUtil.DownloadPreferences): String {
        return with(preferences) {
            when {
                formatSorting -> {
                    sortingFields
                }

                !useCustomAudioPreset -> {
                    stringResource(R.string.best_quality)
                }

                convertAudio -> {
                    when (audioConvertFormat) {
                        CONVERT_MP3 -> stringResource(R.string.convert_to, "MP3")
                        else -> stringResource(R.string.convert_to, "M4A")
                    }
                }

                else -> {
                    val preferredFormat =
                        when (audioFormat) {
                            M4A -> stringResource(R.string.prefer_placeholder, "M4A")
                            OPUS -> stringResource(R.string.prefer_placeholder, "OPUS")
                            else -> null
                        }
                    val preferredQuality =
                        when (audioQuality) {
                            NOT_SPECIFIED -> stringResource(R.string.best_quality)
                            HIGH -> "192 Kbps"
                            MEDIUM -> "128 Kbps"
                            LOW -> "64 Kbps"
                            ULTRA_LOW -> "32 Kbps"
                            else -> stringResource(R.string.lowest_bitrate)
                        }
                    listOfNotNull(preferredFormat, preferredQuality).joinToString(separator = ", ")
                }
            }
        }
    }

    @Composable
    fun getVideoPresetText(preferences: DownloadUtil.DownloadPreferences): String {
        return with(preferences) {
            when {
                formatSorting -> {
                    sortingFields
                }

                else -> {
                    val preferredFormat =
                        stringResource(
                            id = R.string.prefer_placeholder,
                            stringResource(
                                id =
                                    if (videoFormat == FORMAT_QUALITY) R.string.quality
                                    else R.string.legacy
                            ),
                        )
                    val preferredResolution = getVideoResolutionDesc(videoResolution)
                    listOf(preferredFormat, preferredResolution).joinToString(separator = ", ")
                }
            }
        }
    }
}
