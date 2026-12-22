package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AiSupportMessage
import com.example.model.AiSupportSender
import com.example.model.DirectChat
import com.example.model.DirectChatHelper
import com.example.model.DirectMessage
import com.example.model.DirectMessageKind
import com.example.model.PublicProfile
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

class DirectChatRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use messaging.")

    private fun profilesCol() = db.collection("publicProfiles")
    private fun directChatsCol() = db.collection("directChats")
    private fun directMsgsCol(chatId: String) = directChatsCol().document(chatId).collection("messages")
    private fun aiSupportCol(uid: String) = db.collection("users").document(uid).collection("aiSupportMessages")

    suspend fun ensureMyPublicProfile(
        displayName: String,
        email: String,
        statusMessage: String = "Available on BotCraft"
    ): Result<PublicProfile> {
        var docPath = "publicProfiles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = profilesCol().document(uid)
            docPath = ref.path
            val safeName = displayName.trim().ifBlank {
                email.substringBefore("@").ifBlank { "BotCraft User" }
            }.take(60)
            val handle = DirectChatHelper.buildHandle(displayName, email, uid)
            val colorHex = DirectChatHelper.pickAvatarColor(uid)

            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "handle" to handle,
                    "statusMessage" to statusMessage.trim().take(140),
                    "colorHex" to colorHex,
                    "online" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
                Result.success(
                    PublicProfile(
                        id = uid,
                        userId = uid,
                        displayName = safeName,
                        handle = handle,
                        statusMessage = statusMessage,
                        colorHex = colorHex,
                        online = true
                    )
                )
            } else {
                val savedName = existing.getString("displayName").orEmpty().ifBlank { safeName }
                val savedHandle = existing.getString("handle").orEmpty().ifBlank { handle }
                val savedStatus = existing.getString("statusMessage").orEmpty().ifBlank { statusMessage }
                val savedColor = existing.getString("colorHex").orEmpty().ifBlank { colorHex }
                ref.update(
                    mapOf(
                        "online" to true,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(
                    PublicProfile(
                        id = uid,
                        userId = uid,
                        displayName = savedName,
                        handle = savedHandle,
                        statusMessage = savedStatus,
                        colorHex = savedColor,
                        online = true
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMyStatus(displayName: String, statusMessage: String): Result<Unit> {
        var docPath = "publicProfiles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = profilesCol().document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "displayName" to displayName.trim().ifBlank { "BotCraft User" }.take(60),
                    "statusMessage" to statusMessage.trim().take(140),
                    "online" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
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

    fun observePublicProfiles(): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        val path = "publicProfiles"
        emitAll(
            profilesCol()
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PublicProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.userId.isNotBlank() && it.userId != uid }
                        .sortedBy { it.displayName.lowercase() }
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

    fun observeDirectChats(): Flow<List<DirectChat>> = flow {
        val uid = requireUserId()
        val path = "directChats"
        emitAll(
            directChatsCol()
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DirectChat::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { chat ->
                        chat.lastMessageAt?.toDate()?.time ?: chat.updatedAt?.toDate()?.time ?: 0L
                    }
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

    fun observeDirectMessages(chatId: String): Flow<List<DirectMessage>> = flow {
        val uid = requireUserId()
        val path = "directChats/$chatId/messages"
        emitAll(
            directMsgsCol(chatId)
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DirectMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { msg -> msg.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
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

    suspend fun openOrCreateDirectChat(
        myProfile: PublicProfile,
        otherProfile: PublicProfile
    ): Result<String> {
        var docPath = "directChats"
        return try {
            val uid = requireUserId()
            require(otherProfile.userId.isNotBlank() && otherProfile.userId != uid) {
                "Select a different user to chat with."
            }
            val chatId = DirectChatHelper.canonicalChatId(uid, otherProfile.userId)
            val chatRef = directChatsCol().document(chatId)
            docPath = chatRef.path

            val snap = chatRef.get().await()
            if (!snap.exists()) {
                val sortedIds = listOf(uid, otherProfile.userId).sorted()
                val names = mapOf(
                    uid to myProfile.displayName.ifBlank { "Me" }.take(60),
                    otherProfile.userId to otherProfile.displayName.ifBlank { "User" }.take(60)
                )
                val handles = mapOf(
                    uid to myProfile.handle.ifBlank { "@me" }.take(40),
                    otherProfile.userId to otherProfile.handle.ifBlank { "@user" }.take(40)
                )
                val colors = mapOf(
                    uid to myProfile.colorHex.ifBlank { "#00A884" },
                    otherProfile.userId to otherProfile.colorHex.ifBlank { "#2563EB" }
                )

                val chatPayload = mapOf(
                    "participantIds" to sortedIds,
                    "participantNames" to names,
                    "participantHandles" to handles,
                    "participantColors" to colors,
                    "lastMessageText" to "Say hi to ${otherProfile.displayName}!",
                    "lastMessageSenderId" to uid,
                    "unreadFor" to emptyList<String>(),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chatRef.set(chatPayload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendDirectMessage(
        chat: DirectChat,
        myProfile: PublicProfile,
        text: String,
        kind: DirectMessageKind = DirectMessageKind.TEXT
    ): Result<Unit> {
        var docPath = "directChats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val safeText = text.trim().take(4000)
            require(safeText.isNotEmpty()) { "Message cannot be empty." }
            require(chat.participantIds.size == 2 && chat.participantIds.contains(uid)) {
                "You are not a participant in this chat."
            }

            val otherUid = chat.otherUserId(uid)
            val msgId = "dm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val chatRef = directChatsCol().document(chat.id)
            val msgRef = directMsgsCol(chat.id).document(msgId)
            docPath = msgRef.path

            val msgPayload = mapOf(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to myProfile.displayName.ifBlank { "Me" }.take(60),
                "participantIds" to chat.participantIds,
                "text" to safeText,
                "messageKind" to kind.name,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val updatedNames = chat.participantNames.toMutableMap().apply {
                put(uid, myProfile.displayName.ifBlank { "Me" }.take(60))
            }
            val updatedHandles = chat.participantHandles.toMutableMap().apply {
                put(uid, myProfile.handle.ifBlank { "@me" }.take(40))
            }
            val updatedColors = chat.participantColors.toMutableMap().apply {
                put(uid, myProfile.colorHex.ifBlank { "#00A884" })
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessageText" to safeText.take(500),
                    "lastMessageSenderId" to uid,
                    "unreadFor" to listOfNotNull(otherUid.takeIf { it.isNotBlank() }),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "participantNames" to updatedNames,
                    "participantHandles" to updatedHandles,
                    "participantColors" to updatedColors,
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

    suspend fun markChatRead(chat: DirectChat): Result<Unit> {
        var docPath = "directChats/${chat.id}"
        return try {
            val uid = requireUserId()
            if (!chat.hasUnread(uid)) return Result.success(Unit)
            val remaining = chat.unreadFor.filterNot { it == uid }
            directChatsCol().document(chat.id).update(
                mapOf(
                    "unreadFor" to remaining,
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

    suspend fun deleteDirectMessage(chatId: String, messageId: String): Result<Unit> {
        var docPath = "directChats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            directMsgsCol(chatId).document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Dedicated Google AI Support Chat ---

    fun observeAiSupportMessages(): Flow<List<AiSupportMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/aiSupportMessages"
        emitAll(
            aiSupportCol(uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AiSupportMessage::class.java,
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

    suspend fun appendAiSupportMessage(
        sender: AiSupportSender,
        text: String,
        quickReplies: List<String> = emptyList()
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/aiSupportMessages"
        return try {
            val uid = requireUserId()
            val safeText = text.trim().take(6000)
            require(safeText.isNotEmpty()) { "Message cannot be empty" }
            val msgId = "ais_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = aiSupportCol(uid).document(msgId)
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "sender" to sender.name,
                    "text" to safeText,
                    "quickReplies" to quickReplies.map { it.trim() }.filter { it.isNotEmpty() }.take(6),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAiSupportChat(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/aiSupportMessages"
        return try {
            val uid = requireUserId()
            val docs = aiSupportCol(uid).get().await()
            if (docs.isEmpty) return Result.success(Unit)
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
