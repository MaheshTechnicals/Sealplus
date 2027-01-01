package com.junkfood.seal.util

import android.content.ActivityNotFoundException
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
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

const val THUMBNAIL_REGEX = "\\.(jpg|png)$"
const val SUBTITLE_REGEX = "\\.(lrc|vtt|srt|ass|json3|srv.|ttml)$"
private const val PRIVATE_DIRECTORY_SUFFIX = ".SealPlus"

/** A phone without an app for archives still has the file. */
fun Context.explainUnopened(error: Throwable) =
    makeToast(if (error is ActivityNotFoundException) R.string.file_no_app else R.string.file_unavailable)

object FileUtil {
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
                // Hardly any app says that it opens subtitles, but every phone can show text.
                if (path.orEmpty().contains(Regex(SUBTITLE_REGEX))) setDataAndType(it.data, "text/plain")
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

    /** Returns false if the file is still there. */
    fun deleteFile(path: String): Boolean =
        if (path.startsWith("content://")) {
            val document = DocumentFile.fromSingleUri(context, Uri.parse(path))
            runCatching { document?.exists() != true || document.delete() }.getOrDefault(false)
        } else {
            val file = File(path)
            file.delete() || !file.exists()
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

    /**
     * Adds [files] and what belongs to them (subtitles, thumbnail) to the media library, and returns
     * the paths of the media files. [includeFolder] takes the whole folder, for split chapters.
     */
    fun scanSavedFiles(files: List<File>, includeFolder: Boolean = false): List<String> {
        val related =
            files.flatMap { file ->
                file.parentFile
                    ?.listFiles { other ->
                        other.isFile &&
                            (includeFolder ||
                                other.name.startsWith(file.nameWithoutExtension + "."))
                    }
                    ?.toList()
                    .orEmpty()
            }
        val paths = (files + related).map { it.absolutePath }.distinct()
        MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        return if (includeFolder) {
            paths.filterNot {
                it.contains(Regex(THUMBNAIL_REGEX)) || it.contains(Regex(SUBTITLE_REGEX))
            }
        } else files.map { it.absolutePath }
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
     *
     * Subtitles are only in the result when they are the download itself, see [isSubtitleWanted]. A
     * picture is only when [isAnyFileWanted].
     */
    @CheckResult
    fun moveFilesToSdcard(
        tempPath: File,
        sdcardUri: String,
        isSubtitleWanted: Boolean = false,
        isAnyFileWanted: Boolean = false,
    ): Result<List<String>> =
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
                        copy = { it to copyToDocumentDir(it, destDir) },
                        undo = { (_, copy) ->
                            DocumentsContract.deleteDocument(context.contentResolver, copy)
                        },
                    )
                    .getOrThrow()
                    // Subtitles and thumbnails belong to a video. They are no downloads themselves.
                    .filter { (file, _) ->
                        isAnyFileWanted ||
                            !file.name.contains(Regex(THUMBNAIL_REGEX)) &&
                                (isSubtitleWanted || !file.name.contains(Regex(SUBTITLE_REGEX)))
                    }
                    .map { (_, copy) -> copy.toString() }
            }

    /**
     * Moves every file in [source] to the same place in [target], and returns the new paths. An old
     * file with the same name stays: the user may have changed it, and Android does not let an app
     * replace the files of another one. A new file that is just the same is not saved twice.
     */
    internal fun moveKeepingFolders(source: File, target: File): List<String> {
        val paths =
            source.walkTopDown().filter { it.isFile }.toList().map { file ->
                val folder = target.resolve(file.relativeTo(source)).parentFile!!.apply { mkdirs() }
                val old = File(folder, file.name)
                val isSame =
                    runCatching {
                            old.length() == file.length() && old.readBytes().contentEquals(file.readBytes())
                        }
                        .getOrDefault(false)
                if (isSame) return@map old.absolutePath
                val saved = nextFreeFile(folder, file.nameWithoutExtension, file.extension)
                if (!file.renameTo(saved)) file.copyTo(saved)
                saved.absolutePath
            }
        source.deleteRecursively()
        return paths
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

    /** Deletes the partial files of the download with this [taskId]. */
    fun deleteTempFilesForTask(taskId: String) {
        getTaskTempDir(taskId).deleteRecursively()
    }

    /** Characters that Android or yt-dlp's output template do not accept in a file name. */
    private val unsafeNameCharacters = Regex("[\\\\/:*?\"<>|%\\[\\]&=\\p{Cntrl}]")

    /**
     * File name limit is 255 bytes, and most non-Latin letters take 3 bytes each. The rest is left
     * for " (2)", an extension and yt-dlp's own endings such as ".f137.mp4.part-Frag1000.part".
     */
    private const val MAX_NAME_BYTES = 180

    /** Turns [title] into a safe file name without an extension. Leading dots would hide the file. */
    internal fun safeFileName(title: String): String =
        title
            .replace(unsafeNameCharacters, "_")
            .trimStart('.', ' ')
            .takeUtf8Bytes(MAX_NAME_BYTES)
            .trim()
            .ifBlank { "video" }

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

    fun Context.getConfigDirectory(): File = cacheDir

    fun Context.getConfigFile(suffix: String = "") = File(getConfigDirectory(), "config$suffix.txt")

    fun Context.getCookiesFile() = File(getConfigDirectory(), "cookies.txt")

    fun getExternalTempDir() =
        File(getExternalDownloadDirectory(), "tmp").apply {
            mkdirs()
            createEmptyFile(".nomedia")
        }

    /**
     * Folder for the unfinished files of one task. The video id is not used, because sites choose it:
     * two streams can both be called "index", and an id can contain a path.
     */
    fun getTaskTempDir(taskId: String): File =
        getExternalTempDir().resolve(UUID.nameUUIDFromBytes(taskId.toByteArray()).toString())

    /** Up to 3.1.0 the folder had the name of the video id. Keeps what such a task has so far. */
    fun adoptOldTempDir(taskId: String, videoId: String) {
        findOldTempDir(getExternalTempDir(), videoId)?.let { old ->
            val new = getTaskTempDir(taskId)
            if (!new.exists()) old.renameTo(new)
        }
    }

    /**
     * The folder with the name of the video id, if there is one right in [tempDir]. Never throws: the
     * app does this at every start, and some ids are longer than any file name can be.
     */
    internal fun findOldTempDir(tempDir: File, videoId: String): File? {
        if (videoId.isBlank() || videoId == "." || videoId == ".." || '/' in videoId) return null
        return File(tempDir, videoId).takeIf { it.isDirectory }
    }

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
}
