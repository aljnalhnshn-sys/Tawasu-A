package com.example.repositories

import com.example.authentication.FirebaseNotConfiguredException
import com.example.models.Conversation
import com.example.models.Message
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface ChatRepository {
    fun observeConversations(currentUid: String): Flow<List<Conversation>>
    fun observeMessages(chatId: String, currentUid: String, pageSize: Int): Flow<List<Message>>
    suspend fun loadOlderMessages(
        chatId: String,
        currentUid: String,
        beforeTimestampMillis: Long,
        pageSize: Int
    ): Result<List<Message>>

    suspend fun getOrCreateDirectChat(currentUid: String, peerUid: String): Result<String>
    suspend fun sendTextMessage(
        chatId: String,
        senderId: String,
        recipientId: String,
        text: String
    ): Result<Message>

    suspend fun retryFailedMessage(message: Message): Result<Message>
    suspend fun markMessagesDelivered(chatId: String, currentUid: String): Result<Unit>
    suspend fun markMessagesRead(chatId: String, currentUid: String): Result<Unit>
    suspend fun hideMessageForSelf(chatId: String, messageId: String, currentUid: String): Result<Unit>
}

class UnconfiguredChatRepository : ChatRepository {
    override fun observeConversations(currentUid: String): Flow<List<Conversation>> = flowOf(emptyList())

    override fun observeMessages(
        chatId: String,
        currentUid: String,
        pageSize: Int
    ): Flow<List<Message>> = flowOf(emptyList())

    override suspend fun loadOlderMessages(
        chatId: String,
        currentUid: String,
        beforeTimestampMillis: Long,
        pageSize: Int
    ): Result<List<Message>> = Result.failure(FirebaseNotConfiguredException())

    override suspend fun getOrCreateDirectChat(currentUid: String, peerUid: String): Result<String> =
        Result.failure(FirebaseNotConfiguredException())

    override suspend fun sendTextMessage(
        chatId: String,
        senderId: String,
        recipientId: String,
        text: String
    ): Result<Message> = Result.failure(FirebaseNotConfiguredException())

    override suspend fun retryFailedMessage(message: Message): Result<Message> =
        Result.failure(FirebaseNotConfiguredException())

    override suspend fun markMessagesDelivered(chatId: String, currentUid: String): Result<Unit> =
        Result.failure(FirebaseNotConfiguredException())

    override suspend fun markMessagesRead(chatId: String, currentUid: String): Result<Unit> =
        Result.failure(FirebaseNotConfiguredException())

    override suspend fun hideMessageForSelf(
        chatId: String,
        messageId: String,
        currentUid: String
    ): Result<Unit> = Result.failure(FirebaseNotConfiguredException())
}
