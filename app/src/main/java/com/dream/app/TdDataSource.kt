package com.dream.app

import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import org.drinkless.tdlib.TdApi
import java.io.IOException

/**
 * Streams a Telegram file straight from TDLib: only the part ExoPlayer asks for is fetched,
 * the whole video is never downloaded.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class TdDataSource(private val fileId: Int, private val fileSize: Long) : BaseDataSource(true) {
    private var uri: Uri? = null
    private var pos = 0L
    private var remaining = C.LENGTH_UNSET.toLong()
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        pos = dataSpec.position
        remaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            fileSize > 0 -> fileSize - pos
            else -> C.LENGTH_UNSET.toLong()
        }
        startDownload(pos)
        opened = true
        transferStarted(dataSpec)
        return remaining
    }

    private fun startDownload(from: Long) {
        val d = TdApi.DownloadFile()
        d.fileId = fileId; d.priority = 32; d.offset = from; d.limit = 0; d.synchronous = false
        Td.send(d) { if (it is TdApi.File) Td.files[it.id] = it }
    }

    private fun available(p: Long): Long {
        val l = Td.files[fileId]?.local ?: return 0
        val start = l.downloadOffset
        val end = start + l.downloadedPrefixSize
        if (p in start until end) return end - p
        if (l.isDownloadingCompleted && fileSize > p) return fileSize - p
        return 0
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val deadline = SystemClock.elapsedRealtime() + 90_000
        var lastRequest = SystemClock.elapsedRealtime()
        while (true) {
            val avail = available(pos)
            if (avail > 0) {
                var n = minOf(length.toLong(), avail, 1L shl 20)
                if (remaining > 0) n = minOf(n, remaining)
                val rf = TdApi.ReadFilePart()
                rf.fileId = fileId; rf.offset = pos; rf.count = n
                val data = Td.callBlocking(rf)?.data
                if (data != null && data.isNotEmpty()) {
                    System.arraycopy(data, 0, buffer, offset, data.size)
                    pos += data.size
                    if (remaining > 0) remaining -= data.size
                    bytesTransferred(data.size)
                    return data.size
                }
            }
            val now = SystemClock.elapsedRealtime()
            if (now > deadline) throw IOException("Stream timeout")
            if (now - lastRequest > 2500) { startDownload(pos); lastRequest = now }
            try { Thread.sleep(40) } catch (e: InterruptedException) { throw IOException("Interrupted") }
        }
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        if (opened) { opened = false; transferEnded() }
        uri = null
    }
}
