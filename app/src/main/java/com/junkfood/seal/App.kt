package com.junkfood.seal

import android.annotation.SuppressLint
import android.app.Application
import android.app.NotificationManager
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.content.getSystemService
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.google.android.material.color.DynamicColors
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.DownloaderV2Impl
import com.junkfood.seal.ui.common.WebViewHostName
import com.junkfood.seal.ui.common.removeOldServiceWorkers
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.settings.directory.Directory
import com.junkfood.seal.ui.page.settings.network.CookiesViewModel
import com.junkfood.seal.ui.page.hidden.HiddenContentViewModel
import com.junkfood.seal.ui.page.tools.CommentDownloadViewModel
import com.junkfood.seal.ui.page.tools.ThumbnailDownloadViewModel
import com.junkfood.seal.ui.page.tools.VideoInfoDownloadViewModel
import com.junkfood.seal.ui.page.videolist.VideoListViewModel
import com.junkfood.seal.util.AUDIO_CONVERT
import com.junkfood.seal.util.AUDIO_CONVERT_MIGRATED
import com.junkfood.seal.util.AUDIO_DIRECTORY
import com.junkfood.seal.util.COMMAND_DIRECTORY
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FastYtDlp
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.FileUtil.createEmptyFile
import com.junkfood.seal.util.FileUtil.getCookiesFile
import com.junkfood.seal.util.FileUtil.getExternalDownloadDirectory
import com.junkfood.seal.util.FileUtil.getExternalPrivateDownloadDirectory
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.SDCARD_URI
import com.junkfood.seal.util.SERVICE_WORKERS_REMOVED
import com.junkfood.seal.util.USE_CUSTOM_AUDIO_PRESET
import com.junkfood.seal.util.ProxySwitch
import com.junkfood.seal.util.SwitchedClient
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.VIDEO_DIRECTORY
import com.junkfood.seal.util.YT_DLP_VERSION
import com.tencent.mmkv.MMKV
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

class App : Application(), SingletonImageLoader.Factory {

    /**
     * Coil 3 does NOT bundle a network fetcher by default — without an explicit network
     * component every remote image (e.g. video thumbnails) silently fails to load, leaving
     * blank poster areas in the format/configure screens. We register the OkHttp fetcher and
     * attach a desktop browser User-Agent so thumbnail CDNs that reject the default client
     * (returning 403) still serve the image.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val client = SwitchedClient {
            OkHttpClient.Builder()
                .addNetworkInterceptor(
                    Interceptor { chain ->
                        val request =
                            chain
                                .request()
                                .newBuilder()
                                .header(
                                    "User-Agent",
                                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                                        "AppleWebKit/537.36 (KHTML, like Gecko) " +
                                        "Chrome/124.0.0.0 Safari/537.36",
                                )
                                .build()
                        chain.proceed(request)
                    }
                )
                .build()
        }
        return ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { client })) }
            .crossfade(true)
            .build()
    }

    override fun getPackageName(): String =
        WebViewHostName.replacement(this) ?: super.getPackageName()

    override fun onCreate() {
        super.onCreate()
        MMKV.initialize(this)

        startKoin {
            androidLogger()
            androidContext(this@App)
            modules(
                module {
                    single<DownloaderV2> { DownloaderV2Impl(androidContext()) }
                    viewModel { DownloadDialogViewModel(downloader = get()) }
                    viewModel { CookiesViewModel() }
                    viewModel { VideoListViewModel() }
                    viewModel { HiddenContentViewModel() }
                    viewModel { VideoInfoDownloadViewModel() }
                    viewModel { ThumbnailDownloadViewModel() }
                    viewModel { CommentDownloadViewModel() }
                }
            )
        }

        context = applicationContext
        packageInfo =
            packageManager.run {
                if (Build.VERSION.SDK_INT >= 33)
                    getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
                else getPackageInfo(packageName, 0)
            }
        applicationScope = CoroutineScope(SupervisorJob())
        DynamicColors.applyToActivitiesIfAvailable(this)

        clipboard = getSystemService()!!
        connectivityManager = getSystemService()!!

        // Before the block below, which starts WebView to read its cookies.
        if (!PreferenceUtil.containsKey(SERVICE_WORKERS_REMOVED)) {
            removeOldServiceWorkers(this)
            SERVICE_WORKERS_REMOVED.updateBoolean(true)
        }
        applicationScope.launch((Dispatchers.IO)) {
            try {
                YoutubeDL.init(this@App)
                FFmpeg.init(this@App)
                Aria2c.init(this@App)
                FastYtDlp.deleteOldCopies(this@App)
                FastYtDlp.use(this@App)
                librariesReady.complete(Unit)
                // Pre-build the Netscape cookie file so it exists before the first
                // download. Wrapped in runCatching so a disk-full IOException here
                // does NOT propagate into the catch(Throwable) block above and
                // accidentally show the crash-report screen on the first app launch.
                runCatching {
                    DownloadUtil.getCookiesContentFromDatabase().getOrNull()?.let {
                        FileUtil.writeContentToFile(it, getCookiesFile())
                    }
                }
                // It may have stopped working since the app was closed.
                ProxySwitch.check()
                UpdateUtil.deleteOutdatedApk()
                FastYtDlp.prepare(this@App)
            } catch (th: Throwable) {
                librariesReady.completeExceptionally(th)
                withContext(Dispatchers.Main) { startCrashReportActivity(th) }
            }
        }

        videoDownloadDir = VIDEO_DIRECTORY.getString(getExternalDownloadDirectory().absolutePath)

        audioDownloadDir = AUDIO_DIRECTORY.getString(File(videoDownloadDir, "Audio").absolutePath)
        if (!PreferenceUtil.containsKey(COMMAND_DIRECTORY)) {
            COMMAND_DIRECTORY.updateString(videoDownloadDir)
        }
        // Up to 3.1.0 "Convert audio format" also worked without the custom preset.
        if (!PreferenceUtil.containsKey(AUDIO_CONVERT_MIGRATED)) {
            if (AUDIO_CONVERT.getBoolean()) USE_CUSTOM_AUDIO_PRESET.updateBoolean(true)
            AUDIO_CONVERT_MIGRATED.updateBoolean(true)
        }
        if (Build.VERSION.SDK_INT >= 26) NotificationUtil.createNotificationChannel()
        // A killed process leaves its progress notifications behind.
        getSystemService<NotificationManager>()?.run {
            activeNotifications.filter { it.isOngoing }.forEach { cancel(it.tag, it.id) }
        }

        Thread.setDefaultUncaughtExceptionHandler { _, e ->
            try {
                runCatching { GlobalContext.getOrNull()?.get<DownloaderV2>()?.cleanup() }
                startCrashReportActivity(e)
            } catch (secondary: Throwable) {
                secondary.printStackTrace()
            } finally {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }

    private fun startCrashReportActivity(th: Throwable) {
        th.printStackTrace()
        startActivity(
            Intent(this, CrashReportActivity::class.java)
                .setAction("$packageName.error_report")
                .apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    putExtra("error_report", getVersionReport() + "\n" + th.stackTraceToString())
                }
        )
    }

    companion object {
        lateinit var clipboard: ClipboardManager
        lateinit var videoDownloadDir: String
        lateinit var audioDownloadDir: String
        lateinit var applicationScope: CoroutineScope
        lateinit var connectivityManager: ConnectivityManager
        lateinit var packageInfo: PackageInfo

        /** Completes when yt-dlp and ffmpeg are unpacked, which takes seconds after an install. */
        val librariesReady = CompletableDeferred<Unit>()

        /** Who needs the foreground service now. It stops when the last one is done. */
        private val serviceUsers = mutableSetOf<Any>()
        private var isServiceBound = false
        @Volatile private var boundDownloadService: DownloadService? = null

        private val connection =
            object : ServiceConnection {
                override fun onServiceConnected(className: ComponentName, service: IBinder) {
                    val binder = service as DownloadService.DownloadServiceBinder
                    synchronized(serviceUsers) {
                        if (isServiceBound) boundDownloadService = binder.getService()
                    }
                }

                override fun onServiceDisconnected(arg0: ComponentName) {
                    // Android binds again by itself (BIND_AUTO_CREATE) when it restarts the service.
                    boundDownloadService = null
                }
            }

        /**
         * Called when the app becomes visible again (e.g. MainActivity.onResume()). If a
         * download's foreground promotion was previously blocked by the Android 12+
         * background-start restriction (see DownloadService.attemptPromoteToForeground), the
         * app being visible now satisfies the exemption, so we retry immediately instead of
         * waiting for the next task-state change to trigger it.
         */
        fun retryForegroundPromotionIfNeeded() {
            boundDownloadService?.retryPromoteToForegroundIfNeeded()
        }

        fun startService(user: Any) {
            synchronized(serviceUsers) {
                serviceUsers += user
                if (isServiceBound) return
                // The Android 12+ limit on starting from the background is handled inside
                // DownloadService. This only covers a binding that some OEM ROMs refuse, which must
                // never stop the download itself.
                isServiceBound =
                    runCatching {
                            context.applicationContext.bindService(
                                Intent(context.applicationContext, DownloadService::class.java),
                                connection,
                                Context.BIND_AUTO_CREATE,
                            )
                        }
                        .getOrDefault(false)
            }
        }

        fun stopService(user: Any) {
            synchronized(serviceUsers) {
                serviceUsers -= user
                if (serviceUsers.isNotEmpty() || !isServiceBound) return
                isServiceBound = false
                boundDownloadService = null
                runCatching { context.applicationContext.unbindService(connection) }
                    .onFailure { it.printStackTrace() }
            }
        }

        val privateDownloadDir: String
            get() =
                getExternalPrivateDownloadDirectory().run {
                    createEmptyFile(".nomedia")
                    absolutePath
                }

        fun updateDownloadDir(uri: Uri, directoryType: Directory) {
            when (directoryType) {
                Directory.AUDIO -> {
                    if (!FileUtil.isPrimaryStorageUri(uri)) {
                        context.makeToast(R.string.directory_not_supported)
                        return
                    }
                    val path = FileUtil.getRealPath(uri)
                    audioDownloadDir = path
                    PreferenceUtil.encodeString(AUDIO_DIRECTORY, path)
                }

                Directory.VIDEO -> {
                    if (!FileUtil.isPrimaryStorageUri(uri)) {
                        context.makeToast(R.string.directory_not_supported)
                        return
                    }
                    val path = FileUtil.getRealPath(uri)
                    videoDownloadDir = path
                    PreferenceUtil.encodeString(VIDEO_DIRECTORY, path)
                }

                Directory.CUSTOM_COMMAND -> {
                    if (!FileUtil.isPrimaryStorageUri(uri)) {
                        context.makeToast(R.string.directory_not_supported)
                        return
                    }
                    val path = FileUtil.getRealPath(uri)
                    PreferenceUtil.encodeString(COMMAND_DIRECTORY, path)
                }

                Directory.SDCARD -> {
                    context.contentResolver?.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                    PreferenceUtil.encodeString(SDCARD_URI, uri.toString())
                }
            }
        }

        fun getVersionReport(): String {
            val versionName = packageInfo.versionName
            val page = packageInfo
            val versionCode =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    packageInfo.longVersionCode
                } else {
                    packageInfo.versionCode.toLong()
                }
            val release =
                if (Build.VERSION.SDK_INT >= 30) {
                    Build.VERSION.RELEASE_OR_CODENAME
                } else {
                    Build.VERSION.RELEASE
                }
            return StringBuilder()
                .append("App version: $versionName ($versionCode)\n")
                .append("Device information: Android $release (API ${Build.VERSION.SDK_INT})\n")
                .append("Supported ABIs: ${Build.SUPPORTED_ABIS.contentToString()}\n")
                .append("Yt-dlp version: ${YT_DLP_VERSION.getString()}\n")
                .toString()
        }

        fun isFDroidBuild(): Boolean = BuildConfig.FLAVOR == "fdroid"

        fun isDebugBuild(): Boolean = BuildConfig.DEBUG

        @SuppressLint("StaticFieldLeak") lateinit var context: Context
    }
}
