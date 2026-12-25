package com.dream.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Thumbs {
    private val cache = LruCache<Int, Bitmap>(160)

    suspend fun load(fileId: Int, maxDim: Int, useCache: Boolean = true): Bitmap? {
        if (useCache) cache.get(fileId)?.let { return it }
        val path = Td.download(fileId) ?: return null
        val bmp = withContext(Dispatchers.IO) { decode(path, maxDim) } ?: return null
        if (useCache) cache.put(fileId, bmp)
        return bmp
    }

    private fun decode(path: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

/** Shows the tiny Telegram preview instantly, then swaps in the real thumbnail. */
@Composable
fun Thumb(
    fileId: Int,
    mini: ByteArray?,
    modifier: Modifier = Modifier,
    maxDim: Int = 400,
    scale: ContentScale = ContentScale.Crop,
    useCache: Boolean = true
) {
    val miniBmp = remember(mini) { mini?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } }
    val bmp by produceState<Bitmap?>(null, fileId) {
        value = if (fileId != 0) Thumbs.load(fileId, maxDim, useCache) else null
    }
    val shown = bmp ?: miniBmp
    Box(modifier.background(Color(0xFF111111))) {
        if (shown != null) {
            Image(shown.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = scale)
        }
    }
}
