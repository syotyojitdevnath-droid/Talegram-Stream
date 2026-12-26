package com.dream.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

data class DownloadRecord(val name: String, val status: String, val detail: String, val at: Long)

/** Local preferences. Nothing here changes Telegram membership. */
object Store {
    private lateinit var sp: SharedPreferences
    private var ready = false

    var themeMode by mutableStateOf("system")
        private set
    var language by mutableStateOf("en")
        private set
    var capMb by mutableIntStateOf(200)
        private set
    var tagScale by mutableFloatStateOf(1f)
        private set
    var previewSize by mutableIntStateOf(1)
        private set
    var previewCrop by mutableStateOf(true)
        private set
    var channelGrid by mutableStateOf(false)
        private set
    var backgroundSecurity by mutableStateOf(false)
        private set
    var autoUpdateCheck by mutableStateOf(true)
        private set
    var lastUpdateCheck by mutableStateOf(0L)
        private set
    var offeredVersion by mutableStateOf("")
        private set
    var offeredNotes by mutableStateOf("")
        private set
    var offeredPage by mutableStateOf("")
        private set
    var offeredApk by mutableStateOf("")
        private set
    var skippedUpdate by mutableStateOf("")
        private set
    var downloadTree by mutableStateOf("")
        private set
    var accountId by mutableStateOf(0L)
        private set
    var hidden by mutableStateOf(listOf<Pair<Long, String>>())
        private set
    var downloads by mutableStateOf(listOf<DownloadRecord>())
        private set
    var recentTick by mutableIntStateOf(0)
        private set
    var colorTick by mutableIntStateOf(0)
        private set

    fun bind(ctx: Context) {
        if (ready) return
        sp = ctx.applicationContext.getSharedPreferences("dream", Context.MODE_PRIVATE)
        themeMode = sp.getString("theme", "system") ?: "system"
        language = sp.getString("lang", "en") ?: "en"
        capMb = sp.getInt("capMb", 200)
        tagScale = sp.getFloat("tagScale", 1f)
        previewSize = sp.getInt("previewSize", 1).coerceIn(0, 2)
        previewCrop = sp.getBoolean("previewCrop", true)
        channelGrid = sp.getBoolean("channelGrid", false)
        backgroundSecurity = sp.getBoolean("bgSec", false)
        autoUpdateCheck = sp.getBoolean("autoUpd", true)
        lastUpdateCheck = sp.getLong("updAt", 0L)
        offeredVersion = sp.getString("updVer", "") ?: ""
        offeredNotes = sp.getString("updNotes", "") ?: ""
        offeredPage = sp.getString("updPage", "") ?: ""
        offeredApk = sp.getString("updApk", "") ?: ""
        skippedUpdate = sp.getString("updSkip", "") ?: ""
        downloadTree = sp.getString("dlTree", "") ?: ""
        accountId = sp.getLong("accountId", 0L)
        hidden = readHidden()
        downloads = readDownloads()
        ready = true
    }

    private fun edit(block: SharedPreferences.Editor.() -> Unit) {
        sp.edit().apply(block).apply()
    }

    fun setTheme(v: String) { themeMode = v; edit { putString("theme", v) } }
    fun updateLanguage(v: String) { language = v; edit { putString("lang", v) } }
    fun setCap(v: Int) { capMb = v; edit { putInt("capMb", v) } }
    fun updateTagScale(v: Float) {
        tagScale = v.coerceIn(0.8f, 1.4f)
        edit { putFloat("tagScale", tagScale) }
    }
    fun updatePreviewSize(v: Int) {
        previewSize = v.coerceIn(0, 2)
        edit { putInt("previewSize", previewSize) }
    }
    fun updatePreviewCrop(v: Boolean) { previewCrop = v; edit { putBoolean("previewCrop", v) } }
    fun updateChannelGrid(v: Boolean) { channelGrid = v; edit { putBoolean("channelGrid", v) } }
    fun updateBackgroundSecurity(v: Boolean) { backgroundSecurity = v; edit { putBoolean("bgSec", v) } }
    fun updateAutoUpdateCheck(v: Boolean) { autoUpdateCheck = v; edit { putBoolean("autoUpd", v) } }
    fun markUpdateChecked() {
        lastUpdateCheck = System.currentTimeMillis()
        edit { putLong("updAt", lastUpdateCheck) }
    }
    fun offerUpdate(version: String, notes: String, page: String, apk: String) {
        offeredVersion = version
        offeredNotes = notes.take(800)
        offeredPage = page
        offeredApk = apk
        edit {
            putString("updVer", offeredVersion)
            putString("updNotes", offeredNotes)
            putString("updPage", offeredPage)
            putString("updApk", offeredApk)
        }
    }
    fun skipUpdate(version: String) {
        skippedUpdate = version
        edit { putString("updSkip", version) }
    }
    fun clearOffer() {
        offeredVersion = ""
        offeredNotes = ""
        offeredPage = ""
        offeredApk = ""
        edit {
            remove("updVer")
            remove("updNotes")
            remove("updPage")
            remove("updApk")
        }
    }
    fun updateDownloadTree(v: String) { downloadTree = v; edit { putString("dlTree", v) } }

    fun updateAccountId(v: Long) {
        val changed = accountId != v
        accountId = v
        edit { putLong("accountId", v) }
        if (changed || hidden.isEmpty()) hidden = readHidden()
    }

    private fun hiddenKey() = "hidden_$accountId"

    private fun readHidden(): List<Pair<Long, String>> =
        (sp.getString(hiddenKey(), "") ?: "").lineSequence().mapNotNull { line ->
            val p = line.split("\t", limit = 2)
            val id = p.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
            id to (p.getOrNull(1)?.ifBlank { "Channel" } ?: "Channel")
        }.toList()

    private fun persistHidden() {
        edit { putString(hiddenKey(), hidden.joinToString("\n") { "${it.first}\t${it.second}" }) }
    }

    fun isHidden(id: Long) = hidden.any { it.first == id }

    fun hide(id: Long, title: String) {
        val clean = title.replace('\t', ' ').replace('\n', ' ').ifBlank { "Channel" }
        hidden = listOf(id to clean) + hidden.filter { it.first != id }
        persistHidden()
    }

    fun unhide(id: Long) {
        hidden = hidden.filter { it.first != id }
        persistHidden()
    }

    fun recent(): List<Pair<String, String>> {
        recentTick
        return (sp.getString("recent", "") ?: "").split("\n").filter { it.contains("\t") }.map {
            val parts = it.split("\t", limit = 2)
            parts[0] to parts[1]
        }
    }

    private fun saveRecent(l: List<Pair<String, String>>) {
        edit { putString("recent", l.joinToString("\n") { "${it.first}\t${it.second}" }) }
        recentTick++
    }

    fun addRecent(link: String, title: String) {
        val clean = title.replace("\n", " ").replace("\t", " ")
        val next = listOf(link to clean) + recent().filter { it.first != link }.take(29)
        saveRecent(next)
    }

    fun removeRecent(link: String) = saveRecent(recent().filter { it.first != link })

    fun pos(id: String): Long = if (!ready) 0L else sp.getLong("pos_$id", 0L)
    fun setPos(id: String, v: Long) { if (ready) edit { putLong("pos_$id", v) } }

    fun color(key: String): Int? {
        colorTick
        if (!ready || !sp.contains("c_$key")) return null
        return sp.getInt("c_$key", 0)
    }

    fun setColor(key: String, argb: Int) {
        edit { putInt("c_$key", argb) }
        colorTick++
    }

    fun clearCustomize() {
        val e = sp.edit()
        listOf(
            "primary", "secondary", "accent", "background", "surface",
            "text", "icon", "button", "nav", "search"
        ).forEach { e.remove("c_$it") }
        e.putFloat("tagScale", 1f)
            .putInt("previewSize", 1)
            .putBoolean("previewCrop", true)
            .putBoolean("channelGrid", false)
            .apply()
        tagScale = 1f
        previewSize = 1
        previewCrop = true
        channelGrid = false
        colorTick++
    }

    private fun readDownloads(): List<DownloadRecord> =
        (sp.getString("dls", "") ?: "").lineSequence().mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 4) null
            else DownloadRecord(p[0], p[1], p[2], p[3].toLongOrNull() ?: 0L)
        }.toList()

    fun addDownload(r: DownloadRecord) {
        val clean = r.copy(
            name = r.name.replace('\t', ' ').replace('\n', ' '),
            detail = r.detail.replace('\t', ' ').replace('\n', ' ').take(180)
        )
        downloads = (listOf(clean) + downloads).take(40)
        edit {
            putString(
                "dls",
                downloads.joinToString("\n") { "${it.name}\t${it.status}\t${it.detail}\t${it.at}" }
            )
        }
    }

    fun clearDownloads() {
        downloads = emptyList()
        edit { remove("dls") }
    }
}

fun parseHexColor(raw: String): Color? {
    val t = raw.trim().removePrefix("#")
    if (t.length != 6 && t.length != 8) return null
    val v = t.toLongOrNull(16) ?: return null
    val argb = if (t.length == 6) (0xFF000000L or v) else v
    return Color(argb.toInt())
}
