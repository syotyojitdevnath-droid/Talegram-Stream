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

/**
 * Two independent update checks.
 * 1. GitHub Releases API.
 * 2. ungh.cc, which reads the same releases from another host when GitHub answers 403.
 */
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
        var primary: UpdateException? = null
        try {
            return fetchGithub()
        } catch (e: UpdateException) {
            primary = e
        } catch (_: Exception) {
            primary = UpdateException("server")
        }
        try {
            return fetchBackup()
        } catch (e: UpdateException) {
            if (primary?.code == "not_found" && e.code == "not_found") throw e
            throw UpdateException(if (primary?.code == "forbidden" || e.code == "forbidden") "forbidden" else "server")
        } catch (_: Exception) {
            throw primary ?: UpdateException("server")
        }
    }

    private fun fetchGithub(): AppRelease {
        val conn = open("https://api.github.com/repos/$repo/releases/latest", api = true)
        try {
            val code = conn.responseCode
            if (code == 404) throw UpdateException("not_found")
            if (code == 403 || code == 429) throw UpdateException("forbidden")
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
                        apk = trustedApkUrl(asset.optString("browser_download_url"))
                        break
                    }
                }
            }
            val page = json.optString("html_url").ifBlank { "https://github.com/$repo/releases/latest" }
            return AppRelease(cleanVersion(version), json.optString("body").trim(), page, apk)
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchBackup(): AppRelease {
        val conn = open("https://ungh.cc/repos/$repo/releases/latest", api = true)
        try {
            val code = conn.responseCode
            if (code == 404) throw UpdateException("not_found")
            if (code == 403 || code == 429) throw UpdateException("forbidden")
            if (code !in 200..299) throw UpdateException("server")
            val root = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val json = root.optJSONObject("release") ?: root
            val version = json.optString("tag").ifBlank { json.optString("name") }.trim()
            if (version.isBlank()) throw UpdateException("no_tag")
            val assets = json.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", true)) {
                        apk = githubApkUrl(version, name)
                        break
                    }
                }
            }
            val tag = version.trim().let { if (it.startsWith("v") || it.startsWith("V")) it else "v$it" }
            val page = "https://github.com/$repo/releases/tag/$tag"
            return AppRelease(cleanVersion(version), json.optString("markdown").ifBlank { json.optString("body") }.trim(), page, apk)
        } finally {
            conn.disconnect()
        }
    }


    private fun trustedApkUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val u = try { URL(url) } catch (_: Exception) { return null }
        if (!u.protocol.equals("https", true)) return null
        if (!u.host.equals("github.com", true)) return null
        val path = u.path ?: return null
        val name = path.substringAfterLast('/')
        if (!path.startsWith("/$repo/releases/download/")) return null
        if (path.contains("..") || !name.endsWith(".apk", true)) return null
        if (!name.matches(Regex("[A-Za-z0-9._+-]+"))) return null
        return url
    }

    /** Backup servers may say a version exists. They never choose where the APK is downloaded. */
    private fun githubApkUrl(version: String, assetName: String): String? {
        val tag = version.trim().let { if (it.startsWith("v") || it.startsWith("V")) it else "v$it" }
        val name = assetName.substringAfterLast('/').trim()
        if (!tag.matches(Regex("[A-Za-z0-9._+-]+"))) return null
        return trustedApkUrl("https://github.com/$repo/releases/download/$tag/$name")
    }

    private fun allowed(url: String, api: Boolean): Boolean {
        val u = try { URL(url) } catch (_: Exception) { return false }
        if (!u.protocol.equals("https", true)) return false
        val host = u.host?.lowercase() ?: return false
        if (api) return host == "api.github.com" || host == "ungh.cc"
        if (host == "github.com") return trustedApkUrl(url) != null
        return host in setOf(
            "release-assets.githubusercontent.com",
            "objects.githubusercontent.com",
            "github-releases.githubusercontent.com"
        )
    }

    private fun cleanVersion(version: String) = version.trim().removePrefix("v").removePrefix("V")

    fun download(ctx: Context, url: String, onProgress: (Float) -> Unit): File {
        if (trustedApkUrl(url) == null) throw UpdateException("server")
        try {
            return downloadOnce(ctx, url, "TalegramStream", onProgress)
        } catch (e: UpdateException) {
            throw e
        } catch (_: Exception) {
            return downloadOnce(ctx, url, "Mozilla/5.0 (Linux; Android) TalegramStream", onProgress)
        }
    }

    private fun downloadOnce(ctx: Context, url: String, agent: String, onProgress: (Float) -> Unit): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "Talegram-Stream-update.apk")
        val conn = open(url, api = false, agent = agent)
        try {
            val code = conn.responseCode
            if (code == 403 || code == 429) throw UpdateException("forbidden")
            if (code !in 200..299) throw UpdateException("server")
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

    private fun open(url: String, api: Boolean, agent: String = "TalegramStream"): HttpURLConnection {
        var current = url
        var redirects = 0
        while (true) {
            if (!allowed(current, api)) throw UpdateException("server")
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", agent)
                setRequestProperty("Accept", if (api) "application/vnd.github+json" else "*/*")
                if (api) setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                connectTimeout = 15000
                readTimeout = if (api) 20000 else 120000
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308) && redirects < 5) {
                val next = conn.getHeaderField("Location") ?: throw UpdateException("server")
                conn.disconnect()
                current = URL(URL(current), next).toString()
                redirects++
                continue
            }
            return conn
        }
    }
}
