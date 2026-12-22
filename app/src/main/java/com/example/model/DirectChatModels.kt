package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DirectMessageKind {
    TEXT,
    AI_ASSISTED,
    BOT_SHARE;

    companion object {
        fun fromRaw(raw: String?): DirectMessageKind =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class AiSupportSender {
    USER,
    AI;

    companion object {
        fun fromRaw(raw: String?): AiSupportSender =
            entries.firstOrNull { it.name == raw } ?: AI
    }
}

enum class AiAssistAction(val label: String) {
    DRAFT("Draft"),
    FRIENDLY("Friendly"),
    PROFESSIONAL("Formal"),
    SHORT("Shorten"),
    TRANSLATE_ES("Spanish"),
    TRANSLATE_HI("Hindi")
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val statusMessage: String = "Available on BotCraft",
    val colorHex: String = "#00A884",
    val online: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val initial: String
        get() = displayName.trim().firstOrNull()?.uppercase() ?: handle.removePrefix("@").firstOrNull()?.uppercase() ?: "U"
}

@Keep
@IgnoreExtraProperties
data class DirectChat(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantHandles: Map<String, String> = emptyMap(),
    val participantColors: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val unreadFor: List<String> = emptyList(),
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherUserId(myUid: String): String =
        participantIds.firstOrNull { it != myUid }.orEmpty()

    fun otherName(myUid: String): String {
        val other = otherUserId(myUid)
        return participantNames[other].orEmpty().ifBlank { "BotCraft User" }
    }

    fun otherHandle(myUid: String): String {
        val other = otherUserId(myUid)
        return participantHandles[other].orEmpty().ifBlank { "@user" }
    }

    fun otherColorHex(myUid: String): String {
        val other = otherUserId(myUid)
        return participantColors[other].orEmpty().ifBlank { "#00A884" }
    }

    fun hasUnread(myUid: String): Boolean = unreadFor.contains(myUid)
}

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val text: String = "",
    val messageKind: String = DirectMessageKind.TEXT.name,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val resolvedKind: DirectMessageKind
        get() = DirectMessageKind.fromRaw(messageKind)
}

@Keep
@IgnoreExtraProperties
data class AiSupportMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = AiSupportSender.AI.name,
    val text: String = "",
    val quickReplies: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val resolvedSender: AiSupportSender
        get() = AiSupportSender.fromRaw(sender)
}

object DirectChatHelper {
    fun canonicalChatId(uidA: String, uidB: String): String =
        listOf(uidA.trim(), uidB.trim()).sorted().joinToString("_")

    fun buildHandle(displayName: String?, email: String?, uid: String): String {
        val baseRaw = email?.substringBefore("@")
            ?.ifBlank { null }
            ?: displayName.orEmpty()
        val sanitized = baseRaw.lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .take(18)
            .ifBlank { "user" }
        val suffix = uid.filter { it.isLetterOrDigit() }.lowercase().take(4).ifBlank { "01" }
        return "@${sanitized}_$suffix".take(36)
    }

    fun pickAvatarColor(uid: String): String {
        val colors = BotPalette.hexSwatches
        val idx = (uid.hashCode() and 0x7FFFFFFF) % colors.size
        return colors[idx]
    }
}
