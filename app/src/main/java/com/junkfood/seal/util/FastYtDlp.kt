package com.junkfood.seal.util

import android.content.Context
import android.util.Log
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Lets yt-dlp start faster and remember the player of YouTube, which it otherwise takes apart again
 * for every video. See assets/fast_ytdlp.py.
 *
 * The app then runs a copy of yt-dlp. The original stays as it is, and is used until the copy is
 * ready and whenever something goes wrong with it.
 */
object FastYtDlp {
    private const val TAG = "FastYtDlp"
    private const val SCRIPT = "fast_ytdlp.py"

    /** One player is about 4 MB. YouTube uses two of them and has a new one every few days. */
    private const val MAX_PLAYERS = 4

    private fun originalOf(context: Context) =
        context.noBackupFilesDir.resolve("youtubedl-android/yt-dlp/yt-dlp")

    private fun copiesOf(context: Context) = context.noBackupFilesDir.resolve("yt-dlp-fast")

    private fun cacheOf(context: Context) = context.cacheDir.resolve("yt-dlp")

    /** The name changes with yt-dlp, and with the app because that can bring a new Python. */
    private fun copyOf(context: Context): File {
        val original = originalOf(context)
        val appTime = File(context.packageCodePath).lastModified()
        return copiesOf(context)
            .resolve("${original.length()}-${original.lastModified()}-$appTime")
    }

    /** Uses the copy if there is one for this version of yt-dlp. Takes no time. */
    fun use(context: Context) {
        val copy = copyOf(context)
        setYtDlp(copy.takeIf { it.isFile } ?: originalOf(context))
    }

    private var failedCopy: File? = null

    /**
     * Creates the copy if there is none yet, which takes some seconds. A download waits for it: only
     * the copy loads several parts at once, so without it the first download after an update of the
     * app or of yt-dlp was much slower than all others.
     */
    @Synchronized
    fun prepare(context: Context) {
        val copy = copyOf(context)
        if (copy == failedCopy) return
        runCatching {
                if (!copy.isFile) {
                    copiesOf(context).mkdirs()
                    val script = context.cacheDir.resolve(SCRIPT)
                    context.assets.open(SCRIPT).use { it.copyTo(script.outputStream()) }
                    val unfinished = File(copy.path + ".new")
                    python(script.path, originalOf(context).path, unfinished.path)
                    // Only a copy that runs is used.
                    val version = python(unfinished.path, "--version")
                    check(version.isNotBlank() && unfinished.renameTo(copy)) { "No version" }
                }
                setYtDlp(copy)
            }
            .onFailure {
                failedCopy = copy
                Log.w(TAG, "yt-dlp stays as it is: ${it.message}")
                setYtDlp(originalOf(context))
            }
    }

    /** Call it at app start only: a running yt-dlp still reads from its own file. */
    fun deleteOldCopies(context: Context) {
        val current = copyOf(context)
        copiesOf(context).listFiles()?.filter { it != current }?.forEach { it.delete() }
    }

    /** Call it before each run. */
    fun addCache(context: Context, request: YoutubeDLRequest) {
        if (request.hasOption("--cache-dir") || request.hasOption("--no-cache-dir")) return
        val cache = cacheOf(context)
        playersIn(cache).drop(MAX_PLAYERS).forEach { it.delete() }
        request.addOption("--cache-dir", cache.absolutePath)
    }

    /**
     * True if yt-dlp could not read the player although it was kept from an earlier run. It is
     * deleted then, and the next run gets it again.
     */
    fun forgetBrokenPlayer(context: Context, messages: String): Boolean =
        messages.contains("challenge solving failed") &&
            playersIn(cacheOf(context)).isNotEmpty() &&
            cacheOf(context).deleteRecursively()

    /** Newest first. */
    private fun playersIn(cache: File): List<File> =
        cache
            .resolve("challenge-solver")
            .listFiles { file -> file.name.startsWith("player") }
            .orEmpty()
            .sortedByDescending { it.lastModified() }

    private fun python(vararg arguments: String): String {
        val process =
            ProcessBuilder(listOf(libraryValue("pythonPath").toString()) + arguments)
                .redirectErrorStream(true)
                .apply {
                    environment()["LD_LIBRARY_PATH"] = libraryValue("ENV_LD_LIBRARY_PATH").toString()
                    environment()["PYTHONHOME"] = libraryValue("ENV_PYTHONHOME").toString()
                    environment()["TMPDIR"] = libraryValue("TMPDIR").toString()
                }
                .start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor(1, TimeUnit.MINUTES) && process.exitValue() == 0) { output.takeLast(500) }
        return output
    }

    private fun setYtDlp(file: File) {
        runCatching { libraryField("ytdlpPath").set(null, file) }
            .onFailure { Log.w(TAG, "The library has changed: ${it.message}") }
    }

    private fun libraryValue(name: String): Any? = libraryField(name).get(null)

    /** The library keeps these to itself. */
    private fun libraryField(name: String) =
        YoutubeDL::class.java.getDeclaredField(name).apply { isAccessible = true }
}
