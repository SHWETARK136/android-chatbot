package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AutoReplyRule
import com.example.model.Bot
import com.example.model.BotMode
import com.example.model.BotTone
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.MessageSource
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class BotRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your chatbots.")

    private fun botsCollection(uid: String) =
        db.collection("users").document(uid).collection("bots")

    private fun messagesCollection(uid: String, botId: String) =
        botsCollection(uid).document(botId).collection("messages")

    private fun sanitizeBotId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "bot_${UUID.randomUUID().toString().take(8)}" }.take(120)
    }

    fun observeBots(): Flow<List<Bot>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bots"
        emitAll(
            botsCollection(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> doc.toSafeBot() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(botId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val safeBotId = sanitizeBotId(botId)
        val path = "users/$uid/bots/$safeBotId/messages"
        emitAll(
            messagesCollection(uid, safeBotId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createBotWithGreeting(bot: Bot): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bots"
        return try {
            val uid = requireUserId()
            val botId = "bot_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val botRef = botsCollection(uid).document(botId)
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val msgRef = messagesCollection(uid, botId).document(msgId)
            docPath = botRef.path

            val safeGreeting = bot.greetingMessage.trim()
                .ifBlank { "Hi! I'm ${bot.name.ifBlank { "your bot" }}. How can I help today?" }
                .take(1000)
            val safeQuickReplies = bot.rules
                .filter { it.enabled }
                .flatMap { it.quickReplies }
                .distinct()
                .take(3)
                .ifEmpty { bot.samplePrompts.take(3) }
                .map { it.take(40) }

            val botPayload = mapOf(
                "userId" to uid,
                "name" to bot.name.trim().ifBlank { "My Chatbot" }.take(80),
                "description" to bot.description.trim().take(300),
                "avatarEmoji" to bot.avatarEmoji.trim().ifBlank { "🤖" }.take(16),
                "colorHex" to normalizeHex(bot.colorHex),
                "greetingMessage" to safeGreeting,
                "fallbackMessage" to bot.fallbackMessage.trim()
                    .ifBlank { "Sorry, I didn't understand that. Try one of the quick buttons!" }
                    .take(1000),
                "systemPrompt" to bot.systemPrompt.trim().take(2500),
                "mode" to BotMode.fromRaw(bot.mode).name,
                "tone" to BotTone.fromRaw(bot.tone).name,
                "active" to bot.active,
                "rules" to bot.rules.take(40).map { it.toFirestoreMap() },
                "samplePrompts" to bot.samplePrompts.map { it.trim() }.filter { it.isNotEmpty() }.take(8),
                "lastMessageText" to safeGreeting.take(500),
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "messageCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val greetingPayload = mapOf(
                "userId" to uid,
                "botId" to botId,
                "sender" to MessageSender.BOT.name,
                "text" to safeGreeting,
                "source" to MessageSource.GREETING.name,
                "quickReplies" to safeQuickReplies,
                "createdAt" to FieldValue.serverTimestamp()
            )

            // Batched write satisfies existsAfter() in firestore.rules atomically
            val batch = db.batch()
            batch.set(botRef, botPayload)
            batch.set(msgRef, greetingPayload)
            batch.commit().await()
            Result.success(botId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBotConfig(bot: Bot): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bots/${bot.id}"
        return try {
            val uid = requireUserId()
            require(bot.id.isNotBlank()) { "Bot ID cannot be blank" }
            val botRef = botsCollection(uid).document(bot.id)
            docPath = botRef.path

            val payload = mapOf(
                "name" to bot.name.trim().ifBlank { "My Chatbot" }.take(80),
                "description" to bot.description.trim().take(300),
                "avatarEmoji" to bot.avatarEmoji.trim().ifBlank { "🤖" }.take(16),
                "colorHex" to normalizeHex(bot.colorHex),
                "greetingMessage" to bot.greetingMessage.trim().ifBlank { "Hi! How can I help?" }.take(1000),
                "fallbackMessage" to bot.fallbackMessage.trim().ifBlank { "Sorry, I didn't catch that." }.take(1000),
                "systemPrompt" to bot.systemPrompt.trim().take(2500),
                "mode" to BotMode.fromRaw(bot.mode).name,
                "tone" to BotTone.fromRaw(bot.tone).name,
                "active" to bot.active,
                "rules" to bot.rules.take(40).map { it.toFirestoreMap() },
                "samplePrompts" to bot.samplePrompts.map { it.trim() }.filter { it.isNotEmpty() }.take(8),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            botRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleBotActive(botId: String, active: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bots/$botId"
        return try {
            val uid = requireUserId()
            val botRef = botsCollection(uid).document(botId)
            docPath = botRef.path
            botRef.update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBotMode(botId: String, mode: BotMode): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bots/$botId"
        return try {
            val uid = requireUserId()
            val botRef = botsCollection(uid).document(botId)
            docPath = botRef.path
            botRef.update(
                mapOf(
                    "mode" to mode.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        botId: String,
        sender: MessageSender,
        text: String,
        source: MessageSource,
        matchedRuleName: String? = null,
        quickReplies: List<String> = emptyList()
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bots/$botId/messages"
        return try {
            val uid = requireUserId()
            val safeText = text.trim().take(4000)
            require(safeText.isNotEmpty()) { "Message cannot be empty" }

            val botRef = botsCollection(uid).document(botId)
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val msgRef = messagesCollection(uid, botId).document(msgId)
            docPath = msgRef.path

            val msgPayload = mapOf<String, Any?>(
                "userId" to uid,
                "botId" to botId,
                "sender" to sender.name,
                "text" to safeText,
                "source" to source.name,
                "matchedRuleName" to matchedRuleName?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                "quickReplies" to quickReplies.map { it.trim() }.filter { it.isNotEmpty() }.take(6),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                botRef,
                mapOf(
                    "lastMessageText" to safeText.take(500),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "messageCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearConversation(bot: Bot): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bots/${bot.id}/messages"
        return try {
            val uid = requireUserId()
            val existingDocs = messagesCollection(uid, bot.id).get().await()
            val botRef = botsCollection(uid).document(bot.id)
            docPath = botRef.path

            val batch = db.batch()
            existingDocs.documents.forEach { batch.delete(it.reference) }

            val safeGreeting = bot.greetingMessage.trim()
                .ifBlank { "Hi! I'm ${bot.name}. Let's start fresh!" }
                .take(1000)
            val greetingId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val greetingRef = messagesCollection(uid, bot.id).document(greetingId)
            batch.set(
                greetingRef,
                mapOf(
                    "userId" to uid,
                    "botId" to bot.id,
                    "sender" to MessageSender.BOT.name,
                    "text" to safeGreeting,
                    "source" to MessageSource.GREETING.name,
                    "quickReplies" to bot.samplePrompts.take(3),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                botRef,
                mapOf(
                    "lastMessageText" to safeGreeting.take(500),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "messageCount" to 1L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBot(botId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bots/$botId"
        return try {
            val uid = requireUserId()
            val botRef = botsCollection(uid).document(botId)
            docPath = botRef.path
            val msgs = messagesCollection(uid, botId).get().await()
            val batch = db.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(botRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun normalizeHex(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.matches(Regex("^#[0-9A-Fa-f]{6}$"))) trimmed.uppercase() else "#00A884"
    }

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toSafeBot(): Bot? {
        val data = data ?: return null
        val rawRules = data["rules"] as? List<*> ?: emptyList<Any>()
        val rules = rawRules.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val keywords = (map["keywords"] as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val quickReplies = (map["quickReplies"] as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            AutoReplyRule(
                id = (map["id"] as? String).orEmpty().ifBlank { UUID.randomUUID().toString().take(8) },
                name = (map["name"] as? String).orEmpty(),
                keywords = keywords,
                matchType = (map["matchType"] as? String) ?: "CONTAINS",
                replyText = (map["replyText"] as? String).orEmpty(),
                quickReplies = quickReplies,
                enabled = (map["enabled"] as? Boolean) ?: true,
                priority = (map["priority"] as? Number)?.toInt() ?: 5
            )
        }
        val samples = (data["samplePrompts"] as? List<*>)
            ?.mapNotNull { it as? String }
            .orEmpty()

        return Bot(
            id = id,
            userId = (data["userId"] as? String).orEmpty(),
            name = (data["name"] as? String).orEmpty(),
            description = (data["description"] as? String).orEmpty(),
            avatarEmoji = (data["avatarEmoji"] as? String).orEmpty().ifBlank { "🤖" },
            colorHex = (data["colorHex"] as? String).orEmpty().ifBlank { "#00A884" },
            greetingMessage = (data["greetingMessage"] as? String).orEmpty(),
            fallbackMessage = (data["fallbackMessage"] as? String).orEmpty(),
            systemPrompt = (data["systemPrompt"] as? String).orEmpty(),
            mode = (data["mode"] as? String) ?: BotMode.HYBRID.name,
            tone = (data["tone"] as? String) ?: BotTone.FRIENDLY.name,
            active = (data["active"] as? Boolean) ?: true,
            rules = rules,
            samplePrompts = samples,
            lastMessageText = (data["lastMessageText"] as? String).orEmpty(),
            lastMessageAt = getTimestamp("lastMessageAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            messageCount = (data["messageCount"] as? Number)?.toLong() ?: 0L,
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }
}
