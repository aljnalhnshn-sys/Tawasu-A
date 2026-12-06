package com.example

import com.example.data.DeterministicChatId
import com.example.data.UsernameValidator
import com.example.models.BlockRecord
import com.example.models.Conversation
import com.example.models.Message
import com.example.models.MessageStatus
import com.example.models.MessageType
import com.example.models.PublicUserSummary
import com.example.models.UserProfile
import com.example.models.UsernameValidationError
import com.example.models.UsernameValidationResult
import com.example.repositories.ChatRepository
import com.example.repositories.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TawasolDomainAndMessagingTest {

    @Test
    fun `username validator enforces 3-20 alphanumeric or underscore and normalizes case`() {
        assertTrue(UsernameValidator.validate("   ") is UsernameValidationResult.Invalid)
        val tooShort = UsernameValidator.validate("ab") as UsernameValidationResult.Invalid
        assertEquals(UsernameValidationError.INVALID_LENGTH, tooShort.error)

        val tooLong = UsernameValidator.validate("a".repeat(21)) as UsernameValidationResult.Invalid
        assertEquals(UsernameValidationError.INVALID_LENGTH, tooLong.error)

        val arabicChars = UsernameValidator.validate("سارة_12") as UsernameValidationResult.Invalid
        assertEquals(UsernameValidationError.INVALID_CHARACTERS, arabicChars.error)

        val symbolChars = UsernameValidator.validate("sara.ahmed") as UsernameValidationResult.Invalid
        assertEquals(UsernameValidationError.INVALID_CHARACTERS, symbolChars.error)

        val valid = UsernameValidator.validate("  Sara_2026 ") as UsernameValidationResult.Valid
        assertEquals("Sara_2026", valid.raw)
        assertEquals("sara_2026", valid.normalizedLower)
    }

    @Test
    fun `deterministic chat id prevents duplicate chats and rejects self chat`() {
        val chatAB = DeterministicChatId.create("uid_alice", "uid_bob")
        val chatBA = DeterministicChatId.create("uid_bob", "uid_alice")
        assertEquals(chatAB, chatBA)
        assertEquals("uid_alice_uid_bob", chatAB)

        var threwOnSelf = false
        try {
            DeterministicChatId.create("uid_alice", "uid_alice")
        } catch (_: IllegalArgumentException) {
            threwOnSelf = true
        }
        assertTrue(threwOnSelf)
    }

    @Test
    fun `profile creation prevents duplicate case-insensitive usernames and email search`() = runTest {
        val backend = TestInMemoryBackend()

        val aliceRes = backend.completeProfileSetup(
            uid = "uid_alice",
            displayName = "Alice",
            username = "Alice_01",
            photoUrl = "",
            email = "alice@secret.test"
        )
        assertTrue(aliceRes.isSuccess)

        val bobTaken = backend.isUsernameAvailable("alice_01", excludeUid = "uid_bob").getOrThrow()
        assertFalse(bobTaken)

        val bobDuplicate = backend.completeProfileSetup(
            uid = "uid_bob",
            displayName = "Bob",
            username = "ALICE_01",
            photoUrl = "",
            email = "bob@secret.test"
        )
        assertTrue(bobDuplicate.isFailure)

        val bobValid = backend.completeProfileSetup(
            uid = "uid_bob",
            displayName = "Bob",
            username = "bob_dev",
            photoUrl = "",
            email = "bob@secret.test"
        )
        assertTrue(bobValid.isSuccess)

        // Searching by email must NOT match Bob
        val emailSearch = backend.searchUsersByUsername("bob@secret.test", "uid_alice", emptySet()).getOrThrow()
        assertTrue(emailSearch.isEmpty())

        // Searching by username prefix matches Bob without exposing email
        val userSearch = backend.searchUsersByUsername("bob", "uid_alice", emptySet()).getOrThrow()
        assertEquals(1, userSearch.size)
        assertEquals("bob_dev", userSearch.first().username)
    }

    @Test
    fun `direct chat prevents duplicates, respects blocks, and tracks read receipts and deletion`() = runTest {
        val backend = TestInMemoryBackend()
        backend.completeProfileSetup("uid_alice", "Alice", "alice_1", "", "a@test")
        backend.completeProfileSetup("uid_bob", "Bob", "bob_1", "", "b@test")

        val chatId1 = backend.getOrCreateDirectChat("uid_alice", "uid_bob").getOrThrow()
        val chatId2 = backend.getOrCreateDirectChat("uid_bob", "uid_alice").getOrThrow()
        assertEquals(chatId1, chatId2)

        // Send message
        val sentMsg = backend.sendTextMessage(chatId1, "uid_alice", "uid_bob", "مرحبا بوب").getOrThrow()
        assertEquals(MessageStatus.SENT, sentMsg.status)

        // Mark delivered and read by recipient
        backend.markMessagesDelivered(chatId1, "uid_bob").getOrThrow()
        backend.markMessagesRead(chatId1, "uid_bob").getOrThrow()
        val afterRead = backend.observeMessages(chatId1, "uid_alice", 30).first()
        assertEquals(MessageStatus.READ, afterRead.first().status)

        // Hide message for Alice only
        backend.hideMessageForSelf(chatId1, sentMsg.id, "uid_alice").getOrThrow()
        val aliceView = backend.observeMessages(chatId1, "uid_alice", 30).first()
        val bobView = backend.observeMessages(chatId1, "uid_bob", 30).first()
        assertTrue(aliceView.isEmpty())
        assertEquals(1, bobView.size)

        // Block Bob -> search excludes Bob & chat creation fails
        backend.blockUser("uid_alice", PublicUserSummary(uid = "uid_bob", username = "bob_1")).getOrThrow()
        val blockedSearch = backend.searchUsersByUsername("bob_1", "uid_alice", setOf("uid_bob")).getOrThrow()
        assertTrue(blockedSearch.isEmpty())
        assertTrue(backend.getOrCreateDirectChat("uid_alice", "uid_bob").isFailure)
    }
}

private class TestInMemoryBackend : UserRepository, ChatRepository {
    private val users = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    private val usernames = mutableMapOf<String, String>()
    private val blocks = MutableStateFlow<Map<String, List<BlockRecord>>>(emptyMap())
    private val chats = MutableStateFlow<Map<String, Conversation>>(emptyMap())
    private val messages = MutableStateFlow<Map<String, List<Message>>>(emptyMap())

    override fun observeUserProfile(uid: String): Flow<UserProfile?> =
        users.map { it[uid] }

    override fun observeDirectoryUsers(currentUid: String, blockedUids: Set<String>): Flow<List<PublicUserSummary>> =
        users.map { map ->
            map.values.filter { it.uid != currentUid && it.uid !in blockedUids }
                .map { it.toSummary() }
        }

    override fun observeBlockedUsers(currentUid: String): Flow<List<BlockRecord>> =
        blocks.map { it[currentUid].orEmpty() }

    override suspend fun isUsernameAvailable(username: String, excludeUid: String?): Result<Boolean> {
        val lower = UsernameValidator.normalize(username)
        val owner = usernames[lower]
        return Result.success(owner == null || owner == excludeUid)
    }

    override suspend fun completeProfileSetup(
        uid: String,
        displayName: String,
        username: String,
        photoUrl: String,
        email: String
    ): Result<UserProfile> {
        val valid = UsernameValidator.validate(username) as? UsernameValidationResult.Valid
            ?: return Result.failure(IllegalArgumentException("Invalid username"))
        val existingOwner = usernames[valid.normalizedLower]
        if (existingOwner != null && existingOwner != uid) {
            return Result.failure(IllegalStateException("Username already taken"))
        }
        usernames[valid.normalizedLower] = uid
        val now = System.currentTimeMillis()
        val profile = UserProfile(
            uid = uid,
            username = valid.raw,
            usernameLower = valid.normalizedLower,
            displayName = displayName,
            photoUrl = photoUrl,
            email = email,
            createdAtMillis = now,
            lastSeenMillis = now,
            online = true,
            profileCompleted = true
        )
        users.value = users.value + (uid to profile)
        return Result.success(profile)
    }

    override suspend fun updateProfile(uid: String, displayName: String, photoUrl: String): Result<Unit> {
        val current = users.value[uid] ?: return Result.failure(NoSuchElementException())
        users.value = users.value + (uid to current.copy(displayName = displayName, photoUrl = photoUrl))
        return Result.success(Unit)
    }

    override suspend fun searchUsersByUsername(
        query: String,
        currentUid: String,
        blockedUids: Set<String>
    ): Result<List<PublicUserSummary>> {
        val q = UsernameValidator.normalize(query)
        val results = users.value.values
            .filter {
                it.uid != currentUid &&
                    it.uid !in blockedUids &&
                    it.usernameLower.startsWith(q)
            }
            .map { it.toSummary() }
        return Result.success(results)
    }

    override suspend fun blockUser(currentUid: String, targetUser: PublicUserSummary): Result<Unit> {
        val existingList = blocks.value[currentUid].orEmpty().filterNot { it.blockedUid == targetUser.uid }
        val updated = existingList + BlockRecord(
            blockerUid = currentUid,
            blockedUid = targetUser.uid,
            blockedUsername = targetUser.username,
            createdAtMillis = System.currentTimeMillis()
        )
        blocks.value = blocks.value + (currentUid to updated)
        return Result.success(Unit)
    }

    override suspend fun unblockUser(currentUid: String, targetUid: String): Result<Unit> {
        val existingList = blocks.value[currentUid].orEmpty().filterNot { it.blockedUid == targetUid }
        blocks.value = blocks.value + (currentUid to existingList)
        return Result.success(Unit)
    }

    override suspend fun isBlockedBetween(uidA: String, uidB: String): Result<Boolean> {
        val aBlocksB = blocks.value[uidA].orEmpty().any { it.blockedUid == uidB }
        val bBlocksA = blocks.value[uidB].orEmpty().any { it.blockedUid == uidA }
        return Result.success(aBlocksB || bBlocksA)
    }

    override suspend fun deleteAccountAndData(uid: String): Result<Unit> {
        val current = users.value[uid]
        if (current != null) {
            usernames.remove(current.usernameLower)
        }
        users.value = users.value - uid
        return Result.success(Unit)
    }

    override fun observeConversations(currentUid: String): Flow<List<Conversation>> =
        chats.map { map ->
            map.values.filter { currentUid in it.participantUids }
        }

    override fun observeMessages(chatId: String, currentUid: String, pageSize: Int): Flow<List<Message>> =
        messages.map { map ->
            map[chatId].orEmpty().filterNot { currentUid in it.hiddenForUids }.takeLast(pageSize)
        }

    override suspend fun loadOlderMessages(
        chatId: String,
        currentUid: String,
        beforeTimestampMillis: Long,
        pageSize: Int
    ): Result<List<Message>> {
        val older = messages.value[chatId].orEmpty()
            .filter { it.createdAtMillis < beforeTimestampMillis && currentUid !in it.hiddenForUids }
            .takeLast(pageSize)
        return Result.success(older)
    }

    override suspend fun getOrCreateDirectChat(currentUid: String, peerUid: String): Result<String> {
        if (isBlockedBetween(currentUid, peerUid).getOrDefault(false)) {
            return Result.failure(IllegalStateException("Blocked"))
        }
        val chatId = DeterministicChatId.create(currentUid, peerUid)
        if (!chats.value.containsKey(chatId)) {
            val peer = users.value[peerUid]?.toSummary() ?: PublicUserSummary(uid = peerUid)
            chats.value = chats.value + (
                chatId to Conversation(
                    chatId = chatId,
                    participantUids = listOf(currentUid, peerUid).sorted(),
                    peerProfile = peer
                )
            )
        }
        return Result.success(chatId)
    }

    override suspend fun sendTextMessage(
        chatId: String,
        senderId: String,
        recipientId: String,
        text: String
    ): Result<Message> {
        val msg = Message(
            id = "msg_${(messages.value[chatId]?.size ?: 0) + 1}",
            chatId = chatId,
            senderId = senderId,
            recipientId = recipientId,
            type = MessageType.TEXT,
            text = text,
            status = MessageStatus.SENT,
            createdAtMillis = System.currentTimeMillis()
        )
        messages.value = messages.value + (chatId to (messages.value[chatId].orEmpty() + msg))
        return Result.success(msg)
    }

    override suspend fun retryFailedMessage(message: Message): Result<Message> =
        sendTextMessage(message.chatId, message.senderId, message.recipientId, message.text)

    override suspend fun markMessagesDelivered(chatId: String, currentUid: String): Result<Unit> {
        val list = messages.value[chatId].orEmpty().map {
            if (it.recipientId == currentUid && it.status == MessageStatus.SENT) {
                it.copy(status = MessageStatus.DELIVERED)
            } else {
                it
            }
        }
        messages.value = messages.value + (chatId to list)
        return Result.success(Unit)
    }

    override suspend fun markMessagesRead(chatId: String, currentUid: String): Result<Unit> {
        val list = messages.value[chatId].orEmpty().map {
            if (it.recipientId == currentUid && it.status != MessageStatus.READ) {
                it.copy(status = MessageStatus.READ)
            } else {
                it
            }
        }
        messages.value = messages.value + (chatId to list)
        return Result.success(Unit)
    }

    override suspend fun hideMessageForSelf(chatId: String, messageId: String, currentUid: String): Result<Unit> {
        val list = messages.value[chatId].orEmpty().map {
            if (it.id == messageId) it.copy(hiddenForUids = it.hiddenForUids + currentUid) else it
        }
        messages.value = messages.value + (chatId to list)
        return Result.success(Unit)
    }

    private fun UserProfile.toSummary() = PublicUserSummary(
        uid = uid,
        username = username,
        usernameLower = usernameLower,
        displayName = displayName,
        photoUrl = photoUrl,
        online = online,
        lastSeenMillis = lastSeenMillis
    )
}
