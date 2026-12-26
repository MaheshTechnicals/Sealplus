package com.junkfood.seal.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.R
import com.junkfood.seal.util.FileUtil.getFileProvider
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateLong
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.IOException
import java.util.regex.Pattern
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch

object UpdateUtil {

    private const val OWNER = "MaheshTechnicals"
    private const val REPO = "Sealplus"
    private const val ARM64 = "arm64-v8a"
    private const val ARM32 = "armeabi-v7a"
    private const val X86 = "x86"
    private const val X64 = "x86_64"
    private const val PART_SUFFIX = ".part"

    private fun getClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val requestForLatestRelease =
        Request.Builder()
            .url("https://api.github.com/repos/${OWNER}/${REPO}/releases/latest")
            .build()

    private val requestForReleases =
        Request.Builder().url("https://api.github.com/repos/${OWNER}/${REPO}/releases").build()

    private const val ytdlpNightlyBuildRelease =
        "https://api.github.com/repos/yt-dlp/yt-dlp-nightly-builds/releases/latest"

    private val jsonFormat = Json { ignoreUnknownKeys = true }

    suspend fun updateYtDlp(): YoutubeDL.UpdateStatus? =
        withContext(Dispatchers.IO) {
            val channel =
                when (YT_DLP_UPDATE_CHANNEL.getInt()) {
                    YT_DLP_NIGHTLY -> YoutubeDL.UpdateChannel.NIGHTLY
                    else -> YoutubeDL.UpdateChannel.STABLE
                }

            // The native libraries are unpacked in the background at app start.
            App.librariesReady.await()
            runCatching {
                    YoutubeDL.getInstance()
                        .updateYoutubeDL(appContext = context, updateChannel = channel)
                }
                // Also after a failed update, which can bring back the version of the app.
                .also { FastYtDlp.use(context) }
                .getOrThrow()
                .also {
                    if (it == YoutubeDL.UpdateStatus.DONE) {
                        YoutubeDL.getInstance().version(context)?.let {
                            PreferenceUtil.encodeString(YT_DLP_VERSION, it)
                        }
                        App.applicationScope.launch(Dispatchers.IO) { FastYtDlp.prepare(context) }
                    }
                    val now = System.currentTimeMillis()
                    YT_DLP_UPDATE_TIME.updateLong(now)
                }
        }

    private fun getLatestRelease(): Release =
        getClient().newCall(requestForReleases).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response body from releases API")
            val releaseList = jsonFormat.decodeFromString<List<Release>>(body.string())
            val stable = UPDATE_CHANNEL.getInt() == STABLE
            releaseList
                .filter { if (stable) it.name.toVersion() is Version.Stable else true }
                .maxByOrNull { it.name.toVersion() } ?: throw Exception("No valid release found")
        }

    /** Returns the newer release, or null when the app is up to date. Throws when it cannot tell. */
    suspend fun checkForUpdate(context: Context = App.context): Release? =
        withContext(Dispatchers.IO) {
            getLatestRelease().takeIf { context.getCurrentVersion() < it.name.toVersion() }
        }

    private fun Context.getCurrentVersion(): Version =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager
                .getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
                .versionName
                .toVersion()
        } else {
            packageManager.getPackageInfo(packageName, 0).versionName.toVersion()
        }

    private fun Context.getLatestApk() = File(getExternalFilesDir("apk"), "latest.apk")

    fun installLatestApk(context: Context = App.context) =
        context.run {
            kotlin
                .runCatching {
                    val contentUri =
                        FileProvider.getUriForFile(this, getFileProvider(), getLatestApk())
                    val intent =
                        Intent(Intent.ACTION_VIEW).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            setDataAndType(contentUri, "application/vnd.android.package-archive")
                        }
                    startActivity(intent)
                }
                .onFailure { throwable: Throwable ->
                    throwable.printStackTrace()
                    context.makeToast(R.string.app_update_failed)
                }
        }

    suspend fun deleteOutdatedApk(context: Context = App.context) =
        context.runCatching {
            val apkFile = getLatestApk()
            // Left behind when the app was closed during a download
            val anHourAgo = System.currentTimeMillis() - 3_600_000L
            apkFile.parentFile
                ?.listFiles { file ->
                    file.name.endsWith(PART_SUFFIX) && file.lastModified() < anHourAgo
                }
                ?.forEach { it.delete() }
            if (apkFile.exists()) {
                val apkVersion =
                    context.packageManager
                        .getPackageArchiveInfo(apkFile.absolutePath, 0)
                        ?.versionName
                        .toVersion()
                if (apkVersion == null || apkVersion <= context.getCurrentVersion()) {
                    apkFile.delete()
                }
            }
        }

    /**
     * Downloads the APK of [release] for this phone. The first [DownloadStatus.Progress] comes at
     * once, not only when GitHub has answered. The flow fails when there is no complete APK to
     * install.
     */
    fun downloadApk(context: Context = App.context, release: Release): Flow<DownloadStatus> =
        flow {
                emit(DownloadStatus.Progress(0))

                val apkFile = context.getLatestApk()
                val apkVersion =
                    context.packageManager
                        .getPackageArchiveInfo(apkFile.absolutePath, 0)
                        ?.versionName
                        .toVersion()
                if (apkVersion >= release.name.toVersion()) {
                    emit(DownloadStatus.Finished(apkFile))
                    return@flow
                }

                val preferredArch = Build.SUPPORTED_ABIS.first()
                val asset =
                    release.assets?.find { asset ->
                        asset.name?.contains(preferredArch, ignoreCase = true) == true
                    }
                        ?: release.assets?.find { asset ->
                            asset.name?.contains("universal", ignoreCase = true) == true ||
                                asset.name?.endsWith(".apk", ignoreCase = true) == true
                        }
                        ?: throw IOException("No APK in release ${release.name}")
                val url =
                    asset.browserDownloadUrl ?: throw IOException("No link for ${asset.name}")
                emitAll(downloadFile(url, apkFile, expectedSize = asset.size?.toLong() ?: 0L))
            }
            .flowOn(Dispatchers.IO)
            .distinctUntilChanged()

    /**
     * Writes to a file of its own and moves it to [saveFile] when it is complete, so a download
     * that was closed a moment ago cannot touch the file of the next one.
     */
    internal fun downloadFile(
        url: String,
        saveFile: File,
        expectedSize: Long,
    ): Flow<DownloadStatus> = flow {
        emit(DownloadStatus.Progress(0))

        getClient().newCall(Request.Builder().url(url).build()).await().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response body")
            val totalBytes = body.contentLength().takeIf { it > 0L } ?: expectedSize

            val partFile = File.createTempFile("update", PART_SUFFIX, saveFile.parentFile)
            try {
                var progressBytes = 0L
                var lastPercent = 0
                partFile.outputStream().use { outputStream ->
                    val inputStream = body.byteStream()
                    val data = ByteArray(64 * 1024)
                    while (true) {
                        val bytes = inputStream.read(data)
                        if (bytes == -1) break
                        outputStream.write(data, 0, bytes)
                        progressBytes += bytes
                        currentCoroutineContext().ensureActive()
                        if (totalBytes > 0L) {
                            val percent = (progressBytes * 100 / totalBytes).toInt()
                            if (percent != lastPercent) emit(DownloadStatus.Progress(percent))
                            lastPercent = percent
                        }
                    }
                }

                // GitHub lists the exact size, so a file that is cut off or is not the APK at all
                // (a Wi-Fi login page) is never offered for install.
                listOf(totalBytes, expectedSize).forEach {
                    if (it > 0L && it != progressBytes) {
                        throw IOException("Got $progressBytes of $it bytes")
                    }
                }
                if (!partFile.renameTo(saveFile)) throw IOException("Cannot write $saveFile")
            } finally {
                partFile.delete()
            }
        }
        emit(DownloadStatus.Finished(saveFile))
    }

    /** Unlike execute(), canceling the coroutine also ends a connection that is still being made. */
    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) =
                    continuation.resumeWithException(e)

                override fun onResponse(call: Call, response: Response) =
                    continuation.resume(response) { _, unused, _ -> unused.close() }
            }
        )
    }

    @Serializable
    data class Release(
        @SerialName("html_url") val htmlUrl: String? = null,
        @SerialName("tag_name") val tagName: String? = null,
        val name: String? = null,
        val draft: Boolean? = null,
        @SerialName("prerelease") val preRelease: Boolean? = null,
        @SerialName("created_at") val createdAt: String? = null,
        @SerialName("published_at") val publishedAt: String? = null,
        val assets: List<AssetsItem>? = null,
        val body: String? = null,
    )

    @Serializable
    data class AssetsItem(
        val name: String? = null,
        @SerialName("content_type") val contentType: String? = null,
        val size: Int? = null,
        @SerialName("download_count") val downloadCount: Int? = null,
        @SerialName("created_at") val createdAt: String? = null,
        @SerialName("updated_at") val updatedAt: String? = null,
        @SerialName("browser_download_url") val browserDownloadUrl: String? = null,
    )

    sealed class DownloadStatus {
        object NotYet : DownloadStatus()

        data class Progress(val percent: Int) : DownloadStatus()

        data class Finished(val file: File) : DownloadStatus()
    }

    private val pattern = Pattern.compile("""v?(\d+)\.(\d+)\.(\d+)(-(\w+)\.(\d+))?""")
    private val EMPTY_VERSION = Version.Stable()

    fun String?.toVersion(): Version =
        this?.run {
            val matcher = pattern.matcher(this)
            if (matcher.find()) {
                val major = matcher.group(1)?.toInt() ?: 0
                val minor = matcher.group(2)?.toInt() ?: 0
                val patch = matcher.group(3)?.toInt() ?: 0
                val buildNumber = matcher.group(6)?.toInt() ?: 0
                when (matcher.group(5)) {
                    "alpha" -> Version.Alpha(major, minor, patch, buildNumber)
                    "beta" -> Version.Beta(major, minor, patch, buildNumber)
                    "rc" -> Version.ReleaseCandidate(major, minor, patch, buildNumber)
                    else -> Version.Stable(major, minor, patch)
                }
            } else EMPTY_VERSION
        } ?: EMPTY_VERSION

    sealed class Version(val major: Int, val minor: Int, val patch: Int, val build: Int = 0) :
        Comparable<Version> {
        companion object {
            // private const val ABI = 1L
            private const val BUILD = 10L
            private const val VARIANT = 100L
            private const val PATCH = 10_000L
            private const val MINOR = 1_000_000L
            private const val MAJOR = 100_000_000L

            private const val STABLE = VARIANT * 4
            private const val ALPHA = VARIANT * 1
            private const val BETA = VARIANT * 2
            private const val RELEASE_CANDIDATE = VARIANT * 3
        }

        abstract fun toVersionName(): String

        abstract fun toNumber(): Long

        class Alpha(
            versionMajor: Int = 0,
            versionMinor: Int = 0,
            versionPatch: Int = 0,
            versionBuild: Int = 0,
        ) : Version(versionMajor, versionMinor, versionPatch, versionBuild) {
            override fun toVersionName(): String = "${major}.${minor}.${patch}-alpha.$build"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + ALPHA
        }

        class Beta(versionMajor: Int, versionMinor: Int, versionPatch: Int, versionBuild: Int) :
            Version(versionMajor, versionMinor, versionPatch, versionBuild) {
            override fun toVersionName(): String = "${major}.${minor}.${patch}-beta.$build"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + BETA
        }

        class ReleaseCandidate(
            versionMajor: Int,
            versionMinor: Int,
            versionPatch: Int,
            versionBuild: Int,
        ) : Version(versionMajor, versionMinor, versionPatch, versionBuild) {
            override fun toVersionName(): String = "${major}.${minor}.${patch}-rc.$build"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + RELEASE_CANDIDATE
        }

        class Stable(versionMajor: Int = 0, versionMinor: Int = 0, versionPatch: Int = 0) :
            Version(versionMajor, versionMinor, versionPatch) {
            override fun toVersionName(): String = "${major}.${minor}.${patch}"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + STABLE
            // Prioritize stable versions

        }

        override operator fun compareTo(other: Version): Int =
            this.toNumber().compareTo(other.toNumber())
    }
}
