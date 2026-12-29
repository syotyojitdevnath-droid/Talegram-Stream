package com.dream.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingPage { Root, Account, Storage, Hidden, Security, Appearance, Customize, Language, Downloads, Updates, About }

@Composable
fun SettingsTab() {
    val reduce = LocalUi.current.reduceMotion
    var page by remember { mutableStateOf(SettingPage.Root) }
    BackHandler(page != SettingPage.Root) { page = SettingPage.Root }
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            if (reduce) fadeIn() togetherWith fadeOut()
            else fadeIn() togetherWith fadeOut()
        },
        label = "settings"
    ) { current ->
        when (current) {
            SettingPage.Root -> SettingsHome { page = it }
            SettingPage.Account -> AccountPage { page = SettingPage.Root }
            SettingPage.Storage -> StoragePage { page = SettingPage.Root }
            SettingPage.Hidden -> HiddenPage { page = SettingPage.Root }
            SettingPage.Security -> SecurityPage { page = SettingPage.Root }
            SettingPage.Appearance -> AppearancePage { page = SettingPage.Root }
            SettingPage.Customize -> CustomizePage { page = SettingPage.Root }
            SettingPage.Language -> LanguagePage { page = SettingPage.Root }
            SettingPage.Downloads -> DownloadsPage { page = SettingPage.Root }
            SettingPage.Updates -> UpdatesPage { page = SettingPage.Root }
            SettingPage.About -> AboutPage { page = SettingPage.Root }
        }
    }
}

@Composable
private fun SettingsHome(onOpen: (SettingPage) -> Unit) {
    val pal = LocalPalette.current
    var confirm by remember { mutableStateOf(false) }
    val groups = listOf(
        "Account" to listOf(SettingLink("Account details", "Name, username, phone", Icons.Filled.Person, SettingPage.Account)),
        "Privacy" to listOf(
            SettingLink("Security", "PIN, biometric, lock", Icons.Filled.Lock, SettingPage.Security),
            SettingLink("Hidden channels", "Hidden only in this app", Icons.Filled.VisibilityOff, SettingPage.Hidden)
        ),
        "Look" to listOf(
            SettingLink("Appearance", "Dark, light, or system", Icons.Filled.Palette, SettingPage.Appearance),
            SettingLink("Customize", "Colors, size, list or grid", Icons.Filled.Tune, SettingPage.Customize),
            SettingLink("Language", "English, Bangla, Hindi, and more", Icons.Filled.Language, SettingPage.Language)
        ),
        "Files" to listOf(
            SettingLink("Storage", "Cache and space limit", Icons.Filled.Storage, SettingPage.Storage),
            SettingLink("Downloads", "Folder and history", Icons.Filled.Download, SettingPage.Downloads)
        ),
        "About" to listOf(SettingLink("App info", "Version, credit, GitHub", Icons.Filled.Info, SettingPage.About)),
        "Updates" to listOf(SettingLink(
            "Updates",
            if (Store.offeredVersion.isNotBlank()) "Version ${Store.offeredVersion} is ready" else "Only Talegram Stream releases",
            Icons.Filled.NewReleases,
            SettingPage.Updates
        ))
    )
    Column(Modifier.fillMaxSize().background(pal.background).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Settings", color = pal.text, style = MaterialTheme.typography.headlineSmall)
        groups.forEach { (title, rows) ->
            Text(title, color = pal.secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp, start = 4.dp))
            rows.forEach { row ->
                SettingRow(row.title, row.hint, row.icon) { onOpen(row.page) }
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Logout, null, tint = pal.accent)
            Spacer(Modifier.width(8.dp))
            Text("Logout", color = pal.accent)
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Log out?") },
            text = { Text("This ends the Telegram session on this phone. Theme and customization stay.") },
            confirmButton = { TextButton(onClick = { confirm = false; Td.logout() }) { Text("Logout") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

private data class SettingLink(val title: String, val hint: String, val icon: ImageVector, val page: SettingPage)

@Composable
private fun SettingRow(title: String, hint: String, icon: ImageVector, onClick: () -> Unit) {
    val pal = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).glass().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(pal.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = pal.primary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = pal.text)
            Text(hint, color = pal.secondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = pal.icon)
    }
}

@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.fillMaxSize().background(pal.background)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            TextButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = pal.primary)
            }
            Text(title, color = pal.text, style = MaterialTheme.typography.titleMedium)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { content() }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass().padding(14.dp), content = content)
}

@Composable
private fun Mark(icon: ImageVector) {
    val pal = LocalPalette.current
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(pal.primary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = pal.primary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, hint: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val pal = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).glass().padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Mark(icon)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = pal.text)
            Text(hint, color = pal.secondary, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = pal.background,
                checkedTrackColor = pal.primary,
                uncheckedThumbColor = pal.secondary,
                uncheckedTrackColor = pal.surface,
                uncheckedBorderColor = pal.icon
            )
        )
    }
}

@Composable
private fun AccountPage(onBack: () -> Unit) {
    var snap by remember { mutableStateOf<AccountSnapshot?>(null) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try { snap = Channels.account() } catch (e: Exception) { error = e.message ?: "Account details are unavailable" }
    }
    SubPage("Account details", onBack) {
        val pal = LocalPalette.current
        if (error.isNotEmpty()) Text(error, color = pal.accent)
        val s = snap
        if (s == null && error.isEmpty()) Text("Loading…", color = pal.secondary)
        if (s != null) {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (s.photoId != 0) Thumb(s.photoId, null, Modifier.size(64.dp).clip(CircleShape))
                    else Mark(Icons.Filled.Person)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(s.name ?: "Account", color = pal.text, style = MaterialTheme.typography.titleMedium)
                        Text(s.username?.let { "@$it" } ?: "No username", color = pal.secondary, fontSize = 12.sp)
                    }
                }
            }
            FactCard(Icons.Filled.Person, "Name", s.name)
            FactCard(Icons.Filled.Info, "Username", s.username?.let { "@$it" })
            FactCard(Icons.Filled.Phone, "Phone", s.phone)
            FactCard(Icons.Filled.Info, "Profile", s.bio)
            if (s.name == null && s.username == null && s.phone == null && s.bio == null) {
                Text("Telegram did not return any profile fields.", color = pal.secondary, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun FactCard(icon: ImageVector, label: String, value: String?) {
    val pal = LocalPalette.current
    if (value.isNullOrBlank()) return
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).glass().padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Mark(icon)
        Column(Modifier.padding(start = 12.dp)) {
            Text(label, color = pal.secondary, fontSize = 12.sp)
            Text(value, color = pal.text)
        }
    }
}

@Composable
private fun StoragePage(onBack: () -> Unit) {
    val pal = LocalPalette.current
    var confirm by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    SubPage("Storage", onBack) {
        Panel {
            Text("Cache cap", color = pal.secondary, fontSize = 12.sp)
            Text("${Store.capMb} MB", color = pal.primary, style = MaterialTheme.typography.headlineSmall)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(100, 200, 500, 1000).forEach { mb ->
                val on = Store.capMb == mb
                Text(
                    "$mb",
                    color = if (on) pal.background else pal.text,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (on) pal.primary else pal.surface)
                        .clickable {
                            Store.setCap(mb)
                            Td.trimCache(mb * 1_048_576L)
                        }
                        .padding(vertical = 10.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Mark(Icons.Filled.Delete)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("Clear cache", color = pal.text)
                    Text("Temporary media only. Login and settings stay.", color = pal.secondary, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { confirm = true }, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) { Text("Clear cache") }
            if (note.isNotEmpty()) Text(note, color = pal.primary, modifier = Modifier.padding(top = 8.dp))
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Clear cache?") },
            text = { Text("Temporary media files will be removed. Your login and settings stay.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    Td.wipeCache()
                    note = "Cache clear requested. Login and settings were kept."
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HiddenPage(onBack: () -> Unit) {
    val pal = LocalPalette.current
    SubPage("Hidden channels", onBack) {
        val list = Store.hidden
        if (list.isEmpty()) {
            Panel {
                Text("No hidden channels", color = pal.text)
                Text("A channel you hide stays joined on Telegram. Only My Channels changes.", color = pal.secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        } else {
            Text("Still joined on Telegram. Hidden only in this app.", color = pal.secondary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp, start = 4.dp))
        }
        list.forEach { (id, title) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Mark(Icons.Filled.VisibilityOff)
                Text(title, color = pal.text, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { Store.unhide(id) }) { Text("Unhide") }
            }
        }
    }
}

@Composable
private fun SecurityPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPalette.current
    var pinOn by remember { mutableStateOf(Locks.pinOn) }
    var bioOn by remember { mutableStateOf(Locks.bioOn) }
    var step by remember { mutableStateOf("none") }
    var first by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }
    var bioNote by remember { mutableStateOf("") }
    SubPage("Security", onBack) {
        SwitchRow(Icons.Filled.Lock, "PIN lock", "Ask for a PIN when the app opens", pinOn) { want ->
            pinError = ""
            if (want) step = "new" else step = "off"
        }
        if (pinOn) {
            TextButton(onClick = { step = "old"; pinError = "" }, modifier = Modifier.padding(start = 8.dp)) { Text("Change PIN") }
        }
        SwitchRow(Icons.Filled.Fingerprint, "Biometric lock", "Fingerprint or face. This does not turn on the PIN.", bioOn) { want ->
            if (!want) {
                Secure.setBiometric(ctx, false)
                Locks.refresh(ctx)
                bioOn = false
                bioNote = ""
            } else {
                val why = biometricBlock(ctx)
                if (why != null) bioNote = why
                else {
                    Secure.setBiometric(ctx, true)
                    Locks.refresh(ctx)
                    bioOn = true
                    bioNote = ""
                }
            }
        }
        if (bioNote.isNotEmpty()) Text(bioNote, color = pal.accent, modifier = Modifier.padding(top = 6.dp, start = 8.dp))
        SwitchRow(
            Icons.Filled.Shield,
            "Background security",
            "Cover the app in the switcher. Screenshots still work while you are using it.",
            Store.backgroundSecurity
        ) { Store.updateBackgroundSecurity(it) }
        if (step != "none") {
            Spacer(Modifier.height(12.dp))
            val title = when (step) {
                "new" -> "Set PIN"
                "confirm" -> "Confirm PIN"
                "old" -> "Current PIN"
                "change" -> "New PIN"
                "change2" -> "Confirm new PIN"
                "off" -> "Enter PIN to turn it off"
                else -> "PIN"
            }
            PinPad(title, pinError, onSubmit = { pin ->
                when (step) {
                    "new" -> { first = pin; step = "confirm"; pinError = "" }
                    "confirm" -> {
                        if (pin != first) pinError = "PINs do not match"
                        else {
                            Secure.setPin(ctx, pin)
                            Locks.refresh(ctx)
                            pinOn = true
                            step = "none"
                            pinError = ""
                        }
                    }
                    "old" -> {
                        if (!Secure.checkPin(ctx, pin)) pinError = "Wrong PIN"
                        else { step = "change"; pinError = "" }
                    }
                    "change" -> { first = pin; step = "change2"; pinError = "" }
                    "change2" -> {
                        if (pin != first) pinError = "PINs do not match"
                        else {
                            Secure.setPin(ctx, pin)
                            step = "none"
                            pinError = ""
                        }
                    }
                    "off" -> {
                        if (!Secure.checkPin(ctx, pin)) pinError = "Wrong PIN"
                        else {
                            Secure.clearPin(ctx)
                            Locks.refresh(ctx)
                            pinOn = false
                            step = "none"
                        }
                    }
                }
            }, onCancel = { step = "none"; pinError = "" })
        }
    }
}

private fun biometricBlock(ctx: android.content.Context): String? {
    return when (BiometricManager.from(ctx).canAuthenticate(BIOMETRIC_WEAK)) {
        BiometricManager.BIOMETRIC_SUCCESS -> null
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No fingerprint or face is enrolled in phone settings."
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "This phone has no biometric hardware."
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Biometric hardware is unavailable right now."
        else -> "Biometric unlock is not available on this phone."
    }
}

@Composable
private fun AppearancePage(onBack: () -> Unit) {
    val pal = LocalPalette.current
    SubPage("Appearance", onBack) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple("dark", "Dark", Color(0xFF12151C)),
                Triple("light", "Light", Color(0xFFF7F3EA)),
                Triple("system", "System", Color(0xFF2C313C))
            ).forEach { (id, label, face) ->
                val on = Store.themeMode == id
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (on) pal.primary else pal.surface)
                        .clickable { Store.setTheme(id) }
                        .padding(if (on) 2.dp else 0.dp)
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(pal.surface)
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(face)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(label, color = if (on) pal.primary else pal.text, fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Panel {
            Text("System follows the phone theme. The choice stays after restart.", color = pal.secondary, fontSize = 12.sp)
        }
    }
}

private data class ColorKey(val key: String, val label: String)

private val paletteSwatches = listOf(
    0xFF0F766E, 0xFF14B8A6, 0xFF7EE0C6, 0xFF064E3B, 0xFF22C55E, 0xFF84CC16, 0xFF166534, 0xFFA3E635,
    0xFFE7C36A, 0xFFF59E0B, 0xFFF97316, 0xFFEF4444, 0xFFE11D48, 0xFFEC4899, 0xFFFB7185, 0xFF9F1239,
    0xFFA855F7, 0xFF7C3AED, 0xFF6366F1, 0xFF3B82F6, 0xFF1D4ED8, 0xFF0EA5E9, 0xFF06B6D4, 0xFF155E75,
    0xFFF4F1EA, 0xFFE7E2D6, 0xFFCBD5E1, 0xFF94A3B8, 0xFF64748B, 0xFF334155, 0xFF1C1915, 0xFF12151C,
    0xFFFFFFFF, 0xFF0B0D12, 0xFFB45309, 0xFF4C1D95, 0xFFBE123C, 0xFF0F172A, 0xFFFEF3C7, 0xFFD1FAE5
)

private val colorKeys = listOf(
    ColorKey("primary", "Primary"),
    ColorKey("secondary", "Secondary"),
    ColorKey("accent", "Accent"),
    ColorKey("background", "Background"),
    ColorKey("surface", "Surface"),
    ColorKey("text", "Text"),
    ColorKey("icon", "Icon"),
    ColorKey("button", "Button"),
    ColorKey("nav", "Selected navigation"),
    ColorKey("search", "Search bar")
)

@Composable
private fun CustomizePage(onBack: () -> Unit) {
    val pal = LocalPalette.current
    val ui = LocalUi.current
    SubPage("Customize", onBack) {
        Panel {
            Text("Text is adjusted if a colour would be too hard to read.", color = pal.secondary, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Text("Tag size", color = pal.text)
            Slider(value = ui.tagScale, onValueChange = { Store.updateTagScale(it) }, valueRange = 0.85f..1.35f)
            Text("Channel label", color = pal.secondary, fontSize = (13 * ui.tagScale).sp)
        }
        Panel {
            Text("Media preview size", color = pal.text)
            Slider(
                value = ui.preview.toFloat(),
                onValueChange = { Store.updatePreviewSize(it.toInt()) },
                valueRange = 0f..2f,
                steps = 1
            )
            Text(when (ui.preview) { 0 -> "Small"; 2 -> "Large"; else -> "Medium" }, color = pal.secondary)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Crop thumbnails", color = pal.text)
                    Text("Fill the preview instead of showing the full picture", color = pal.secondary, fontSize = 12.sp)
                }
                Switch(
                    checked = ui.crop,
                    onCheckedChange = { Store.updatePreviewCrop(it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = pal.background, checkedTrackColor = pal.primary, uncheckedThumbColor = pal.secondary, uncheckedTrackColor = pal.surface, uncheckedBorderColor = pal.icon)
                )
            }
        }
        Panel {
            Text("Channel layout", color = pal.text)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "List", true to "Grid").forEach { (grid, label) ->
                    val on = ui.grid == grid
                    Text(
                        label,
                        color = if (on) pal.background else pal.text,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (on) pal.primary else pal.surface)
                            .clickable { Store.updateChannelGrid(grid) }
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }
        }
        colorKeys.forEach { item ->
            ColorRow(item)
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { Store.clearCustomize() }, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) { Text("Reset to default") }
    }
}

private data class AppLanguage(val id: String, val native: String, val note: String)

private val appLanguages = listOf(
    AppLanguage("en", "English", "English"),
    AppLanguage("bn", "বাংলা", "Bangla"),
    AppLanguage("hi", "हिन्दी", "Hindi"),
    AppLanguage("en-GB", "English (UK)", "United Kingdom"),
    AppLanguage("pt", "Português", "Portuguese"),
    AppLanguage("es", "Español", "Spanish")
)

@Composable
private fun LanguagePage(onBack: () -> Unit) {
    val pal = LocalPalette.current
    SubPage("Language", onBack) {
        appLanguages.forEach { item ->
            val on = Store.language == item.id
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .glass(if (on) RoundedCornerShape(22.dp) else RoundedCornerShape(22.dp))
                    .clickable { Store.updateLanguage(item.id) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.native, color = pal.text)
                    Text(item.note, color = pal.secondary, fontSize = 12.sp)
                }
                Box(
                    Modifier.size(12.dp).clip(CircleShape).background(if (on) pal.primary else Color.Transparent)
                )
            }
        }
    }
}

@Composable
private fun ColorRow(item: ColorKey) {
    val pal = LocalPalette.current
    val current = when (item.key) {
        "primary" -> pal.primary
        "secondary" -> pal.secondary
        "accent" -> pal.accent
        "background" -> pal.background
        "surface" -> pal.surface
        "text" -> pal.text
        "icon" -> pal.icon
        "button" -> pal.button
        "nav" -> pal.navSelected
        "search" -> pal.search
        else -> pal.primary
    }
    var hex by remember(item.key, current) { mutableStateOf("#%06X".format(0xFFFFFF and current.toArgb())) }
    var bad by remember(item.key) { mutableStateOf(false) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(current))
            Spacer(Modifier.width(8.dp))
            Text(item.label, color = pal.text, modifier = Modifier.weight(1f))
        }
        RoundField(hex, { hex = it; bad = false }, "Hex")
        Text("Pick a swatch, or type your own colour like #7EE0C6", color = pal.secondary, style = MaterialTheme.typography.bodySmall)
        Column(Modifier.padding(top = 6.dp)) {
            paletteSwatches.chunked(8).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 3.dp)) {
                    row.forEach { argb ->
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(argb))
                                .clickable {
                                    hex = "#%06X".format((argb and 0xFFFFFF).toInt())
                                    bad = false
                                    Store.setColor(item.key, argb.toInt())
                                }
                        )
                    }
                }
            }
        }
        TextButton(onClick = {
            val c = parseHexColor(hex)
            if (c == null) bad = true
            else {
                bad = false
                Store.setColor(item.key, c.toArgb())
            }
        }) { Text("Apply") }
        if (bad) Text("Use a colour like #7EE0C6", color = pal.accent, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun DownloadsPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPalette.current
    SubPage("Downloads", onBack) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Mark(Icons.Filled.Folder)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("Folder", color = pal.secondary, fontSize = 12.sp)
                    Text(Downloads.locationLabel(ctx), color = pal.text)
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { Downloads.launchPicker?.invoke() }, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) { Text("Change folder") }
            Text(
                "If no folder is chosen, videos and photos use Movies or Pictures on Android 10+, or private app storage on older phones.",
                color = pal.secondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Text("In progress", color = pal.secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp, start = 4.dp))
        if (Downloads.jobs.isEmpty()) Text("No active downloads", color = pal.secondary, modifier = Modifier.padding(start = 4.dp))
        Downloads.jobs.forEach { job ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).glass().padding(12.dp)) {
                Text(job.title, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(job.status + if (job.detail.isNotBlank()) " · ${job.detail}" else "", color = pal.secondary, style = MaterialTheme.typography.bodySmall)
                if (job.status == "running" || job.status == "queued") {
                    LinearProgressIndicator(
                        progress = job.progress.coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        color = pal.primary
                    )
                    TextButton(onClick = { Downloads.cancel(job) }) { Text("Cancel") }
                }
                if (job.status == "failed" || job.status == "cancelled") {
                    TextButton(onClick = { Downloads.retry(job) }) { Text("Retry") }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("History", color = pal.secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp, start = 4.dp))
        if (Store.downloads.isEmpty()) Text("No finished downloads yet", color = pal.secondary, modifier = Modifier.padding(start = 4.dp))
        Store.downloads.forEach { rec ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Mark(Icons.Filled.History)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(rec.name, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(rec.status, color = pal.secondary, fontSize = 12.sp)
                }
            }
        }
        if (Store.downloads.isNotEmpty()) {
            TextButton(onClick = { Store.clearDownloads() }) { Text("Clear history") }
        }
    }
}

private fun updateError(e: Exception): String = when ((e as? UpdateException)?.code) {
    "not_found" -> "No Talegram Stream release has been published yet."
    "no_tag" -> "The latest release has no version tag."
    "forbidden" -> "Both update servers refused the check. Try again in a moment."
    "server" -> "Both update servers failed. Try again in a moment."
    else -> "Could not check for updates."
}

@Composable
fun UpdateOfferDialog() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = Store.offeredVersion
    val show = version.isNotBlank() && version != Store.skippedUpdate && AppUpdates.newer(version, APP_VERSION)
    var progress by remember { mutableFloatStateOf(-1f) }
    var failed by remember { mutableStateOf("") }
    if (!show) return
    AlertDialog(
        onDismissRequest = { Store.skipUpdate(version) },
        title = { Text("Update available") },
        text = {
            Column {
                Text("v$APP_VERSION → v$version")
                if (Store.offeredNotes.isNotBlank()) {
                    Text(Store.offeredNotes, modifier = Modifier.padding(top = 8.dp))
                }
                if (progress >= 0f) {
                    LinearProgressIndicator(progress = progress.coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                }
                if (failed.isNotEmpty()) Text(failed, modifier = Modifier.padding(top = 8.dp))
            }
        },
        dismissButton = {
            TextButton(onClick = { Store.skipUpdate(version) }, enabled = progress < 0f) { Text("Later") }
        },
        confirmButton = {
            TextButton(
                enabled = progress < 0f,
                onClick = {
                    val apk = Store.offeredApk
                    val page = Store.offeredPage.ifBlank { UPDATE_REPO_URL }
                    if (apk.isBlank()) {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)))
                        Store.skipUpdate(version)
                    } else {
                        failed = ""
                        progress = 0f
                        scope.launch {
                            try {
                                val file = withContext(Dispatchers.IO) { AppUpdates.download(ctx, apk) { progress = it } }
                                progress = -1f
                                AppUpdates.install(ctx, file)
                                Store.skipUpdate(version)
                            } catch (_: Exception) {
                                progress = -1f
                                failed = "Could not download the update."
                            }
                        }
                    }
                }
            ) { Text(if (Store.offeredApk.isBlank()) "View" else "Install") }
        }
    )
}

@Composable
private fun UpdatesPage(onBack: () -> Unit) {
    val pal = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(-1f) }
    fun check() {
        if (checking) return
        checking = true
        note = ""
        scope.launch {
            try {
                val rel = withContext(Dispatchers.IO) { AppUpdates.fetchLatest() }
                Store.markUpdateChecked()
                if (AppUpdates.newer(rel.version, APP_VERSION)) {
                    Store.offerUpdate(rel.version, rel.notes, rel.pageUrl, rel.apkUrl ?: "")
                    note = ""
                } else {
                    Store.clearOffer()
                    note = "You're up to date."
                }
            } catch (e: Exception) {
                note = updateError(e)
            }
            checking = false
        }
    }
    fun install() {
        val apk = Store.offeredApk
        val page = Store.offeredPage.ifBlank { UPDATE_REPO_URL }
        if (apk.isBlank()) {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)))
            return
        }
        progress = 0f
        note = ""
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { AppUpdates.download(ctx, apk) { progress = it } }
                progress = -1f
                AppUpdates.install(ctx, file)
            } catch (_: Exception) {
                progress = -1f
                note = "Could not download the update."
            }
        }
    }
    SubPage("Updates", onBack) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Current version", color = pal.text, modifier = Modifier.weight(1f))
                Text(
                    "v$APP_VERSION",
                    color = pal.primary,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, pal.primary.copy(alpha = 0.4f), RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Text("Update source", color = pal.secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp))
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, pal.text.copy(alpha = 0.14f), RoundedCornerShape(16.dp)).clickable {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE_REPO_URL)))
                }.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.NewReleases, contentDescription = null, tint = pal.primary, modifier = Modifier.size(18.dp))
                Text(UPDATE_REPO, color = pal.text, modifier = Modifier.padding(start = 8.dp))
            }
            Text(
                "Checks this repository first. If GitHub answers 403, a second server is used. The source cannot be changed.",
                color = pal.secondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        SwitchRow(
            Icons.Filled.Refresh,
            "Automatic check",
            "Look for a new Talegram Stream release while the app is open",
            Store.autoUpdateCheck
        ) { Store.updateAutoUpdateCheck(it) }
        Button(
            onClick = { check() },
            enabled = !checking && progress < 0f,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text(if (checking) "Checking…" else "Check for updates") }
        if (note.isNotEmpty()) Text(note, color = if (note == "You're up to date.") pal.primary else pal.accent, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
        val offer = Store.offeredVersion
        if (offer.isNotBlank() && AppUpdates.newer(offer, APP_VERSION)) {
            Panel {
                Text("Version $offer is ready", color = pal.text)
                if (Store.offeredNotes.isNotBlank()) Text(Store.offeredNotes, color = pal.secondary, modifier = Modifier.padding(top = 6.dp))
                if (progress >= 0f) {
                    LinearProgressIndicator(progress = progress.coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth().padding(top = 10.dp), color = pal.primary)
                }
                Button(onClick = { install() }, enabled = progress < 0f, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Text(if (Store.offeredApk.isBlank()) "View on GitHub" else "Install")
                }
            }
        }
        if (Store.lastUpdateCheck > 0L) {
            Text(
                "Last checked " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(Store.lastUpdateCheck)),
                color = pal.secondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp)
            )
        }
    }
}

@Composable
private fun AboutPage(onBack: () -> Unit) {
    val pal = LocalPalette.current
    SubPage("App info", onBack) {
        val ctx = LocalContext.current
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Mark(Icons.Filled.Info)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(APP_NAME, color = pal.text, style = MaterialTheme.typography.titleMedium)
                    Text("Version $APP_VERSION", color = pal.primary)
                }
            }
        }
        Panel {
            Text(CREDIT_LONG, color = pal.text)
            Text(HELP_LINE, color = pal.secondary, modifier = Modifier.padding(top = 6.dp))
            Row(
                Modifier.padding(top = 8.dp).clickable {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)))
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = pal.primary, modifier = Modifier.size(16.dp))
                Text(GITHUB_LABEL, color = pal.primary, modifier = Modifier.padding(start = 6.dp))
            }
        }
        Text(
            "The launcher icon is an original mark made for this build.",
            color = pal.secondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
        )
    }
}
