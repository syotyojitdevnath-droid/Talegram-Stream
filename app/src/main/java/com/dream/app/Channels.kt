package com.dream.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.TdApi

data class ChatInfo(val id: Long, val title: String)

data class ChannelRow(
    val id: Long,
    val title: String,
    val username: String,
    val members: Int,
    val photoId: Int
)

data class AccountSnapshot(
    val name: String?,
    val username: String?,
    val phone: String?,
    val bio: String?,
    val photoId: Int
)

class Media(
    val msgId: Long,
    val isVideo: Boolean,
    val fileId: Int,
    val fileSize: Long,
    val thumbFileId: Int,
    val mini: ByteArray?,
    val duration: Int,
    val date: Int,
    val caption: String,
    val uniqueId: String,
    val mime: String = "",
    val fileName: String = ""
)

fun TdApi.Message.toMedia(): Media? {
    when (val c = content) {
        is TdApi.MessageVideo -> {
            val v = c.video
            val size = if (v.video.size > 0) v.video.size.toLong() else v.video.expectedSize.toLong()
            return Media(
                id, true, v.video.id, size, v.thumbnail?.file?.id ?: 0, v.minithumbnail?.data,
                v.duration, date, c.caption.text, v.video.remote.uniqueId.ifEmpty { "f${v.video.id}" },
                v.mimeType ?: "", v.fileName ?: ""
            )
        }
        is TdApi.MessagePhoto -> {
            val sizes = c.photo.sizes
            if (sizes.isEmpty()) return null
            val small = sizes.firstOrNull { it.width >= 300 } ?: sizes.last()
            val big = sizes.maxByOrNull { it.width } ?: sizes.last()
            return Media(
                id, false, big.photo.id, big.photo.size.toLong(), small.photo.id, c.photo.minithumbnail?.data,
                0, date, c.caption.text, "f${big.photo.id}", "image/jpeg", ""
            )
        }
        else -> return null
    }
}

object Channels {
    /** Opens a channel from @name, t.me/name or a t.me/+invite link (only if you are already a member). */
    suspend fun resolve(input: String): TdApi.Chat {
        val s = input.trim()
        val invite = Regex("""(?:t\.me|telegram\.me)/(?:\+|joinchat/)([\w-]+)""").find(s)
        if (invite != null) {
            val info = Td.call(TdApi.CheckChatInviteLink("https://t.me/+" + invite.groupValues[1]))
            if (info.chatId == 0L) throw Exception("You are not a member of this channel. Join it in Telegram first.")
            return Td.call(TdApi.GetChat(info.chatId))
        }
        val name = s.substringBefore("?").trimEnd('/').substringAfterLast("/").removePrefix("@")
        if (name.length < 4) throw Exception("Invalid channel link")
        return Td.call(TdApi.SearchPublicChat(name))
    }

    suspend fun account(): AccountSnapshot {
        val me = Td.call(TdApi.GetMe())
        Store.updateAccountId(me.id)
        val name = listOfNotNull(me.firstName, me.lastName)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifBlank { null }
        val username = me.usernames?.activeUsernames?.firstOrNull()?.takeIf { it.isNotBlank() }
        val phone = me.phoneNumber?.takeIf { it.isNotBlank() }
        val bio = runCatching {
            Td.call(TdApi.GetUserFullInfo(me.id)).bio?.text?.takeIf { it.isNotBlank() }
        }.getOrNull()
        return AccountSnapshot(name, username, phone, bio, me.profilePhoto?.small?.id ?: 0)
    }

    /** Channels already on this account. Does not join, leave, or hide anything on Telegram. */
    suspend fun loadChannels(): List<ChannelRow> {
        runCatching { Td.call(TdApi.LoadChats(TdApi.ChatListMain(), 200)) }
        val chats = Td.call(TdApi.GetChats(TdApi.ChatListMain(), 300))
        val out = ArrayList<ChannelRow>()
        for (id in chats.chatIds) {
            val chat = runCatching { Td.call(TdApi.GetChat(id)) }.getOrNull() ?: continue
            val kind = chat.type as? TdApi.ChatTypeSupergroup ?: continue
            val sg = runCatching { Td.call(TdApi.GetSupergroup(kind.supergroupId)) }.getOrNull() ?: continue
            if (!sg.isChannel) continue
            val username = sg.usernames?.activeUsernames?.firstOrNull().orEmpty()
            out += ChannelRow(
                chat.id,
                chat.title ?: "",
                username,
                sg.memberCount,
                chat.photo?.small?.id ?: 0
            )
        }
        return out
    }
}

/** Pages through the videos or photos of one chat, newest first. Grid cells only load thumbnails. */
class Feed(private val chatId: Long, private val video: Boolean, private val query: String) {
    val items = mutableStateListOf<Media>()
    var loading by mutableStateOf(false)
    var done by mutableStateOf(false)
    var error by mutableStateOf("")
    private var next = 0L

    suspend fun more() {
        if (loading || done) return
        loading = true
        try {
            val f = TdApi.SearchChatMessages()
            f.chatId = chatId
            f.query = query
            f.fromMessageId = next
            f.offset = 0
            f.limit = 30
            f.filter = if (video) TdApi.SearchMessagesFilterVideo() else TdApi.SearchMessagesFilterPhoto()
            val r = Td.call(f)
            val page = r.messages.mapNotNull { it.toMedia() }
            val from = r.nextFromMessageId
            withContext(Dispatchers.Main) {
                next = from
                if (r.messages.isEmpty() || next == 0L) done = true
                items.addAll(page)
                loading = false
            }
        } catch (e: CancellationException) {
            loading = false
            throw e
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                error = e.message ?: "Error"
                done = true
                loading = false
            }
        }
    }
}
