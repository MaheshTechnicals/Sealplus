package com.junkfood.seal.ui.page.browser

import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat

/**
 * Lets Android read what [MediaParser] cannot, such as the first piece of a stream. Android does
 * that in a process of its own, so a broken or hostile file cannot harm the app.
 */
internal object MediaReader {
    fun read(source: MediaDataSource): MediaParser.FileDetails? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(source)
            val tracks = List(extractor.trackCount, extractor::getTrackFormat)
            fun kind(format: MediaFormat) = format.getString(MediaFormat.KEY_MIME).orEmpty().substringBefore('/')
            val video = tracks.firstOrNull { kind(it) == "video" }
            val hasSound = tracks.any { kind(it) == "audio" }
            if (video == null && !hasSound) return null
            val isTurned = (video?.number(MediaFormat.KEY_ROTATION) ?: 0) % 180 != 0
            val width = video?.number(MediaFormat.KEY_WIDTH)
            val height = video?.number(MediaFormat.KEY_HEIGHT)
            MediaParser.FileDetails(
                width = if (isTurned) height else width,
                height = if (isTurned) width else height,
                seconds =
                    tracks
                        .mapNotNull { if (it.containsKey(MediaFormat.KEY_DURATION)) it.getLong(MediaFormat.KEY_DURATION) else null }
                        .maxOrNull()
                        ?.takeIf { it > 0 }
                        ?.let { it / 1_000_000.0 },
                hasPicture = video != null,
                hasSound = hasSound,
            )
        } catch (_: Exception) {
            null
        } finally {
            extractor.release()
            source.close()
        }
    }

    private fun MediaFormat.number(key: String): Int? =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrNull()?.takeIf { it > 0 } else null
}

/** The start of a file that is already here. */
internal class BytesSource(private val bytes: ByteArray) : MediaDataSource() {
    override fun getSize(): Long = bytes.size.toLong()

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position < 0 || position >= bytes.size) return -1
        val count = minOf(size, bytes.size - position.toInt())
        bytes.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
        return count
    }

    override fun close() = Unit
}

/**
 * A file on a server, of which only the parts that are needed are loaded, and [budget] bytes at
 * most. [load] returns the part of the file from the first number on, with the second as its
 * greatest length, or null.
 */
internal class RemoteSource(
    private val size: Long,
    private val start: ByteArray,
    private val load: (Long, Int) -> ByteArray?,
    private var budget: Int = 3 * 1024 * 1024,
) : MediaDataSource() {
    private val blocks = HashMap<Long, ByteArray>()

    override fun getSize(): Long = size

    @Synchronized
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position < 0 || position >= this.size) return -1
        if (position + size <= start.size) {
            start.copyInto(buffer, offset, position.toInt(), position.toInt() + size)
            return size
        }
        val number = position / BLOCK
        val block =
            blocks[number]
                ?: (if (budget <= 0) null else load(number * BLOCK, BLOCK))?.also {
                    budget -= BLOCK
                    blocks[number] = it
                }
                ?: return -1
        val from = (position % BLOCK).toInt()
        // Android asks again for what is missing.
        val count = minOf(size, block.size - from)
        if (count <= 0) return -1
        block.copyInto(buffer, offset, from, from + count)
        return count
    }

    override fun close() = blocks.clear()

    private companion object {
        const val BLOCK = 128 * 1024
    }
}
