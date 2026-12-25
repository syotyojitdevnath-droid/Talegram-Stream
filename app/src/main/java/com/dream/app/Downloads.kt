package com.dream.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.FileInputStream

class DlJob(
    val key: String,
    val title: String,
    val fileId: Int,
    val fileSize: Long,
    val mime: String,
    val video: Boolean
) {
    var progress by mutableFloatStateOf(0f)
    var status by mutableStateOf("queued")
    var detail by mutableStateOf("")
    var handle: Job? = null
}

object Downloads {
    var launchPicker: (() -> Unit)? = null
    val jobs = mutableStateListOf<DlJob>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun enqueue(media: Media, title: String) {
        if (jobs.any { it.fileId == media.fileId && it.status in setOf("queued", "running") }) return
        val mime = media.mime.ifBlank { if (media.isVideo) "video/mp4" else "image/jpeg" }
        val ext = extensionFor(mime, media.fileName)
        val base = sanitize(title).ifBlank { "Talegram_${media.msgId}" }
        val job = DlJob(
            key = "${media.fileId}-${System.currentTimeMillis()}",
            title = "$base.$ext",
            fileId = media.fileId,
            fileSize = media.fileSize,
            mime = mime,
            video = media.isVideo
        )
        jobs.add(0, job)
        start(job)
    }

    fun cancel(job: DlJob) {
        job.handle?.cancel()
        cancelFile(job.fileId)
        if (job.status == "queued" || job.status == "running") {
            job.status = "cancelled"
            job.detail = "Cancelled"
        }
    }

    fun retry(job: DlJob) {
        if (job.status == "running" || job.status == "queued") return
        job.progress = 0f
        job.detail = ""
        job.status = "queued"
        start(job)
    }

    fun locationLabel(ctx: Context): String {
        val tree = Store.downloadTree
        if (tree.isBlank()) {
            return if (Build.VERSION.SDK_INT >= 29) "Movies or Pictures / TalegramStream"
            else "App storage / TalegramStream"
        }
        return try {
            val doc = DocumentFile.fromTreeUri(ctx, Uri.parse(tree))
            when {
                doc == null -> "Folder unavailable — choose it again"
                doc.canWrite() == false -> "Folder unavailable — choose it again"
                else -> doc.name ?: "Selected folder"
            }
        } catch (_: Exception) {
            "Folder unavailable — choose it again"
        }
    }

    private fun start(job: DlJob) {
        job.handle = scope.launch {
            job.status = "running"
            try {
                val path = download(job)
                if (!isActive) return@launch
                val saved = save(Td.app, path, job)
                job.progress = 1f
                job.status = "done"
                job.detail = "Saved"
                Store.addDownload(DownloadRecord(job.title, "done", saved.toString(), System.currentTimeMillis()))
            } catch (e: CancellationException) {
                job.status = "cancelled"
                job.detail = "Cancelled"
                cancelFile(job.fileId)
                Store.addDownload(DownloadRecord(job.title, "cancelled", "", System.currentTimeMillis()))
            } catch (e: Exception) {
                job.status = "failed"
                job.detail = e.message ?: "Download failed"
                Store.addDownload(DownloadRecord(job.title, "failed", job.detail, System.currentTimeMillis()))
            }
        }
    }

    private fun cancelFile(fileId: Int) {
        val c = TdApi.CancelDownloadFile()
        c.fileId = fileId
        c.onlyIfPending = false
        Td.send(c)
    }

    private suspend fun download(job: DlJob): String {
        val req = TdApi.DownloadFile()
        req.fileId = job.fileId
        req.priority = 16
        req.offset = 0
        req.limit = 0
        req.synchronous = false
        Td.send(req)
        val started = System.currentTimeMillis()
        while (currentCoroutineContext().isActive) {
            val file = Td.files[job.fileId]
            val local = file?.local
            val total = when {
                job.fileSize > 0 -> job.fileSize
                (file?.expectedSize?.toLong() ?: 0L) > 0L -> file!!.expectedSize.toLong()
                (file?.size?.toLong() ?: 0L) > 0L -> file!!.size.toLong()
                else -> 0L
            }
            val got = local?.downloadedSize?.toLong() ?: 0L
            if (total > 0) job.progress = (got.toFloat() / total.toFloat()).coerceIn(0f, 0.99f)
            if (local?.isDownloadingCompleted == true && !local.path.isNullOrEmpty()) {
                val out = File(local.path)
                if (!out.exists() || out.length() == 0L) throw Exception("Downloaded file is empty")
                return local.path
            }
            if (System.currentTimeMillis() - started > 30 * 60_000L) throw Exception("Download timed out")
            if (local != null && !local.isDownloadingActive && !local.isDownloadingCompleted) Td.send(req)
            delay(350)
        }
        throw CancellationException()
    }

    private fun save(ctx: Context, path: String, job: DlJob): Uri {
        val tree = Store.downloadTree
        if (tree.isNotBlank()) return saveTree(ctx, path, job, tree)
        return if (Build.VERSION.SDK_INT >= 29) saveMediaStore(ctx, path, job) else saveAppDir(ctx, path, job)
    }

    private fun saveTree(ctx: Context, path: String, job: DlJob, tree: String): Uri {
        val root = DocumentFile.fromTreeUri(ctx, Uri.parse(tree))
            ?: throw Exception("The selected folder is unavailable. Choose it again.")
        if (!root.canWrite()) throw Exception("Cannot write to the selected folder. Choose it again.")
        val name = uniqueChild(root, job.title)
        val doc = root.createFile(job.mime, name) ?: throw Exception("Could not create the file in that folder")
        val written = writeStream(ctx, path, doc.uri)
        if (written <= 0L) throw Exception("Saved file is empty")
        return doc.uri
    }

    private fun saveMediaStore(ctx: Context, path: String, job: DlJob): Uri {
        val collection = if (job.video) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val relative = if (job.video) {
            Environment.DIRECTORY_MOVIES + "/TalegramStream"
        } else {
            Environment.DIRECTORY_PICTURES + "/TalegramStream"
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, job.title)
            put(MediaStore.MediaColumns.MIME_TYPE, job.mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = ctx.contentResolver.insert(collection, values) ?: throw Exception("Could not create a media file")
        try {
            val written = writeStream(ctx, path, uri)
            if (written <= 0L) throw Exception("Saved file is empty")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            ctx.contentResolver.update(uri, values, null, null)
            return uri
        } catch (e: Exception) {
            runCatching { ctx.contentResolver.delete(uri, null, null) }
            throw e
        }
    }

    private fun saveAppDir(ctx: Context, path: String, job: DlJob): Uri {
        val base = ctx.getExternalFilesDir(if (job.video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES)
            ?: throw Exception("No app storage is available")
        val folder = File(base, "TalegramStream").apply { mkdirs() }
        val dest = uniqueFile(folder, job.title)
        val written = FileInputStream(path).use { input -> dest.outputStream().use { input.copyTo(it) } }
        if (written <= 0L) throw Exception("Saved file is empty")
        return Uri.fromFile(dest)
    }

    private fun writeStream(ctx: Context, path: String, uri: Uri): Long {
        val out = ctx.contentResolver.openOutputStream(uri) ?: throw Exception("Could not open the destination")
        out.use { stream ->
            return FileInputStream(path).use { it.copyTo(stream) }
        }
    }

    private fun uniqueChild(root: DocumentFile, name: String): String {
        val names = root.listFiles().mapNotNull { it.name }.toSet()
        if (name !in names) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        var candidate = "$base ($i)$ext"
        while (candidate in names) {
            i++
            candidate = "$base ($i)$ext"
        }
        return candidate
    }

    private fun uniqueFile(folder: File, name: String): File {
        var dest = File(folder, name)
        if (!dest.exists()) return dest
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (dest.exists()) {
            dest = File(folder, "$base ($i)$ext")
            i++
        }
        return dest
    }
}

private fun sanitize(s: String): String =
    s.replace(Regex("""[\\/:*?"<>|]"""), " ").replace('\n', ' ').trim().take(60)

private fun extensionFor(mime: String, fileName: String): String {
    val fromName = fileName.substringAfterLast('.', "")
    if (fromName.length in 1..5 && fromName.all { it.isLetterOrDigit() }) return fromName.lowercase()
    return when (mime.lowercase()) {
        "video/mp4" -> "mp4"
        "video/quicktime" -> "mov"
        "video/webm" -> "webm"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> if (mime.startsWith("video")) "mp4" else "jpg"
    }
}
