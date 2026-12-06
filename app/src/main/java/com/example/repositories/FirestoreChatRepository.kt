package com.example.repositories

import com.example.data.DeterministicChatId
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.models.Conversation
import com.example.models.Message
import com.example.models.MessageStatus
import com.example.models.MessageType
import com.example.models.PublicUserSummary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class FirestoreChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : ChatRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeConversations(currentUid: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        if (uid != currentUid) return@flow
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantUids", currentUid)
                .snapshots()
                .map { snapshot ->
                    coroutineScope {
                        snapshot.documents.map { doc ->
                            async {
                                val participants = (doc.get("participantUids") as? List<*>)
                                    ?.filterIsInstance<String>()
                                    .orEmpty()
                                val peerUid = DeterministicChatId.peerUid(participants, currentUid)
                                val peerSummary = if (peerUid.isNotBlank()) {
                                    fetchPeerSummary(peerUid)
                                } else {
                                    PublicUserSummary()
                                }
                                val statusRaw = doc.getString("lastMessageStatus")
                                val lastSender = doc.getString("lastMessageSenderId").orEmpty()
                                val resolvedStatus = enumValues<MessageStatus>()
                                    .firstOrNull { it.name == statusRaw } ?: MessageStatus.SENT
                                val lastTs = doc.getTimestamp(
                                    "lastMessageAt",
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                )?.toDate()?.time
                                    ?: doc.getTimestamp(
                                        "updatedAt",
                                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                    )?.toDate()?.time
                                    ?: 0L
                                val hasUnread = lastSender.isNotBlank() &&
                                    lastSender != currentUid &&
                                    resolvedStatus != MessageStatus.READ

                                Conversation(
                                    chatId = doc.id,
                                    participantUids = participants,
                                    peerProfile = peerSummary,
                                    lastMessageText = doc.getString("lastMessageText").orEmpty(),
                                    lastMessageType = MessageType.TEXT,
                                    lastMessageSenderId = lastSender,
                                    lastMessageTimestampMillis = lastTs,
                                    lastMessageStatus = resolvedStatus,
                                    unreadCount = if (hasUnread) 1 else 0,
                                    updatedAtMillis = lastTs
                                )
                            }
                        }.awaitAll()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeMessages(
        chatId: String,
        currentUid: String,
        pageSize: Int
    ): Flow<List<Message>> = flow {
        val uid = requireUserId()
        if (uid != currentUid || chatId.isBlank()) return@flow
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(pageSize.toLong())
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .map { it.toMessage() }
                        .filterNot { currentUid in it.hiddenForUids }
                        .sortedBy { it.createdAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun loadOlderMessages(
        chatId: String,
        currentUid: String,
        beforeTimestampMillis: Long,
        pageSize: Int
    ): Result<List<Message>> {
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            check(uid == currentUid)
            val snapshot = db.collection("chats").document(chatId).collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .startAfter(com.google.firebase.Timestamp(Date(beforeTimestampMillis)))
                .limit(pageSize.toLong())
                .get()
                .await()

            val items = snapshot.documents
                .map { it.toMessage() }
                .filterNot { currentUid in it.hiddenForUids }
                .sortedBy { it.createdAtMillis }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override suspend fun getOrCreateDirectChat(currentUid: String, peerUid: String): Result<String> {
        val signedUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (signedUid != currentUid) {
            return Result.failure(IllegalStateException("Authenticated UID mismatch."))
        }
        val chatId = DeterministicChatId.create(currentUid, peerUid)
        val path = "chats/$chatId"
        return try {
            val chatRef = db.collection("chats").document(chatId)
            val existing = try {
                chatRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (existing == null || !existing.exists()) {
                val sortedParticipants = listOf(currentUid, peerUid).sorted()
                chatRef.set(
                    mapOf(
                        "participantUids" to sortedParticipants,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun sendTextMessage(
        chatId: String,
        senderId: String,
        recipientId: String,
        text: String
    ): Result<Message> {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= 4000) { "Invalid message text length." }
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            check(uid == senderId) { "Sender mismatch." }
            val resolvedRecipient = recipientId.ifBlank {
                val parts = chatId.split("_")
                parts.firstOrNull { it != senderId }.orEmpty()
            }
            require(resolvedRecipient.isNotBlank() && resolvedRecipient != senderId) {
                "Invalid recipient."
            }

            val participants = listOf(senderId, resolvedRecipient).sorted()
            val chatRef = db.collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document()

            val msgPayload = mapOf(
                "chatId" to chatId,
                "participantUids" to participants,
                "senderId" to senderId,
                "recipientId" to resolvedRecipient,
                "type" to MessageType.TEXT.name,
                "text" to trimmed,
                "status" to MessageStatus.SENT.name,
                "hiddenForUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp()
            )

            val chatUpdate = mapOf(
                "lastMessageText" to trimmed,
                "lastMessageType" to MessageType.TEXT.name,
                "lastMessageSenderId" to senderId,
                "lastMessageStatus" to MessageStatus.SENT.name,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(chatRef, chatUpdate)
            batch.commit().await()

            Result.success(
                Message(
                    id = msgRef.id,
                    chatId = chatId,
                    senderId = senderId,
                    recipientId = resolvedRecipient,
                    type = MessageType.TEXT,
                    text = trimmed,
                    status = MessageStatus.SENT,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun retryFailedMessage(message: Message): Result<Message> =
        sendTextMessage(
            chatId = message.chatId,
            senderId = message.senderId,
            recipientId = message.recipientId,
            text = message.text
        )

    override suspend fun markMessagesDelivered(chatId: String, currentUid: String): Result<Unit> {
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            check(uid == currentUid)
            val recent = db.collection("chats").document(chatId).collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()

            val toUpdate = recent.documents.filter {
                it.getString("recipientId") == currentUid &&
                    it.getString("status") == MessageStatus.SENT.name
            }

            if (toUpdate.isNotEmpty()) {
                val batch = db.batch()
                toUpdate.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "status" to MessageStatus.DELIVERED.name,
                            "deliveredAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                val chatRef = db.collection("chats").document(chatId)
                val chatDoc = chatRef.get().await()
                if (chatDoc.getString("lastMessageSenderId") != currentUid &&
                    chatDoc.getString("lastMessageStatus") == MessageStatus.SENT.name
                ) {
                    batch.update(
                        chatRef,
                        mapOf(
                            "lastMessageStatus" to MessageStatus.DELIVERED.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markMessagesRead(chatId: String, currentUid: String): Result<Unit> {
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            check(uid == currentUid)
            val recent = db.collection("chats").document(chatId).collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()

            val toUpdate = recent.documents.filter {
                it.getString("recipientId") == currentUid &&
                    it.getString("status") != MessageStatus.READ.name
            }
            if (toUpdate.isNotEmpty()) {
                val batch = db.batch()
                toUpdate.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "status" to MessageStatus.READ.name,
                            "readAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                val chatRef = db.collection("chats").document(chatId)
                val chatDoc = chatRef.get().await()
                if (chatDoc.getString("lastMessageSenderId") != currentUid &&
                    chatDoc.getString("lastMessageStatus") != MessageStatus.READ.name
                ) {
                    batch.update(
                        chatRef,
                        mapOf(
                            "lastMessageStatus" to MessageStatus.READ.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun hideMessageForSelf(
        chatId: String,
        messageId: String,
        currentUid: String
    ): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUserId()
            check(uid == currentUid)
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update("hiddenForUids", FieldValue.arrayUnion(currentUid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun fetchPeerSummary(peerUid: String): PublicUserSummary {
        return try {
            val doc = db.collection("users").document(peerUid).get().await()
            PublicUserSummary(
                uid = doc.getString("uid") ?: peerUid,
                username = doc.getString("username").orEmpty(),
                usernameLower = doc.getString("usernameLower").orEmpty(),
                displayName = doc.getString("displayName").orEmpty(),
                photoUrl = doc.getString("photoUrl").orEmpty(),
                online = doc.getBoolean("online") ?: false,
                lastSeenMillis = doc.getTimestamp("lastSeen", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toDate()?.time ?: 0L
            )
        } catch (_: Exception) {
            PublicUserSummary(uid = peerUid)
        }
    }

    private fun DocumentSnapshot.toMessage(): Message {
        val statusRaw = getString("status")
        val hidden = (get("hiddenForUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
        return Message(
            id = id,
            chatId = getString("chatId").orEmpty(),
            senderId = getString("senderId").orEmpty(),
            recipientId = getString("recipientId").orEmpty(),
            type = MessageType.TEXT,
            text = getString("text").orEmpty(),
            status = enumValues<MessageStatus>().firstOrNull { it.name == statusRaw } ?: MessageStatus.SENT,
            createdAtMillis = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: 0L,
            deliveredAtMillis = getTimestamp("deliveredAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time,
            readAtMillis = getTimestamp("readAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time,
            hiddenForUids = hidden
        )
    }
}
