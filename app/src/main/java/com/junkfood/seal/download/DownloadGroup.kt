package com.junkfood.seal.download

import androidx.annotation.StringRes
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import java.util.UUID
import kotlinx.serialization.Serializable

/** Downloads that belong together, for example the videos of a playlist. The lists show them as one. */
@Serializable
data class DownloadGroup(val id: String, val kind: Kind, val title: String = "") {

    // The names are saved in the database.
    @Serializable
    enum class Kind(@StringRes val textId: Int) {
        Playlist(R.string.playlist),
        Batch(R.string.batch),
        Chapters(R.string.chapters),
        Clips(R.string.clips),
    }

    companion object {
        fun create(kind: Kind, title: String? = null) =
            DownloadGroup(id = UUID.randomUUID().toString(), kind = kind, title = title.orEmpty())
    }
}

internal fun DownloadedVideoInfo.withGroup(group: DownloadGroup?): DownloadedVideoInfo =
    if (group == null) this
    else copy(groupId = group.id, groupKind = group.kind.name, groupTitle = group.title)

/** Null for a single file, and for a kind of a later version. */
internal val DownloadedVideoInfo.group: DownloadGroup?
    get() {
        if (groupId.isEmpty()) return null
        val kind = DownloadGroup.Kind.entries.find { it.name == groupKind } ?: return null
        return DownloadGroup(groupId, kind, groupTitle)
    }
