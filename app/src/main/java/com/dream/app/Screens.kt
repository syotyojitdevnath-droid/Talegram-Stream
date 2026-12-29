package com.dream.app

import androidx.compose.foundation.ExperimentalFoundationApi

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DreamRoot() {
    val auth by Td.auth.collectAsState()
    when (val a = auth) {
        AuthUi.Starting -> Center(APP_NAME)
        AuthUi.NeedCredentials -> CredsScreen()
        AuthUi.NeedPhone -> SingleField(
            "Phone number",
            "+8801XXXXXXXXX",
            "Send code",
            KeyboardType.Phone,
            false,
            subtitle = "Enter the mobile number on your Telegram account. Include the country code.",
            showCredit = true,
            leading = Icons.Filled.Phone
        ) { Td.submitPhone(it) }
        AuthUi.NeedCode -> SingleField(
            "Login code",
            "Code sent by Telegram",
            "Continue",
            KeyboardType.Number,
            false,
            subtitle = "Telegram sent a code to your app or by SMS."
        ) { Td.submitCode(it) }
        AuthUi.NeedPassword -> SingleField(
            "Two-step password",
            "Password",
            "Continue",
            KeyboardType.Password,
            true,
            subtitle = "This account has an extra cloud password."
        ) { Td.submitPassword(it) }
        AuthUi.Ready -> {
            MainShell()
            UpdateOfferDialog()
        }
        is AuthUi.Error -> Center(a.msg)
    }
}

@Composable
fun Center(text: String) {
    val pal = LocalPalette.current
    Box(Modifier.fillMaxSize().background(pal.background), contentAlignment = Alignment.Center) {
        Text(text, color = pal.text, modifier = Modifier.padding(24.dp))
    }
}

@Composable
private fun AuthFrame(
    title: String,
    subtitle: String,
    showCredit: Boolean,
    body: @Composable ColumnScope.() -> Unit
) {
    val pal = LocalPalette.current
    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(pal.background, pal.primary.copy(alpha = 0.12f), pal.background)
                )
            )
            .imePadding()
            .navigationBarsPadding()
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 28.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Mark()
            Spacer(Modifier.height(14.dp))
            Text(APP_NAME, color = pal.text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Column(Modifier.fillMaxWidth().glass().padding(horizontal = 18.dp, vertical = 20.dp)) {
                Text(title, color = pal.text, style = MaterialTheme.typography.headlineSmall)
                Text(subtitle, color = pal.secondary, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
                body()
            }
        }
        if (showCredit) {
            Text(
                CREDIT_SHORT,
                color = pal.secondary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)
            )
        }
    }
}

@Composable
fun CredsScreen() {
    val pal = LocalPalette.current
    var id by remember { mutableStateOf("") }
    var hash by remember { mutableStateOf("") }
    val err by Td.error.collectAsState()
    AuthFrame(
        title = "Telegram API",
        subtitle = "Get api_id and api_hash from my.telegram.org. They stay encrypted on this phone.",
        showCredit = true
    ) {
        RoundField(id, { id = it.filter { c -> c.isDigit() } }, "api_id", KeyboardType.Number, leading = Icons.Filled.Key)
        Spacer(Modifier.height(12.dp))
        RoundField(hash, { hash = it.trim() }, "api_hash", KeyboardType.Ascii, leading = Icons.Filled.Lock)
        Button(
            onClick = { id.toIntOrNull()?.let { Td.saveCredentials(it, hash) } },
            enabled = id.isNotEmpty() && hash.length >= 16,
            modifier = Modifier.padding(top = 16.dp).fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp)
        ) { Text("Continue") }
        if (err.isNotEmpty()) Text(err, color = pal.accent, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun SingleField(
    title: String,
    label: String,
    button: String,
    kb: KeyboardType,
    secret: Boolean,
    subtitle: String = "",
    showCredit: Boolean = false,
    leading: ImageVector? = null,
    onSubmit: (String) -> Unit
) {
    val pal = LocalPalette.current
    var v by remember { mutableStateOf("") }
    val err by Td.error.collectAsState()
    AuthFrame(title = title, subtitle = subtitle, showCredit = showCredit) {
        RoundField(v, { v = it }, label, kb, secret, leading = leading)
        Button(
            onClick = { onSubmit(v) },
            enabled = v.isNotBlank(),
            modifier = Modifier.padding(top = 16.dp).fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp)
        ) { Text(button) }
        if (err.isNotEmpty()) Text(err, color = pal.accent, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun RoundField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    kb: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
    ime: ImeAction = ImeAction.Done,
    onIme: () -> Unit = {},
    leading: ImageVector? = null
) {
    val pal = LocalPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = kb, imeAction = ime),
        keyboardActions = KeyboardActions(onGo = { onIme() }, onSearch = { onIme() }, onDone = { onIme() }),
        leadingIcon = if (leading != null) {
            { Icon(leading, contentDescription = null, tint = pal.icon) }
        } else {
            null
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = pal.search,
            unfocusedContainerColor = pal.search,
            focusedBorderColor = pal.primary,
            unfocusedBorderColor = pal.primary.copy(alpha = 0.35f),
            focusedTextColor = ensureContrast(pal.search, pal.text),
            unfocusedTextColor = ensureContrast(pal.search, pal.text),
            cursorColor = pal.primary,
            focusedLabelColor = pal.secondary,
            unfocusedLabelColor = pal.secondary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun MainShell() {
    val pal = LocalPalette.current
    val reduce = LocalUi.current.reduceMotion
    var tab by remember { mutableIntStateOf(0) }
    var chat by remember { mutableStateOf<ChatInfo?>(null) }
    val snack = remember { SnackbarHostState() }
    val opened = chat
    if (opened != null) {
        ChannelScreen(opened, { chat = null })
        return
    }
    Scaffold(
        containerColor = pal.background,
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = { MainNav(tab) { tab = it } }
    ) { pad ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                if (reduce) EnterTransition.None togetherWith ExitTransition.None
                else fadeIn() togetherWith fadeOut()
            },
            label = "tabs",
            modifier = Modifier.padding(pad)
        ) { page ->
            when (page) {
                0 -> MyChannels({ chat = it }, snack)
                1 -> OpenLink { chat = it }
                else -> SettingsTab()
            }
        }
    }
}

@Composable
fun MainNav(tab: Int, onTab: (Int) -> Unit) {
    val pal = LocalPalette.current
    val colors = NavigationBarItemDefaults.colors(
        selectedIconColor = pal.navSelected,
        selectedTextColor = pal.navSelected,
        indicatorColor = pal.navSelected.copy(alpha = 0.18f),
        unselectedIconColor = pal.icon.copy(alpha = 0.72f),
        unselectedTextColor = pal.icon.copy(alpha = 0.72f)
    )
    NavigationBar(containerColor = pal.surface.copy(alpha = 0.94f)) {
        NavigationBarItem(selected = tab == 0, onClick = { onTab(0) }, icon = { Icon(Icons.Filled.List, null) }, label = { Text("My Channels") }, colors = colors)
        NavigationBarItem(selected = tab == 1, onClick = { onTab(1) }, icon = { Icon(Icons.Filled.Link, null) }, label = { Text("Open Link") }, colors = colors)
        NavigationBarItem(selected = tab == 2, onClick = { onTab(2) }, icon = { Icon(Icons.Filled.Settings, null) }, label = { Text("Settings") }, colors = colors)
    }
}

@Composable
fun OpenLink(onOpen: (ChatInfo) -> Unit) {
    val pal = LocalPalette.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun open(l: String) {
        if (l.isBlank() || busy) return
        scope.launch {
            busy = true
            err = ""
            try {
                val chat = Channels.resolve(l)
                Store.addRecent(l.trim(), chat.title ?: "Channel")
                onOpen(ChatInfo(chat.id, chat.title ?: "Channel"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                err = e.message ?: "Error"
            } finally {
                busy = false
            }
        }
    }
    Box(Modifier.fillMaxSize().background(pal.background), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(APP_NAME, color = pal.text, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(18.dp))
            RoundField(link, { link = it }, "Channel link or @username", ime = ImeAction.Go, onIme = { open(link) }, leading = Icons.Filled.Search)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { open(link) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(26.dp)
            ) { Text(if (busy) "Searching…" else "Search") }
            if (err.isNotEmpty()) Text(err, color = pal.accent, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
fun MyChannels(onOpen: (ChatInfo) -> Unit, snack: SnackbarHostState) {
    val pal = LocalPalette.current
    val ui = LocalUi.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<ChannelRow>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var held by remember { mutableStateOf<ChannelRow?>(null) }
    var info by remember { mutableStateOf<ChannelRow?>(null) }
    val clipboard = LocalClipboardManager.current
    val recent = Store.recent()
    fun load() {
        scope.launch {
            loading = true
            error = ""
            try {
                rows = Channels.loadChannels()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not load channels"
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { load() }
    val hiddenIds = Store.hidden.map { it.first }.toSet()
    val shown = rows.filter { it.id !in hiddenIds }.filter {
        val q = query.trim()
        q.isEmpty() || it.title.contains(q, true) || it.username.contains(q, true)
    }
    Box(Modifier.fillMaxSize().background(pal.background)) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Text("My Channels", color = pal.text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { load() }) { Icon(Icons.Filled.Refresh, "Refresh", tint = pal.icon) }
        }
        RoundField(query, { query = it }, "Filter channels", leading = Icons.Filled.Search)
        Text("Press and hold a channel for options.", color = pal.secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
        Spacer(Modifier.height(10.dp))
        if (loading && rows.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = pal.primary) }
        } else if (ui.grid) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val cols = if (maxWidth < 520.dp) 2 else 3
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    itemsIndexed(shown, key = { _, row -> row.id }) { _, row ->
                        ChannelCard(row, true, { onOpen(ChatInfo(row.id, row.title)) }) { held = row }
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.id }) { row ->
                    ChannelCard(row, false, { onOpen(ChatInfo(row.id, row.title)) }) { held = row }
                }
                if (recent.isNotEmpty()) {
                    item { Text("Recently opened", color = pal.secondary, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) }
                    items(recent, key = { it.first }) { (link, title) ->
                        Row(
                            Modifier.fillMaxWidth().glass().clickable {
                                scope.launch {
                                    try {
                                        val chat = Channels.resolve(link)
                                        onOpen(ChatInfo(chat.id, chat.title ?: title))
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        snack.showSnackbar(e.message ?: "Error")
                                    }
                                }
                            }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(title, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(link, color = pal.secondary, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { Store.removeRecent(link) }) { Text("Remove") }
                        }
                    }
                }
            }
        }
        if (!loading && shown.isEmpty()) {
            Text(error.ifEmpty { "No channels to show" }, color = pal.secondary, modifier = Modifier.padding(top = 24.dp))
        } else if (error.isNotEmpty()) {
            Text(error, color = pal.accent, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
    val picked = held
    val detail = info
    if (picked != null || detail != null) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable {
                held = null
                info = null
            }
        ) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp)
                    .glass()
                    .clickable { }
                    .padding(16.dp)
            ) {
                if (detail != null) {
                    Text("Channel info", color = pal.secondary)
                    Text(detail.title, color = pal.text, style = MaterialTheme.typography.titleMedium)
                    Text(if (detail.username.isNotBlank()) "@${detail.username}" else "Private channel", color = pal.text, modifier = Modifier.padding(top = 6.dp))
                    if (detail.members > 0) Text("${detail.members} members", color = pal.secondary)
                    Text(
                        "Hide only removes it from this list. Telegram membership stays the same.",
                        color = pal.secondary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Button(
                        onClick = {
                            info = null
                            onOpen(ChatInfo(detail.id, detail.title))
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        shape = RoundedCornerShape(24.dp)
                    ) { Text("Open channel") }
                } else if (picked != null) {
                    Text(picked.title, color = pal.text, style = MaterialTheme.typography.titleMedium)
                    Text(
                        (if (picked.username.isNotBlank()) "@${picked.username}" else "Private channel") + if (picked.members > 0) " · ${picked.members}" else "",
                        color = pal.secondary
                    )
                    TextButton(onClick = { held = null; onOpen(ChatInfo(picked.id, picked.title)) }) { Text("Open") }
                    TextButton(onClick = { info = picked; held = null }) { Text("Channel info") }
                    if (picked.username.isNotBlank()) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString("https://t.me/${picked.username}"))
                            held = null
                            scope.launch { snack.showSnackbar("Link copied") }
                        }) { Text("Copy link") }
                    }
                    TextButton(onClick = {
                        val id = picked.id
                        val title = picked.title
                        held = null
                        scope.launch {
                            Store.hide(id, title)
                            if (snack.showSnackbar("Hidden", "Undo") == SnackbarResult.ActionPerformed) Store.unhide(id)
                        }
                    }) { Text("Hide") }
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelCard(row: ChannelRow, grid: Boolean, onOpen: () -> Unit, onLongPress: () -> Unit) {
    val pal = LocalPalette.current
    val scale = LocalUi.current.tagScale
    Column(Modifier.fillMaxWidth().glass().combinedClickable(onClick = onOpen, onLongClick = onLongPress).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(if (grid) 42.dp else 48.dp).clip(CircleShape).background(pal.background), contentAlignment = Alignment.Center) {
                if (row.photoId != 0) Thumb(row.photoId, null, Modifier.fillMaxSize())
                else Text(row.title.take(1), color = pal.primary)
            }
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(row.title, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = (16 * scale).sp)
                val meta = when {
                    row.username.isNotBlank() -> "@${row.username}"
                    else -> "Private channel"
                }
                val extra = if (row.members > 0) " · ${row.members}" else ""
                Text(meta + extra, color = pal.secondary, maxLines = 1, fontSize = (12 * scale).sp)
            }
        }
    }
}

@Composable
fun ChannelScreen(chat: ChatInfo, onBack: () -> Unit) {
    val pal = LocalPalette.current
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var applied by remember { mutableStateOf("") }
    val vf = remember(chat.id, applied) { Feed(chat.id, true, applied) }
    val pf = remember(chat.id, applied) { Feed(chat.id, false, applied) }
    val feed = if (tab == 0) vf else pf
    var open by remember { mutableStateOf<Int?>(null) }
    BackHandler(open == null) { onBack() }
    Box(Modifier.fillMaxSize().background(pal.background)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("Back") }
                Text(chat.title, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            }
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { tab = 0 }) { Text(if (tab == 0) "Video" else "Video", color = if (tab == 0) pal.primary else pal.secondary) }
                TextButton(onClick = { tab = 1 }) { Text("Photo", color = if (tab == 1) pal.primary else pal.secondary) }
            }
            Box(Modifier.padding(horizontal = 12.dp)) {
                RoundField(query, { query = it }, "Search captions", ime = ImeAction.Search, onIme = { applied = query.trim() }, leading = Icons.Filled.Search)
            }
            Spacer(Modifier.height(8.dp))
            MediaGrid(feed) { open = it }
        }
        open?.let { i ->
            if (tab == 0) VideoPager(feed, i) { open = null } else PhotoPager(feed, i) { open = null }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaGrid(feed: Feed, onOpen: (Int) -> Unit) {
    val pal = LocalPalette.current
    val ui = LocalUi.current
    val state = rememberLazyGridState()
    var picked by remember { mutableStateOf<Media?>(null) }
    val cols = when (ui.preview) { 0 -> 4; 2 -> 2; else -> 3 }
    val dim = when (ui.preview) { 0 -> 240; 2 -> 720; else -> 420 }
    LaunchedEffect(feed) { feed.more() }
    LaunchedEffect(feed, state) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { if (it >= feed.items.size - 6) feed.more() }
    }
    Box(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            state = state,
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(feed.items, key = { _, m -> m.msgId }) { i, m ->
                Box(
                    Modifier.aspectRatio(if (ui.crop) 1f else 1.3f)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(onClick = { onOpen(i) }, onLongClick = { picked = m })
                ) {
                    Thumb(
                        m.thumbFileId, m.mini, Modifier.fillMaxSize(),
                        maxDim = dim,
                        scale = if (ui.crop) androidx.compose.ui.layout.ContentScale.Crop else androidx.compose.ui.layout.ContentScale.Fit
                    )
                    if (m.isVideo) {
                        Text(
                            "▶ ${fmtDur(m.duration)} · ${fmtSize(m.fileSize)}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.BottomStart).background(Color(0x99000000)).padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (feed.loading) item(span = { GridItemSpan(maxLineSpan) }) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(8.dp), color = pal.primary)
            }
        }
        if (!feed.loading && feed.items.isEmpty()) {
            Text(feed.error.ifEmpty { "Nothing found" }, color = pal.secondary, modifier = Modifier.align(Alignment.Center))
        }
    }
    if (picked != null) {
        val m = picked!!
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text("Download") },
            text = { Text(m.caption.ifBlank { if (m.isVideo) "Video" else "Photo" }) },
            confirmButton = {
                TextButton(onClick = {
                    Downloads.enqueue(m, m.caption.ifBlank { "Talegram ${m.msgId}" })
                    picked = null
                }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { picked = null }) { Text("Cancel") } }
        )
    }
}

fun fmtDur(s: Int): String = "%d:%02d".format(s / 60, s % 60)
fun fmtSize(b: Long): String = when {
    b >= 1_073_741_824L -> "%.1f GB".format(b / 1_073_741_824.0)
    b >= 1_048_576L -> "%d MB".format(b / 1_048_576L)
    else -> "%d KB".format((b / 1024).coerceAtLeast(0))
}
