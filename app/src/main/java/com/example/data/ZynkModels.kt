package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PrivacyLevel {
    EVERYONE,
    CONTACTS,
    NOBODY;

    companion object {
        fun fromRaw(raw: String?): PrivacyLevel =
            entries.firstOrNull { it.name == raw } ?: EVERYONE
    }
}

enum class ConversationType {
    DIRECT,
    SECRET,
    GROUP,
    CHANNEL;

    companion object {
        fun fromRaw(raw: String?): ConversationType =
            entries.firstOrNull { it.name == raw } ?: DIRECT
    }
}

enum class MessageType {
    TEXT,
    IMAGE,
    VOICE,
    FILE,
    LOCATION,
    CONTACT,
    STICKER,
    ENCRYPTED;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class DeliveryStatus {
    SENT,
    DELIVERED,
    READ;

    companion object {
        fun fromRaw(raw: String?): DeliveryStatus =
            entries.firstOrNull { it.name == raw } ?: SENT
    }
}

enum class CallType {
    AUDIO,
    VIDEO,
    GROUP_AUDIO,
    GROUP_VIDEO;

    companion object {
        fun fromRaw(raw: String?): CallType =
            entries.firstOrNull { it.name == raw } ?: AUDIO
    }
}

enum class CallStatus {
    RINGING,
    ACTIVE,
    ENDED,
    MISSED,
    DECLINED;

    companion object {
        fun fromRaw(raw: String?): CallStatus =
            entries.firstOrNull { it.name == raw } ?: ENDED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val zynkId: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarData: String = "",
    val passwordHash: String = "",
    val publicKeyBase64: String = "",
    val online: Boolean = true,
    val lastSeenPrivacy: String = PrivacyLevel.EVERYONE.name,
    val avatarPrivacy: String = PrivacyLevel.EVERYONE.name,
    val readReceiptsEnabled: Boolean = true,
    val callsPrivacy: String = PrivacyLevel.EVERYONE.name,
    val autoReplyEnabled: Boolean = false,
    val autoReplyMessage: String = "",
    val dataSaverEnabled: Boolean = false,
    val blockedUids: List<String> = emptyList(),
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ZynkDirectoryEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val zynkId: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarData: String = "",
    val publicKeyBase64: String = "",
    val online: Boolean = true,
    val lastSeenPrivacy: String = PrivacyLevel.EVERYONE.name,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSession(
    @DocumentId val id: String = "",
    val deviceName: String = "",
    val platform: String = "",
    val current: Boolean = false,
    val loginAlertAck: Boolean = false,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserContact(
    @DocumentId val id: String = "",
    val contactUid: String = "",
    val zynkId: String = "",
    val username: String = "",
    val alias: String = "",
    val avatarData: String = "",
    val publicKeyBase64: String = "",
    val verified: Boolean = false,
    val safetyNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val type: String = ConversationType.DIRECT.name,
    val title: String = "",
    val description: String = "",
    val creatorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val pinnedByUids: List<String> = emptyList(),
    val archivedByUids: List<String> = emptyList(),
    val hiddenByUids: List<String> = emptyList(),
    val typingUids: List<String> = emptyList(),
    val disappearingSeconds: Long = 0L,
    val publicChannel: Boolean = false,
    val lastMessagePreview: String = "",
    val lastMessageSenderUid: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ZynkMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderUid: String = "",
    val senderZynkId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val publicChannel: Boolean = false,
    val type: String = MessageType.TEXT.name,
    val body: String = "",
    val ciphertext: String = "",
    val iv: String = "",
    val mediaPayload: String = "",
    val mediaLabel: String = "",
    val replyToMsgId: String = "",
    val replyPreview: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val status: String = DeliveryStatus.SENT.name,
    val edited: Boolean = false,
    val deletedForAll: Boolean = false,
    val expiresAtMillis: Long = 0L,
    val scheduledForMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryItem(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorZynkId: String = "",
    val caption: String = "",
    val mediaPayload: String = "",
    val bgGradientId: String = "aurora",
    val visibleToUids: List<String> = emptyList(),
    val viewerUids: List<String> = emptyList(),
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val callerZynkId: String = "",
    val memberUids: List<String> = emptyList(),
    val callType: String = CallType.AUDIO.name,
    val status: String = CallStatus.RINGING.name,
    val offerSdp: String = "",
    val answerSdp: String = "",
    val durationSeconds: Long = 0L,
    val qualityScore: Long = 5L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun formatZynkId(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return if (digits.length == 8) {
        "${digits.substring(0, 2)}-${digits.substring(2, 6)}-${digits.substring(6, 8)}"
    } else raw
}
