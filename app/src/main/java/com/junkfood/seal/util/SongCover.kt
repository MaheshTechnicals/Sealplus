package com.junkfood.seal.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Pictures that the user has chosen as the cover of a song. */
object SongCover {
    /** Enough for every player, and small enough to be in each song. */
    private const val SIZE = 1000

    /**
     * A square copy of [picture], because the app may not read the original later. The lists show it
     * for the song. Null if it is no picture.
     */
    suspend fun save(context: Context, picture: Uri): String? {
        val request =
            ImageRequest.Builder(context)
                .data(picture)
                .size(SIZE)
                .scale(Scale.FILL)
                .precision(Precision.INEXACT)
                .allowHardware(false)
                .build()
        val image = SingletonImageLoader.get(context).execute(request).image?.toBitmap() ?: return null
        return withContext(Dispatchers.IO) {
            val folder = File(context.filesDir, "covers").apply { mkdirs() }
            val file = File(folder, "${UUID.randomUUID()}.jpg")
            runCatching { file.outputStream().use { image.centerSquare().compress(Bitmap.CompressFormat.JPEG, 92, it) } }
                .map { file.absolutePath }
                .onFailure { file.delete() }
                .getOrNull()
        }
    }
}

internal fun Bitmap.centerSquare(): Bitmap {
    val side = minOf(width, height)
    return Bitmap.createBitmap(this, (width - side) / 2, (height - side) / 2, side, side)
}
