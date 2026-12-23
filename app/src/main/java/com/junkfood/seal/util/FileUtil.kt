package com.junkfood.seal.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.annotation.CheckResult
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.R
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

const val AUDIO_REGEX = "(mp3|aac|opus|m4a)$"
const val THUMBNAIL_REGEX = "\\.(jpg|png)$"
const val SUBTITLE_REGEX = "\\.(lrc|vtt|srt|ass|json3|srv.|ttml)$"
private const val PRIVATE_DIRECTORY_SUFFIX = ".SealPlus"

object FileUtil {
    private val TEMP_SUFFIXES =
        listOf(
            ".part",
            ".ytdl",
            ".aria2",
            ".tmp",
            ".temp",
            ".partial",
            ".download",
            ".info.json",
        )

    fun openFileFromResult(downloadResult: Result<List<String>>) {
        val filePaths = downloadResult.getOrNull()
        if (filePaths.isNullOrEmpty()) return
        openFile(filePaths.first()) {
            App.applicationScope.launch(Dispatchers.Main) {
                context.makeToast(R.string.file_unavailable)
            }
        }
    }

    inline fun openFile(path: String, onFailureCallback: (Throwable) -> Unit) =
        path
            .runCatching {
                createIntentForOpeningFile(this)?.run { context.startActivity(this) }
                    ?: throw Exception()
            }
            .onFailure { onFailureCallback(it) }

    private fun createIntentForFile(path: String?): Intent? {
        if (path == null) return null

        val uri =
            path
                .runCatching {
                    DocumentFile.fromSingleUri(context, Uri.parse(path)).run {
                        if (this?.exists() == true) {
                            this.uri
                        } else if (File(this@runCatching).exists()) {
                            FileProvider.getUriForFile(
                                context,
                                context.getFileProvider(),
                                File(this@runCatching),
                            )
                        } else null
                    }
                }
                .getOrNull() ?: return null

        return Intent().apply {
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            data = uri
        }
    }

    fun createIntentForOpeningFile(path: String?): Intent? =
        createIntentForFile(path)?.let {
            it.apply {
                action = (Intent.ACTION_VIEW)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

    fun createIntentForSharingFile(path: String?): Intent? =
        createIntentForFile(path)?.apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_STREAM, data)
            val mimeType = data?.let { context.contentResolver.getType(it) } ?: "media/*"
            setDataAndType(this.data, mimeType)
            clipData = ClipData(null, arrayOf(mimeType), ClipData.Item(data))
        }

    fun Context.getFileProvider() = "$packageName.provider"

    fun String.getFileSize(): Long =
        this.run {
            val length = File(this).length()
            if (length == 0L) DocumentFile.fromSingleUri(context, Uri.parse(this))?.length() ?: 0L
            else length
        }

    fun String.getFileName(): String =
        this.run {
            File(this).nameWithoutExtension.ifEmpty {
                DocumentFile.fromSingleUri(context, Uri.parse(this))?.name ?: "video"
            }
        }

    fun deleteFile(path: String) =
        path.runCatching {
            if (!File(path).delete()) DocumentFile.fromSingleUri(context, Uri.parse(this))?.delete()
        }

    @CheckResult
    fun scanFileToMediaLibraryPostDownload(title: String, downloadDir: String): List<String> =
        File(downloadDir)
            .walkTopDown()
            .filter { it.isFile && it.absolutePath.contains(title) }
            .map { it.absolutePath }
            .toMutableList()
            .apply {
                MediaScannerConnection.scanFile(context, this.toList().toTypedArray(), null, null)
                removeAll {
                    it.contains(Regex(THUMBNAIL_REGEX)) || it.contains(Regex(SUBTITLE_REGEX))
                }
            }

    fun scanDownloadDirectoryToMediaLibrary(downloadDir: String) =
        File(downloadDir)
            .walkTopDown()
            .filter { it.isFile }
            .map { it.absolutePath }
            .run {
                MediaScannerConnection.scanFile(context, this.toList().toTypedArray(), null, null)
            }

    /**
     * Moves every file in [tempPath] to the SD card folder [sdcardUri] and returns the new URIs.
     *
     * If any file cannot be copied (card full or removed, permission lost), the result is a failure
     * and [tempPath] is kept, so the finished download is not lost and Retry can move it again.
     */
    @CheckResult
    fun moveFilesToSdcard(tempPath: File, sdcardUri: String): Result<List<String>> =
        runCatching {
                Uri.parse(sdcardUri).run {
                    DocumentsContract.buildDocumentUriUsingTree(
                        this,
                        DocumentsContract.getTreeDocumentId(this),
                    )
                }
            }
            .mapCatching { destDir ->
                copyAllThenDelete(
                        source = tempPath,
                        copy = { copyToDocumentDir(it, destDir) },
                        undo = { DocumentsContract.deleteDocument(context.contentResolver, it) },
                    )
                    .getOrThrow()
                    .map { it.toString() }
            }

    /** Copies [file] into [destDir]. Throws, and removes the partial copy, when it is incomplete. */
    private fun copyToDocumentDir(file: File, destDir: Uri): Uri {
        val resolver = context.contentResolver
        val mimeType =
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension) ?: "*/*"
        val destUri =
            DocumentsContract.createDocument(resolver, destDir, mimeType, file.name)
                ?: throw IOException("Cannot create ${file.name} on the SD card")
        try {
            val output =
                resolver.openOutputStream(destUri)
                    ?: throw IOException("Cannot write ${file.name} to the SD card")
            // use {} also reports errors from close(), which is where a full card can show up.
            val copied = output.use { out -> file.inputStream().use { it.copyTo(out) } }
            if (copied != file.length()) {
                throw IOException("Only $copied of ${file.length()} bytes of ${file.name} were copied")
            }
        } catch (th: Throwable) {
            runCatching { DocumentsContract.deleteDocument(resolver, destUri) }
            throw th
        }
        return destUri
    }

    /**
     * Copies every file under [source] and deletes [source] only after all copies succeeded. When
     * one copy fails, the copies already made are undone and [source] is left as it was.
     */
    internal fun <T> copyAllThenDelete(
        source: File,
        copy: (File) -> T,
        undo: (T) -> Unit,
    ): Result<List<T>> {
        val copies = mutableListOf<T>()
        return runCatching {
                source.walkTopDown().filter { it.isFile }.forEach { copies += copy(it) }
                source.deleteRecursively()
                copies.toList()
            }
            .onFailure { copies.forEach { runCatching { undo(it) } } }
    }

    fun clearTempFiles(downloadDir: File): Int {
        var count = 0
        downloadDir.walkTopDown().forEach {
            if (it.isFile && !it.isHidden) {
                if (it.delete()) count++
            }
        }
        return count
    }

    fun deleteTempFilesByBaseName(baseName: String): Int {
        val safeName = baseName.trim()
        if (safeName.length < 3) return 0
        val tempDir = getExternalTempDir()
        var count = 0
        tempDir.walkTopDown().forEach {
            // The temp folder itself holds the files of every task, so it is never a match.
            if (it != tempDir && matchesTempBaseName(it.name, safeName)) {
                if (it.isDirectory) {
                    if (it.deleteRecursively()) count++
                } else if (shouldDeleteTempFile(it.name) && it.delete()) {
                    count++
                }
            }
        }
        return count
    }

    fun deleteTempFilesForTask(baseName: String, videoId: String?): Int {
        val idDir =
            taskTempDir(getExternalTempDir(), videoId) ?: return deleteTempFilesByBaseName(baseName)
        return if (idDir.exists() && idDir.deleteRecursively()) 1 else 0
    }

    /**
     * Folder name for a video id, or null when the id has no usable name.
     *
     * The id comes from the website and can be anything. Direct-file URLs use the whole URL (with
     * its signed query string) as the id, and "/sdcard/Download" or ".." would point outside the
     * temp folder. Every place that turns an id into a path must use this name.
     */
    internal fun safeTempChild(id: String?): String? =
        id?.replace(Regex("[\\\\/:*?\"<>|%&=\\[\\]\\p{Cntrl}]"), "_")
            ?.trim()
            ?.takeUtf8Bytes(120)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it != "." && it != ".." }

    /** The temp folder of one download, always directly inside [tempDir], or null if [id] has none. */
    internal fun taskTempDir(tempDir: File, id: String?): File? =
        safeTempChild(id)?.let { tempDir.resolve(it) }?.takeIf {
            it.canonicalFile.parentFile == tempDir.canonicalFile
        }

    /** The longest start of this text that fits in [maxBytes] of UTF-8, without cutting a character. */
    internal fun String.takeUtf8Bytes(maxBytes: Int): String {
        var bytes = 0
        var end = 0
        while (end < length) {
            val codePoint = codePointAt(end)
            bytes +=
                when {
                    codePoint < 0x80 -> 1
                    codePoint < 0x800 -> 2
                    codePoint < 0x10000 -> 3
                    else -> 4
                }
            if (bytes > maxBytes) break
            end += Character.charCount(codePoint)
        }
        return substring(0, end)
    }

    private fun matchesTempBaseName(name: String, baseName: String): Boolean {
        val prefixMatch = name.startsWith(baseName, ignoreCase = true)
        if (!prefixMatch) return false
        if (name.length == baseName.length) return true
        val next = name[baseName.length]
        return next == '.' || next == '_' || next == '-' || next == ' ' || next == '[' || next == '('
    }

    private fun shouldDeleteTempFile(name: String): Boolean {
        if (TEMP_SUFFIXES.any { suffix -> name.endsWith(suffix, ignoreCase = true) }) return true
        val lowerName = name.lowercase()
        return lowerName.contains(".part") ||
            lowerName.contains(".ytdl") ||
            lowerName.contains(".aria2")
    }

    fun Context.getConfigDirectory(): File = cacheDir

    fun Context.getConfigFile(suffix: String = "") = File(getConfigDirectory(), "config$suffix.txt")

    fun Context.getCookiesFile() = File(getConfigDirectory(), "cookies.txt")

    fun getExternalTempDir() =
        File(getExternalDownloadDirectory(), "tmp").apply {
            mkdirs()
            createEmptyFile(".nomedia")
        }

    /** Temp folder for the video with this [id], created if needed. */
    fun getExternalTempDir(id: String): File = getSdcardTempDir(id).also { it.mkdirs() }

    /**
     * Folder where files wait before they are moved to the SD card. Everything in it is moved, so
     * a video whose id has no usable name gets [UNNAMED_TEMP_DIR], never the shared temp folder.
     */
    fun getSdcardTempDir(id: String): File =
        getExternalTempDir().let { taskTempDir(it, id) ?: it.resolve(UNNAMED_TEMP_DIR) }

    fun Context.getArchiveFile(): File = filesDir.createEmptyFile("archive.txt").getOrThrow()

    fun Context.getInternalTempDir() = File(filesDir, "tmp")

    internal fun getExternalDownloadDirectory() =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "SealPlus")
            .also { it.mkdirs() }

    fun getDocsDirectory(): File =
        File(getExternalDownloadDirectory(), "docs").also { it.mkdirs() }

    internal fun getExternalPrivateDownloadDirectory() =
        File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            PRIVATE_DIRECTORY_SUFFIX,
        )

    fun getHiddenPrivateDirectory(): File =
        File(getExternalDownloadDirectory(), ".private").also {
            it.mkdirs()
            // .nomedia tells gallery apps not to index anything in this folder
            File(it, ".nomedia").apply { if (!exists()) createNewFile() }
        }

    fun File.createEmptyFile(fileName: String): Result<File> =
        this.runCatching {
            mkdirs()
            resolve(fileName).also { file ->
                if (!file.exists() && !file.createNewFile()) {
                    throw java.io.IOException("Failed to create file: ${file.absolutePath}")
                }
            }
        }.onFailure { it.printStackTrace() }

    fun writeContentToFile(content: String, file: File): File = file.apply { writeText(content) }

    fun isPrimaryStorageUri(treeUri: Uri): Boolean {
        val path = treeUri.path ?: return false
        return path.contains("primary:")
    }

    fun getRealPath(treeUri: Uri): String {
        val path: String = treeUri.path.toString()
        return if (path.contains("primary:")) {
            val last: String = path.split("primary:").last()
            Environment.getExternalStorageDirectory().absolutePath + "/$last"
        } else {
            Log.w(TAG, "Non-primary URI path: $path — caller should use DocumentFile API")
            context.makeToast(R.string.directory_not_supported)
            getExternalDownloadDirectory().absolutePath
        }
    }

    private const val TAG = "FileUtil"
    private const val UNNAMED_TEMP_DIR = "unnamed"
}
