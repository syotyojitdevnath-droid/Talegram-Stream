package com.dream.app

import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

sealed class AuthUi {
    object Starting : AuthUi()
    object NeedCredentials : AuthUi()
    object NeedPhone : AuthUi()
    object NeedCode : AuthUi()
    object NeedPassword : AuthUi()
    object Ready : AuthUi()
    data class Error(val msg: String) : AuthUi()
}

/** Thin wrapper around the official TDLib client. */
object Td {
    lateinit var app: Context
    private var client: Client? = null
    private var creds: Pair<Int, String>? = null
    val auth = MutableStateFlow<AuthUi>(AuthUi.Starting)
    val error = MutableStateFlow("")
    val files = ConcurrentHashMap<Int, TdApi.File>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start(ctx: Context) {
        if (client != null) return
        app = ctx.applicationContext
        Store.bind(app)
        creds = Secure.loadCreds(app)
        try { Client.execute(TdApi.SetLogVerbosityLevel(0)) } catch (_: Throwable) {}
        client = Client.create(Client.ResultHandler { onUpdate(it) }, null, null)
        // keep the temporary stream cache under the user's cap
        scope.launch {
            while (true) {
                delay(60_000)
                if (auth.value == AuthUi.Ready) trimCache(Store.capMb * 1_048_576L)
            }
        }
    }

    private fun onUpdate(o: TdApi.Object) {
        when (o) {
            is TdApi.UpdateAuthorizationState -> handleAuth(o.authorizationState)
            is TdApi.UpdateFile -> files[o.file.id] = o.file
            else -> {}
        }
    }

    private fun handleAuth(s: TdApi.AuthorizationState) {
        when (s) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                val c = creds
                if (c == null) auth.value = AuthUi.NeedCredentials else sendParams(c)
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> auth.value = AuthUi.NeedPhone
            is TdApi.AuthorizationStateWaitCode -> auth.value = AuthUi.NeedCode
            is TdApi.AuthorizationStateWaitPassword -> auth.value = AuthUi.NeedPassword
            is TdApi.AuthorizationStateReady -> auth.value = AuthUi.Ready
            is TdApi.AuthorizationStateLoggingOut, is TdApi.AuthorizationStateClosing -> auth.value = AuthUi.Starting
            is TdApi.AuthorizationStateClosed -> { client = null; auth.value = AuthUi.Starting; start(app) }
            else -> auth.value = AuthUi.Error("Unsupported login step. Please log in once with the official Telegram app and retry.")
        }
    }

    fun saveCredentials(id: Int, hash: String) {
        Secure.saveCreds(app, id, hash)
        creds = id to hash
        sendParams(id to hash)
    }

    private fun sendParams(c: Pair<Int, String>) {
        val p = TdApi.SetTdlibParameters()
        p.useTestDc = false
        p.databaseDirectory = app.filesDir.absolutePath + "/td"
        p.filesDirectory = app.cacheDir.absolutePath + "/tdfiles"
        p.databaseEncryptionKey = Secure.dbKey(app)
        p.useFileDatabase = true
        p.useChatInfoDatabase = true
        p.useMessageDatabase = false
        p.useSecretChats = false
        p.apiId = c.first
        p.apiHash = c.second
        p.systemLanguageCode = "en"
        p.deviceModel = "Android"
        p.systemVersion = ""
        p.applicationVersion = "1.0.3"
        send(p) { reportError(it) }
    }

    private fun reportError(o: TdApi.Object) { if (o is TdApi.Error) error.value = o.message }

    fun send(f: TdApi.Function<*>, cb: (TdApi.Object) -> Unit = {}) {
        client?.send(f, Client.ResultHandler { cb(it) })
    }

    suspend fun <T : TdApi.Object> call(f: TdApi.Function<T>): T =
        kotlinx.coroutines.suspendCancellableCoroutine { c ->
            val cl = client
            if (cl == null) { c.resumeWith(Result.failure(IllegalStateException("Not started"))); return@suspendCancellableCoroutine }
            cl.send(f, Client.ResultHandler { r ->
                if (r is TdApi.Error) c.resumeWith(Result.failure(Exception(r.message)))
                else {
                    @Suppress("UNCHECKED_CAST")
                    c.resumeWith(Result.success(r as T))
                }
            })
        }

    fun <T : TdApi.Object> callBlocking(f: TdApi.Function<T>, timeoutMs: Long = 20_000): T? {
        val cl = client ?: return null
        val latch = CountDownLatch(1)
        var out: TdApi.Object? = null
        cl.send(f, Client.ResultHandler { out = it; latch.countDown() })
        if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) return null
        @Suppress("UNCHECKED_CAST")
        return if (out is TdApi.Error) null else out as T?
    }

    // ---- login steps
    fun submitPhone(phone: String) {
        error.value = ""
        val f = TdApi.SetAuthenticationPhoneNumber()
        f.phoneNumber = phone.trim()
        send(f) { reportError(it) }
    }
    fun submitCode(code: String) { error.value = ""; send(TdApi.CheckAuthenticationCode(code.trim())) { reportError(it) } }
    fun submitPassword(pw: String) { error.value = ""; send(TdApi.CheckAuthenticationPassword(pw)) { reportError(it) } }
    fun logout() { wipeCache(); send(TdApi.LogOut()) }

    // ---- files
    suspend fun download(fileId: Int): String? = try {
        val d = TdApi.DownloadFile()
        d.fileId = fileId; d.priority = 16; d.offset = 0; d.limit = 0; d.synchronous = true
        val f = call(d)
        if (f.local.isDownloadingCompleted) f.local.path else null
    } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    fun prefetch(fileId: Int) {
        val d = TdApi.DownloadFile()
        d.fileId = fileId; d.priority = 1; d.offset = 0; d.limit = 1024 * 1024; d.synchronous = false
        send(d)
    }

    /** Stop and delete the temporary data of one file. */
    fun drop(fileId: Int) {
        val c = TdApi.CancelDownloadFile()
        c.fileId = fileId; c.onlyIfPending = false
        send(c)
        send(TdApi.DeleteFile(fileId))
        files.remove(fileId)
    }

    private fun optimize(size: Long, ttl: Int, count: Int, immunity: Int) {
        val f = TdApi.OptimizeStorage()
        f.size = size; f.ttl = ttl; f.count = count; f.immunityDelay = immunity
        f.fileTypes = arrayOf<TdApi.FileType>()
        f.chatIds = LongArray(0); f.excludeChatIds = LongArray(0)
        f.returnDeletedFileStatistics = false; f.chatLimit = 0
        send(f)
    }

    fun trimCache(capBytes: Long) = optimize(capBytes, -1, -1, 60)
    fun wipeCache() = optimize(0, 0, 0, 0)
}
