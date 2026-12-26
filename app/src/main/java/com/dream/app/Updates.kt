package com.dream.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Release offered by the fixed Talegram-Stream repository. */
data class AppRelease(
    val version: String,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String?
)

class UpdateException(val code: String) : Exception(code)

/** Checks https://github.com/syotyojitdevnath-droid/Talegram-Stream and installs its APK. */
object AppUpdates {
    const val INTERVAL_MS = 6 * 60 * 60 * 1000L
    private val repo = "syotyojitdevnath-droid/Talegram-Stream"

    @Volatile
    private var checking = false

    fun newer(remote: String, installed: String): Boolean = compare(remote, installed) > 0

    fun compare(a: String, b: String): Int {
        val pa = parts(a)
        val pb = parts(b)
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val diff = (pa.getOrElse(i) { 0 }) - (pb.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    private fun parts(version: String): List<Int> =
        version.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
            .split('.').map { it.toIntOrNull() ?: 0 }

    fun maybeAutoCheck() {
        if (!Store.autoUpdateCheck || checking) return
        if (System.currentTimeMillis() - Store.lastUpdateCheck < INTERVAL_MS) return
        checking = true
        Thread {
            try {
                val rel = fetchLatest()
                Store.markUpdateChecked()
                if (newer(rel.version, APP_VERSION)) Store.offerUpdate(rel.version, rel.notes, rel.pageUrl, rel.apkUrl ?: "")
                else Store.clearOffer()
            } catch (_: Exception) {
                Store.markUpdateChecked()
            } finally {
                checking = false
            }
        }.start()
    }

    fun fetchLatest(): AppRelease {
        val conn = open("https://api.github.com/repos/$repo/releases/latest", true)
        try {
            val code = conn.responseCode
            if (code == 404) throw UpdateException("not_found")
            if (code !in 200..299) throw UpdateException("server")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val version = json.optString("tag_name").ifBlank { json.optString("name") }.trim()
            if (version.isBlank()) throw UpdateException("no_tag")
            val assets = json.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name").endsWith(".apk", true)) {
                        apk = asset.optString("browser_download_url").ifBlank { null }
                        break
                    }
                }
            }
            val page = json.optString("html_url").ifBlank { "https://github.com/$repo/releases/latest" }
            return AppRelease(
                version.removePrefix("v").removePrefix("V"),
                json.optString("body").trim(),
                page,
                apk
            )
        } finally {
            conn.disconnect()
        }
    }

    fun download(ctx: Context, url: String, onProgress: (Float) -> Unit): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "Talegram-Stream-update.apk")
        val conn = open(url, false)
        try {
            if (conn.responseCode !in 200..299) throw UpdateException("server")
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                FileOutputStream(out).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var read = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        read += n
                        if (total > 0) onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        if (!out.exists() || out.length() < 1024) throw UpdateException("server")
        return out
    }

    fun install(ctx: Context, file: File) {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun open(url: String, api: Boolean): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            setRequestProperty("Accept", if (api) "application/vnd.github+json" else "application/octet-stream")
            setRequestProperty("User-Agent", "TalegramStream")
            connectTimeout = 15000
            readTimeout = if (api) 20000 else 120000
        }
}
