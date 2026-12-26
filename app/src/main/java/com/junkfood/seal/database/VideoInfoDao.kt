package com.junkfood.seal.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.database.objects.CookieProfile
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.database.objects.OptionShortcut
import com.junkfood.seal.database.objects.SavedCommentSet
import com.junkfood.seal.database.objects.SavedVideoInfo
import kotlinx.coroutines.flow.Flow

/** 250,000 characters are at most 1 MB of UTF-8, which fits into a cursor window of 2 MB. */
private const val COMMENTS_PART_LENGTH = 250_000

@Dao
interface VideoInfoDao {

    @Insert suspend fun insert(info: DownloadedVideoInfo)

    @Insert suspend fun insertAll(infoList: List<DownloadedVideoInfo>)

    @Query("select * from DownloadedVideoInfo")
    fun getDownloadHistoryFlow(): Flow<List<DownloadedVideoInfo>>

    @Query("select * from DownloadedVideoInfo where isHidden = 0")
    fun getVisibleDownloadHistoryFlow(): Flow<List<DownloadedVideoInfo>>

    @Query("select * from DownloadedVideoInfo where isHidden = 1")
    fun getHiddenDownloadHistoryFlow(): Flow<List<DownloadedVideoInfo>>

    @Query("UPDATE DownloadedVideoInfo SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: Int, hidden: Boolean)

    @Query("UPDATE DownloadedVideoInfo SET isHidden = :hidden, videoPath = :newPath WHERE id = :id")
    suspend fun setHiddenAndPath(id: Int, hidden: Boolean, newPath: String)

    @Query("select * from DownloadedVideoInfo")
    suspend fun getDownloadHistory(): List<DownloadedVideoInfo>

    @Query("select * from DownloadedVideoInfo where id=:id")
    suspend fun getInfoById(id: Int): DownloadedVideoInfo

    @Query("DELETE FROM DownloadedVideoInfo WHERE id = :id") suspend fun deleteInfoById(id: Int)

    @Query("DELETE FROM DownloadedVideoInfo WHERE videoPath = :path")
    suspend fun deleteInfoByPath(path: String)

    @Query("select * from DownloadedVideoInfo where videoPath = :path")
    suspend fun getInfoByPath(path: String): DownloadedVideoInfo?

    @Transaction
    suspend fun insertInfoDistinctByPath(
        videoInfo: DownloadedVideoInfo,
        path: String = videoInfo.videoPath,
    ) {
        // Downloaded again: the file is new, and so are its time and speed.
        deleteInfoByPath(path)
        insert(videoInfo)
    }

    @Delete suspend fun deleteInfo(vararg info: DownloadedVideoInfo)

    @Delete @Transaction suspend fun deleteInfoList(idList: List<DownloadedVideoInfo>)

    @Query("SELECT * FROM CommandTemplate") fun getTemplateFlow(): Flow<List<CommandTemplate>>

    @Query("SELECT * FROM CommandTemplate") suspend fun getTemplateList(): List<CommandTemplate>

    @Query("select * from CookieProfile") fun getCookieProfileFlow(): Flow<List<CookieProfile>>

    @Query("select * from CookieProfile") suspend fun getCookieProfileList(): List<CookieProfile>

    @Insert suspend fun insertTemplate(template: CommandTemplate): Long

    @Insert @Transaction suspend fun importTemplates(templateList: List<CommandTemplate>)

    @Update suspend fun updateTemplate(template: CommandTemplate)

    @Delete suspend fun deleteTemplate(template: CommandTemplate)

    @Query("SELECT * FROM CommandTemplate where id = :id")
    suspend fun getTemplateById(id: Int): CommandTemplate

    @Query("select * from CookieProfile where id=:id")
    suspend fun getCookieById(id: Int): CookieProfile?

    @Update suspend fun updateCookieProfile(cookieProfile: CookieProfile)

    @Delete suspend fun deleteCookieProfile(cookieProfile: CookieProfile)

    @Insert suspend fun insertCookieProfile(cookieProfile: CookieProfile)

    @Query("delete from CommandTemplate where id=:id") suspend fun deleteTemplateById(id: Int)

    @Delete suspend fun deleteTemplates(templates: List<CommandTemplate>)

    @Query("select * from OptionShortcut") fun getOptionShortcuts(): Flow<List<OptionShortcut>>

    @Query("select * from OptionShortcut") suspend fun getShortcutList(): List<OptionShortcut>

    @Delete suspend fun deleteShortcut(optionShortcut: OptionShortcut)

    @Insert suspend fun insertShortcut(optionShortcut: OptionShortcut): Long

    @Transaction @Insert suspend fun insertAllShortcuts(shortcuts: List<OptionShortcut>)

    @Insert suspend fun insertSavedVideoInfo(info: SavedVideoInfo): Long

    @Query("SELECT * FROM SavedVideoInfo ORDER BY savedAtMillis DESC")
    fun getSavedVideoInfoFlow(): Flow<List<SavedVideoInfo>>

    @Query("SELECT * FROM SavedVideoInfo WHERE id = :id") suspend fun getSavedVideoInfoById(id: Int): SavedVideoInfo?

    @Query("DELETE FROM SavedVideoInfo WHERE id = :id") suspend fun deleteSavedVideoInfoById(id: Int)

    @Insert suspend fun insertSavedCommentSet(commentSet: SavedCommentSet): Long

    // Without the comments ('[]'): a row that is bigger than the cursor window cannot be read.
    @Query(
        "SELECT id, videoTitle, uploader, videoUrl, thumbnailUrl, '[]' AS commentsJson, " +
            "commentCount, savedAtMillis FROM SavedCommentSet ORDER BY savedAtMillis DESC"
    )
    fun getSavedCommentSetFlow(): Flow<List<SavedCommentSet>>

    @Query(
        "SELECT id, videoTitle, uploader, videoUrl, thumbnailUrl, '[]' AS commentsJson, " +
            "commentCount, savedAtMillis FROM SavedCommentSet WHERE id = :id"
    )
    suspend fun getSavedCommentSetWithoutComments(id: Int): SavedCommentSet?

    @Query("SELECT substr(commentsJson, :start, :length) FROM SavedCommentSet WHERE id = :id")
    suspend fun getCommentsJsonPart(id: Int, start: Int, length: Int): String?

    /** The whole set. The comments are read in parts, so their size does not matter. */
    @Transaction
    suspend fun getSavedCommentSetById(id: Int): SavedCommentSet? {
        val commentSet = getSavedCommentSetWithoutComments(id) ?: return null
        val json = StringBuilder()
        var start = 1 // substr() counts from 1
        while (true) {
            val part = getCommentsJsonPart(id, start, COMMENTS_PART_LENGTH).orEmpty()
            json.append(part)
            if (part.length < COMMENTS_PART_LENGTH) break
            start += COMMENTS_PART_LENGTH
        }
        return commentSet.copy(commentsJson = json.toString())
    }

    @Query("DELETE FROM SavedCommentSet WHERE id = :id") suspend fun deleteSavedCommentSetById(id: Int)
}
