package com.example.models

enum class AppLanguage {
    ARABIC,
    ENGLISH
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK
}

enum class MessageType {
    TEXT
}

enum class MessageStatus {
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED
}

data class UserProfile(
    val uid: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val email: String = "",
    val createdAtMillis: Long = 0L,
    val lastSeenMillis: Long = 0L,
    val online: Boolean = false,
    val profileCompleted: Boolean = false
)

data class PublicUserSummary(
    val uid: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val online: Boolean = false,
    val lastSeenMillis: Long = 0L
)

data class Message(
    val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val recipientId: String = "",
    val type: MessageType = MessageType.TEXT,
    val text: String = "",
    val status: MessageStatus = MessageStatus.SENDING,
    val createdAtMillis: Long = 0L,
    val deliveredAtMillis: Long? = null,
    val readAtMillis: Long? = null,
    val hiddenForUids: List<String> = emptyList(),
    val failureReason: String? = null
)

data class Conversation(
    val chatId: String = "",
    val participantUids: List<String> = emptyList(),
    val peerProfile: PublicUserSummary = PublicUserSummary(),
    val lastMessageText: String = "",
    val lastMessageType: MessageType = MessageType.TEXT,
    val lastMessageSenderId: String = "",
    val lastMessageTimestampMillis: Long = 0L,
    val lastMessageStatus: MessageStatus = MessageStatus.SENT,
    val unreadCount: Int = 0,
    val updatedAtMillis: Long = 0L
)

data class BlockRecord(
    val blockerUid: String = "",
    val blockedUid: String = "",
    val blockedUsername: String = "",
    val createdAtMillis: Long = 0L
)

enum class UsernameValidationError {
    EMPTY,
    INVALID_LENGTH,
    INVALID_CHARACTERS
}

sealed interface UsernameValidationResult {
    data class Valid(val raw: String, val normalizedLower: String) : UsernameValidationResult
    data class Invalid(val error: UsernameValidationError) : UsernameValidationResult
}

data class FirebaseConfigStatus(
    val isConfigured: Boolean,
    val hasGoogleAppId: Boolean,
    val hasWebClientId: Boolean,
    val hasFirestoreDatabaseId: Boolean
)
