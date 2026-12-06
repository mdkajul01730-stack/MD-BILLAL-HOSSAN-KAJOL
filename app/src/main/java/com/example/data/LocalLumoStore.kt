package com.example.data

import com.example.model.ChatMessage
import com.example.model.IceCandidateRecord
import com.example.model.LiveRoom
import com.example.model.PublicProfile
import com.example.model.UserAccount
import com.example.model.VideoCall
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

internal class LocalLumoStore {
    private val accountFlow = MutableStateFlow<UserAccount?>(null)
    private val myProfileFlow = MutableStateFlow<PublicProfile?>(null)

    private val roomsFlow = MutableStateFlow(
        CommunityDirectoryData.creators.take(6).mapIndexed { index, creator ->
            LiveRoom(
                id = "local_room_${index + 1}",
                hostId = "spot_host_${creator.id}",
                hostName = creator.name,
                title = creator.vibeNoteEn,
                category = creator.category,
                coverKey = creator.coverKey,
                roomCode = "LUM${101 + index}",
                status = "live",
                viewerCount = creator.loungeCount.toLong(),
                likeCount = (40L + index * 19L),
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
    )

    private val discoverableProfilesFlow = MutableStateFlow(
        CommunityDirectoryData.creators.take(18).map { creator ->
            PublicProfile(
                id = "local_profile_${creator.id}",
                userId = "spot_user_${creator.id}",
                displayName = creator.name,
                bio = creator.vibeNoteEn,
                category = creator.category,
                country = creator.region,
                avatarKey = creator.coverKey,
                discoverable = true,
                online = true,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
    )

    private val messagesByRoomFlow = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val callsFlow = MutableStateFlow<List<VideoCall>>(emptyList())
    private val iceByCallFlow = MutableStateFlow<Map<String, List<IceCandidateRecord>>>(emptyMap())

    private var activeUid: String = "local_guest"

    fun ensureUserInitialized(userId: String, displayName: String, email: String?): Result<Unit> {
        activeUid = userId
        val safeName = displayName.trim().ifBlank { "Creator" }.take(60)
        if (accountFlow.value == null) {
            accountFlow.value = UserAccount(
                id = userId,
                userId = userId,
                displayName = safeName,
                email = email ?: "",
                preferredLanguage = "en",
                blockedUids = emptyList(),
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
        if (myProfileFlow.value == null) {
            val profile = PublicProfile(
                id = userId,
                userId = userId,
                displayName = safeName,
                bio = "Free live video & friendly chat",
                category = "Chat",
                country = "Global",
                avatarKey = "south_asian",
                discoverable = true,
                online = true,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            myProfileFlow.value = profile
        }
        return Result.success(Unit)
    }

    fun observeUserAccount(): Flow<UserAccount?> = accountFlow
    fun observeMyProfile(): Flow<PublicProfile?> = myProfileFlow
    fun observeDiscoverableProfiles(): Flow<List<PublicProfile>> = discoverableProfilesFlow

    fun updateProfile(
        displayName: String,
        bio: String,
        country: String,
        category: String,
        avatarKey: String,
        discoverable: Boolean,
        online: Boolean
    ): Result<Unit> {
        val safeName = displayName.trim().take(60)
        if (safeName.isEmpty()) return Result.failure(IllegalArgumentException("Display name is required"))
        val safeCategory = if (category in setOf("Chat", "Music", "Global", "Art", "Lifestyle")) category else "Chat"
        myProfileFlow.update { current ->
            (current ?: PublicProfile(id = activeUid, userId = activeUid)).copy(
                displayName = safeName,
                bio = bio.trim().take(200),
                country = country.trim().take(60),
                category = safeCategory,
                avatarKey = avatarKey.take(64),
                discoverable = discoverable,
                online = online,
                updatedAt = Timestamp.now()
            )
        }
        accountFlow.update { current ->
            current?.copy(displayName = safeName, updatedAt = Timestamp.now())
        }
        return Result.success(Unit)
    }

    fun setLanguage(languageCode: String): Result<Unit> {
        val validLang = if (languageCode == "bn") "bn" else "en"
        accountFlow.update { current ->
            (current ?: UserAccount(id = activeUid, userId = activeUid)).copy(
                preferredLanguage = validLang,
                updatedAt = Timestamp.now()
            )
        }
        return Result.success(Unit)
    }

    fun setOnlineStatus(online: Boolean): Result<Unit> {
        myProfileFlow.update { current -> current?.copy(online = online, updatedAt = Timestamp.now()) }
        return Result.success(Unit)
    }

    fun observeLiveRooms(): Flow<List<LiveRoom>> =
        roomsFlow.map { rooms -> rooms.filter { it.status == "live" } }

    fun observeRoom(roomId: String): Flow<LiveRoom?> =
        roomsFlow.map { rooms -> rooms.firstOrNull { it.id == roomId } }

    fun createLiveRoom(hostName: String, title: String, category: String, coverKey: String): Result<String> {
        val id = "local_room_${UUID.randomUUID().toString().take(8)}"
        val safeTitle = title.trim().ifBlank { "Free Live Hangout" }.take(80)
        val safeHost = hostName.trim().ifBlank { "Creator" }.take(60)
        val safeCategory = if (category in setOf("Trending", "Music", "Chat", "Global", "Art")) category else "Trending"
        val newRoom = LiveRoom(
            id = id,
            hostId = activeUid,
            hostName = safeHost,
            title = safeTitle,
            category = safeCategory,
            coverKey = coverKey.ifBlank { "south_asian" }.take(64),
            roomCode = "LUM${(100..999).random()}",
            status = "live",
            viewerCount = 1L,
            likeCount = 0L,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        roomsFlow.update { listOf(newRoom) + it }
        return Result.success(id)
    }

    fun endLiveRoom(roomId: String): Result<Unit> {
        roomsFlow.update { list ->
            list.map { if (it.id == roomId) it.copy(status = "ended", updatedAt = Timestamp.now()) else it }
        }
        return Result.success(Unit)
    }

    fun sendRoomReaction(roomId: String, senderName: String, emojiLabel: String): Result<Unit> {
        roomsFlow.update { list ->
            list.map {
                if (it.id == roomId) it.copy(likeCount = it.likeCount + 1L, updatedAt = Timestamp.now()) else it
            }
        }
        return sendRoomMessage(roomId, senderName, emojiLabel, "reaction")
    }

    fun adjustViewerCount(roomId: String, delta: Long): Result<Unit> {
        roomsFlow.update { list ->
            list.map {
                if (it.id == roomId) {
                    it.copy(viewerCount = (it.viewerCount + delta).coerceAtLeast(1L), updatedAt = Timestamp.now())
                } else it
            }
        }
        return Result.success(Unit)
    }

    fun observeRoomMessages(roomId: String): Flow<List<ChatMessage>> =
        messagesByRoomFlow.map { map -> map[roomId].orEmpty().takeLast(80) }

    fun sendRoomMessage(roomId: String, senderName: String, text: String, messageType: String): Result<Unit> {
        val cleanText = text.trim().take(300)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        val safeType = if (messageType in setOf("chat", "reaction", "join")) messageType else "chat"
        val msg = ChatMessage(
            id = UUID.randomUUID().toString(),
            roomId = roomId,
            senderId = activeUid,
            senderName = senderName.trim().ifBlank { "Friend" }.take(60),
            text = cleanText,
            messageType = safeType,
            createdAt = Timestamp.now()
        )
        messagesByRoomFlow.update { current ->
            val updated = current[roomId].orEmpty() + msg
            current + (roomId to updated)
        }
        return Result.success(Unit)
    }

    fun observeMyCalls(): Flow<List<VideoCall>> = callsFlow

    fun observeCall(callId: String): Flow<VideoCall?> =
        callsFlow.map { list -> list.firstOrNull { it.id == callId } }

    fun createDirectCall(callerName: String, calleeId: String, calleeName: String): Result<String> {
        val id = "local_call_${UUID.randomUUID().toString().take(8)}"
        val call = VideoCall(
            id = id,
            callerId = activeUid,
            callerName = callerName.trim().ifBlank { "Caller" }.take(60),
            calleeId = calleeId.trim().take(128),
            calleeName = calleeName.trim().take(60),
            callCode = "CALL${(100..999).random()}",
            participantUids = if (calleeId.isBlank()) listOf(activeUid) else listOf(activeUid, calleeId),
            status = if (calleeId.isBlank()) "waiting" else "ringing",
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        callsFlow.update { listOf(call) + it }
        return Result.success(id)
    }

    fun joinCallByCode(callCode: String, guestName: String): Result<String> {
        val cleanCode = callCode.trim().uppercase()
        val match = callsFlow.value.firstOrNull { it.callCode == cleanCode && it.status == "waiting" }
            ?: return Result.failure(
                IllegalStateException("No local waiting call found for $cleanCode. Connect Firebase for cross-device calls.")
            )
        callsFlow.update { list ->
            list.map {
                if (it.id == match.id) {
                    it.copy(
                        calleeId = activeUid,
                        calleeName = guestName.trim().ifBlank { "Friend" }.take(60),
                        status = "active",
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
        return Result.success(match.id)
    }

    fun updateCallOffer(callId: String, offerSdp: String): Result<Unit> {
        callsFlow.update { list ->
            list.map { if (it.id == callId) it.copy(offerSdp = offerSdp, updatedAt = Timestamp.now()) else it }
        }
        return Result.success(Unit)
    }

    fun answerCall(callId: String, answerSdp: String?): Result<Unit> {
        callsFlow.update { list ->
            list.map {
                if (it.id == callId) it.copy(status = "active", answerSdp = answerSdp ?: it.answerSdp, updatedAt = Timestamp.now())
                else it
            }
        }
        return Result.success(Unit)
    }

    fun endCall(callId: String): Result<Unit> {
        callsFlow.update { list ->
            list.map { if (it.id == callId) it.copy(status = "ended", updatedAt = Timestamp.now()) else it }
        }
        return Result.success(Unit)
    }

    fun observeIceCandidates(callId: String): Flow<List<IceCandidateRecord>> =
        iceByCallFlow.map { it[callId].orEmpty() }

    fun sendIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        val record = IceCandidateRecord(
            id = UUID.randomUUID().toString(),
            callId = callId,
            senderId = activeUid,
            participantUids = participantUids,
            sdpMid = sdpMid,
            sdpMLineIndex = sdpMLineIndex.toLong(),
            candidate = candidate,
            createdAt = Timestamp.now()
        )
        iceByCallFlow.update { current ->
            current + (callId to (current[callId].orEmpty() + record))
        }
        return Result.success(Unit)
    }

    fun blockUser(targetUid: String): Result<Unit> {
        accountFlow.update { current ->
            current?.copy(
                blockedUids = (current.blockedUids + targetUid).distinct(),
                updatedAt = Timestamp.now()
            )
        }
        return Result.success(Unit)
    }

    fun submitReport(reason: String): Result<Unit> {
        if (reason.trim().isEmpty()) return Result.failure(IllegalArgumentException("Reason cannot be empty"))
        return Result.success(Unit)
    }
}
