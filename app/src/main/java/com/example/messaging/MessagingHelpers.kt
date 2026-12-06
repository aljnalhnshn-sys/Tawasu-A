package com.example.messaging

import com.example.models.AppLanguage
import com.example.models.Message
import com.example.models.MessageStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MessageOutboxManager {
    private val _pendingAndFailed = MutableStateFlow<List<Message>>(emptyList())
    val pendingAndFailed: StateFlow<List<Message>> = _pendingAndFailed.asStateFlow()

    fun enqueueSending(message: Message) {
        _pendingAndFailed.update { current ->
            current.filterNot { it.id == message.id } + message.copy(status = MessageStatus.SENDING)
        }
    }

    fun markFailed(messageId: String, reason: String) {
        _pendingAndFailed.update { current ->
            current.map { msg ->
                if (msg.id == messageId) {
                    msg.copy(status = MessageStatus.FAILED, failureReason = reason)
                } else {
                    msg
                }
            }
        }
    }

    fun markSent(messageId: String) {
        _pendingAndFailed.update { current ->
            current.filterNot { it.id == messageId }
        }
    }
}

object TimestampFormatter {
    fun formatMessageTime(epochMillis: Long, language: AppLanguage): String {
        if (epochMillis <= 0L) return ""
        val locale = if (language == AppLanguage.ARABIC) Locale.forLanguageTag("ar") else Locale.ENGLISH
        val formatter = SimpleDateFormat("hh:mm a", locale)
        return formatter.format(Date(epochMillis))
    }

    fun formatConversationTime(epochMillis: Long, language: AppLanguage): String {
        if (epochMillis <= 0L) return ""
        val now = System.currentTimeMillis()
        val oneDayMillis = 24L * 60L * 60L * 1000L
        val locale = if (language == AppLanguage.ARABIC) Locale.forLanguageTag("ar") else Locale.ENGLISH
        val pattern = if (now - epochMillis < oneDayMillis) "hh:mm a" else "dd MMM"
        return SimpleDateFormat(pattern, locale).format(Date(epochMillis))
    }
}
