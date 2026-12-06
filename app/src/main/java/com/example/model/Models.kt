package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String, val label: String) {
    ENGLISH("en", "EN"),
    BENGALI("bn", "বাংলা");

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code == raw } ?: ENGLISH
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val authMethod: String = "",
    val preferredLanguage: String = "en",
    val blockedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val category: String = "Chat",
    val country: String = "",
    val avatarKey: String = "south_asian",
    val customPhotoPath: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val discoverable: Boolean = true,
    val online: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val title: String = "",
    val category: String = "Trending",
    val coverKey: String = "south_asian",
    val roomCode: String = "",
    val status: String = "live",
    val viewerCount: Long = 1L,
    val likeCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = "chat",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoCall(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeCoverKey: String = "south_asian",
    val callCode: String = "",
    val participantUids: List<String> = emptyList(),
    val status: String = "waiting",
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IceCandidateRecord(
    @DocumentId val id: String = "",
    val callId: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CreatorSpotlight(
    val id: String,
    val name: String,
    val region: String,
    val category: String,
    val languages: String,
    val vibeNoteEn: String,
    val vibeNoteBn: String,
    val coverKey: String,
    val accentHex: Long,
    val loungeCount: Int
)

data class DirectMessage(
    val id: String,
    val peerId: String,
    val peerName: String,
    val peerCoverKey: String,
    val senderId: String,
    val text: String,
    val timestampMillis: Long,
    val isOutgoing: Boolean
)

data class ChatThreadSummary(
    val peerId: String,
    val peerName: String,
    val peerCoverKey: String,
    val peerRegion: String,
    val lastMessage: String,
    val lastTimestampMillis: Long,
    val unreadCount: Int = 0
)
