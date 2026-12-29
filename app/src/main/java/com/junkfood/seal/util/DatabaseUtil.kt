package com.junkfood.seal.util

import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import androidx.room.Room
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.applicationScope
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.R
import com.junkfood.seal.database.AppDatabase
import com.junkfood.seal.database.backup.Backup
import com.junkfood.seal.database.backup.BackupUtil.BackupType
import com.junkfood.seal.database.backup.BackupUtil.decodeToBackup
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.database.objects.CookieProfile
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.database.objects.OptionShortcut
import com.junkfood.seal.database.objects.SavedCommentSet
import com.junkfood.seal.database.objects.SavedVideoInfo
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE DownloadedVideoInfo ADD COLUMN downloadTimeMillis INTEGER NOT NULL DEFAULT -1"
        )
        database.execSQL(
            "ALTER TABLE DownloadedVideoInfo ADD COLUMN averageSpeedBytesPerSec INTEGER NOT NULL DEFAULT -1"
        )
    }
}

private val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE DownloadedVideoInfo ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0"
        )
    }
}

private val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE DownloadedVideoInfo ADD COLUMN videoId TEXT NOT NULL DEFAULT ''"
        )
    }
}

private val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `SavedVideoInfo` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL DEFAULT '',
                `tagsJson` TEXT NOT NULL DEFAULT '[]',
                `videoUrl` TEXT NOT NULL DEFAULT '',
                `thumbnailUrl` TEXT NOT NULL DEFAULT '',
                `uploader` TEXT NOT NULL DEFAULT '',
                `uploadDate` TEXT NOT NULL DEFAULT '',
                `durationString` TEXT NOT NULL DEFAULT '',
                `viewCount` INTEGER NOT NULL DEFAULT -1,
                `likeCount` INTEGER NOT NULL DEFAULT -1,
                `extractor` TEXT NOT NULL DEFAULT '',
                `savedAtMillis` INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }
}

private val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `SavedCommentSet` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `videoTitle` TEXT NOT NULL,
                `uploader` TEXT NOT NULL DEFAULT '',
                `videoUrl` TEXT NOT NULL DEFAULT '',
                `thumbnailUrl` TEXT NOT NULL DEFAULT '',
                `commentsJson` TEXT NOT NULL DEFAULT '[]',
                `commentCount` INTEGER NOT NULL DEFAULT 0,
                `savedAtMillis` INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }
}

internal val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(database: SupportSQLiteDatabase) {
        listOf("groupId", "groupKind", "groupTitle").forEach { column ->
            database.execSQL(
                "ALTER TABLE DownloadedVideoInfo ADD COLUMN $column TEXT NOT NULL DEFAULT ''"
            )
        }
    }
}

object DatabaseUtil {
    private const val DATABASE_NAME = "app_database"
    private val db =
        Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            .addMigrations(
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
            )
            .fallbackToDestructiveMigration()
            .build()
    private val dao = db.videoInfoDao()

    fun insertInfo(vararg infoList: DownloadedVideoInfo) {
        applicationScope.launch(Dispatchers.IO) {
            db.withTransaction { infoList.forEach { dao.insertInfoDistinctByPath(it) } }
        }
    }

    init {
        applicationScope.launch {
            getTemplateFlow().collect {
                if (it.isEmpty()) PreferenceUtil.initializeTemplateSample()
            }
        }
    }

    fun getDownloadHistoryFlow() = dao.getDownloadHistoryFlow()

    fun getVisibleDownloadHistoryFlow() = dao.getVisibleDownloadHistoryFlow()

    fun getHiddenDownloadHistoryFlow() = dao.getHiddenDownloadHistoryFlow()

    /** Returns false, and tells the user, if the file could not be moved. */
    suspend fun hideItem(info: DownloadedVideoInfo): Boolean {
        val sourceFile = File(info.videoPath)
        if (info.videoPath.startsWith("content://")) {
            return hideDocument(info)
        } else if (sourceFile.exists()) {
            // Move the file into the hidden private folder
            val hiddenDir = FileUtil.getHiddenPrivateDirectory()
            val destFile = File(hiddenDir, sourceFile.name).let { candidate ->
                // Avoid name collisions
                if (!candidate.exists()) candidate
                else File(hiddenDir, "${info.id}_${sourceFile.name}")
            }
            // Prefer atomic rename (same filesystem); fall back to copy+delete across volumes
            val moved =
                sourceFile.renameTo(destFile) ||
                    runCatching {
                            sourceFile.copyTo(destFile, overwrite = true)
                            sourceFile.delete()
                        }
                        .getOrDefault(false)
            if (!moved) {
                // Android refuses files that another app, or an older installation, has saved.
                destFile.delete()
                withContext(Dispatchers.Main) { context.makeToast(R.string.file_not_changeable) }
                return false
            }
            // Remove old path from MediaStore (index-only; file is already gone)
            removeFromMediaStore(info.videoPath)
            // Update DB: mark hidden + save new path so we can move it back later
            dao.setHiddenAndPath(info.id, true, destFile.absolutePath)
        } else {
            // File doesn't exist on disk — just mark hidden in DB
            dao.setHidden(info.id, true)
        }
        return true
    }

    /** SD card files are only reachable as documents, so they are copied and then deleted there. */
    private suspend fun hideDocument(info: DownloadedVideoInfo): Boolean {
        val document = DocumentFile.fromSingleUri(context, Uri.parse(info.videoPath))
        if (document?.exists() != true) {
            dao.setHidden(info.id, true)
            return true
        }
        val source = File(document.name ?: info.videoTitle)
        val name = FileUtil.safeFileName("${info.id}_${source.nameWithoutExtension}")
        val destFile = File(FileUtil.getHiddenPrivateDirectory(), "$name.${source.extension}")
        val copied =
            runCatching {
                context.contentResolver.openInputStream(document.uri)!!.use { input ->
                    destFile.outputStream().use { input.copyTo(it) }
                } == document.length()
            }
        if (copied.getOrDefault(false) && document.delete()) {
            dao.setHiddenAndPath(info.id, true, destFile.absolutePath)
            return true
        }
        destFile.delete()
        withContext(Dispatchers.Main) { context.makeToast(R.string.file_not_changeable) }
        return false
    }

    suspend fun unhideItem(info: DownloadedVideoInfo) {
        val hiddenFile = File(info.videoPath)
        if (hiddenFile.exists()) {
            // Restore to the original SealPlus download directory
            val downloadDir = FileUtil.getExternalDownloadDirectory()
            val destFile = File(downloadDir, hiddenFile.name).let { candidate ->
                if (!candidate.exists()) candidate
                else File(downloadDir, "${info.id}_${hiddenFile.name}")
            }
            // Prefer atomic rename; fall back to copy+delete
            val moved = hiddenFile.renameTo(destFile)
            if (!moved) {
                hiddenFile.copyTo(destFile, overwrite = true)
                hiddenFile.delete()
            }
            MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), null, null)
            // Update DB: mark visible + save restored path
            dao.setHiddenAndPath(info.id, false, destFile.absolutePath)
        } else {
            dao.setHidden(info.id, false)
        }
    }

    private fun removeFromMediaStore(filePath: String) {
        val selection = "${MediaStore.MediaColumns.DATA} = ?"
        val args = arrayOf(filePath)
        listOf(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        ).forEach { uri ->
            runCatching { context.contentResolver.delete(uri, selection, args) }
        }
    }

    private suspend fun getDownloadHistory() = dao.getDownloadHistory()

    fun getTemplateFlow() = dao.getTemplateFlow()

    fun getCookiesFlow() = dao.getCookieProfileFlow()

    /** Known before the download sheet opens, so that it has its full height from the start. */
    val cookieProfiles =
        dao.getCookieProfileFlow()
            .stateIn(App.applicationScope, SharingStarted.Eagerly, emptyList())

    fun getShortcuts() = dao.getOptionShortcuts()

    suspend fun deleteShortcut(shortcut: OptionShortcut) = dao.deleteShortcut(shortcut)

    suspend fun insertShortcut(shortcut: OptionShortcut) = dao.insertShortcut(shortcut)

    suspend fun getCookieProfileList() = dao.getCookieProfileList()

    suspend fun getCookieById(id: Int) = dao.getCookieById(id)

    suspend fun deleteCookieProfile(profile: CookieProfile) = dao.deleteCookieProfile(profile)

    suspend fun insertCookieProfile(profile: CookieProfile) = dao.insertCookieProfile(profile)

    suspend fun updateCookieProfile(profile: CookieProfile) = dao.updateCookieProfile(profile)

    suspend fun getTemplateList() = dao.getTemplateList()

    suspend fun getShortcutList() = dao.getShortcutList()

    suspend fun deleteInfoList(infoList: List<DownloadedVideoInfo>, deleteFile: Boolean = false) =
        withContext(Dispatchers.IO) {
            dao.deleteInfoList(infoList)
            val ownThumbnails = context.filesDir.resolve("thumbnails").absolutePath
            var hasFileLeft = false
            infoList.forEach { info ->
                // Thumbnails of direct files are made by the app, so nothing else removes them.
                info.thumbnailUrl
                    .removePrefix("file://")
                    .takeIf { it.startsWith(ownThumbnails) }
                    ?.let { File(it).delete() }
                if (deleteFile && !FileUtil.deleteFile(info.videoPath)) hasFileLeft = true
            }
            if (hasFileLeft) {
                withContext(Dispatchers.Main) { context.makeToast(R.string.file_not_changeable) }
            }
        }

    suspend fun getInfoById(id: Int): DownloadedVideoInfo = dao.getInfoById(id)

    suspend fun deleteInfoById(id: Int) = dao.deleteInfoById(id)

    suspend fun insertTemplate(commandTemplate: CommandTemplate) =
        dao.insertTemplate(commandTemplate)

    suspend fun updateTemplate(commandTemplate: CommandTemplate) {
        dao.updateTemplate(commandTemplate)
    }

    suspend fun importBackup(backup: Backup, types: Set<BackupType>): Int {
        var cnt = 0
        backup.run {
            if (types.contains(BackupType.DownloadHistory)) {
                // Imported rows get a new id, so it must not count when looking for duplicates.
                val itemList = getDownloadHistory().mapTo(HashSet()) { it.copy(id = 0) }

                if (!downloadHistory.isNullOrEmpty()) {
                    dao.insertAll(
                        downloadHistory
                            .map { it.copy(id = 0) }
                            .filterNot { itemList.contains(it) }
                            .also { cnt += it.size }
                    )
                }
            }
            if (types.contains(BackupType.CommandTemplate)) {
                if (templates != null) {
                    val templateList = getTemplateList().mapTo(HashSet()) { it.copy(id = 0) }
                    dao.importTemplates(
                        templates
                            .map { it.copy(id = 0) }
                            .filterNot { templateList.contains(it) }
                            .also { cnt += it.size }
                    )
                }
            }
            if (types.contains(BackupType.CommandShortcut)) {
                val shortcutList = getShortcutList().mapTo(HashSet()) { it.copy(id = 0) }
                if (shortcuts != null) {
                    dao.insertAllShortcuts(
                        shortcuts
                            .map { it.copy(id = 0) }
                            .filterNot { shortcutList.contains(it) }
                            .also { cnt += it.size }
                    )
                }
            }
        }
        return cnt
    }

    suspend fun importTemplatesFromJson(json: String): Int {
        json
            .decodeToBackup()
            .onSuccess { backup ->
                return importBackup(
                    backup = backup,
                    types = setOf(BackupType.CommandTemplate, BackupType.CommandShortcut),
                )
            }
            .onFailure { it.printStackTrace() }
        return 0
    }

    suspend fun deleteTemplateById(id: Int) = dao.deleteTemplateById(id)

    suspend fun deleteTemplates(templates: List<CommandTemplate>) = dao.deleteTemplates(templates)

    fun getSavedVideoInfoFlow() = dao.getSavedVideoInfoFlow()

    suspend fun insertSavedVideoInfo(info: SavedVideoInfo): Long =
        withContext(Dispatchers.IO) { dao.insertSavedVideoInfo(info) }

    suspend fun getSavedVideoInfoById(id: Int): SavedVideoInfo? =
        withContext(Dispatchers.IO) { dao.getSavedVideoInfoById(id) }

    suspend fun deleteSavedVideoInfoById(id: Int) =
        withContext(Dispatchers.IO) { dao.deleteSavedVideoInfoById(id) }

    fun getSavedCommentSetFlow() = dao.getSavedCommentSetFlow()

    suspend fun insertSavedCommentSet(commentSet: SavedCommentSet): Long =
        withContext(Dispatchers.IO) { dao.insertSavedCommentSet(commentSet) }

    suspend fun getSavedCommentSetById(id: Int): SavedCommentSet? =
        withContext(Dispatchers.IO) { dao.getSavedCommentSetById(id) }

    suspend fun deleteSavedCommentSetById(id: Int) =
        withContext(Dispatchers.IO) { dao.deleteSavedCommentSetById(id) }

    private const val TAG = "DatabaseUtil"
}
