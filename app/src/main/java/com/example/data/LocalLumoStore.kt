package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.ChatMessage
import com.example.model.ChatThreadSummary
import com.example.model.CreatorSpotlight
import com.example.model.DirectMessage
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

internal class LocalLumoStore(context: Context? = null) {
    private val storage: LocalAccountStorage? = context?.let { LocalAccountStorage(it) }

    private val accountFlow = MutableStateFlow<UserAccount?>(null)
    private val myProfileFlow = MutableStateFlow<PublicProfile?>(null)

    private val starterRooms: List<LiveRoom> =
        CommunityDirectoryData.creators.take(6).mapIndexed { index, creator ->
            LiveRoom(
                id = "creator_live_${creator.id}",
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

    private val roomsFlow = MutableStateFlow(starterRooms)

    private val discoverableProfilesFlow = MutableStateFlow(
        CommunityDirectoryData.creators.take(24).map { creator ->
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

    private val messagesByRoomFlow = MutableStateFlow<Map<String, List<ChatMessage>>>(
        starterRooms.associate { room ->
            room.id to seedRoomMessages(room.id, room.hostName)
        }
    )

    private val directChatsFlow = MutableStateFlow<Map<String, List<DirectMessage>>>(
        storage?.loadDirectChats() ?: emptyMap()
    )

    private val callsFlow = MutableStateFlow<List<VideoCall>>(emptyList())
    private val iceByCallFlow = MutableStateFlow<Map<String, List<IceCandidateRecord>>>(emptyMap())

    private var activeUid: String = "local_guest"

    fun ensureUserInitialized(userId: String, displayName: String, email: String?): Result<Unit> {
        val saved = storage?.loadSession()
        val effectiveUid = saved?.userId?.takeIf { it.isNotBlank() && saved.isSignedIn } ?: userId
        activeUid = effectiveUid

        val safeName = saved?.displayName?.takeIf { it.isNotBlank() }
            ?: displayName.trim().ifBlank { "Creator" }.take(60)
        val effectiveEmail = saved?.email?.takeIf { it.isNotBlank() } ?: (email ?: "")
        val effectivePhone = saved?.phoneNumber ?: ""
        val effectiveMethod = saved?.authMethod ?: if (effectiveEmail.isNotBlank()) "gmail" else "phone"
        val effectiveLang = saved?.preferredLanguage ?: "bn"

        if (accountFlow.value == null || accountFlow.value?.userId != effectiveUid) {
            accountFlow.value = UserAccount(
                id = effectiveUid,
                userId = effectiveUid,
                displayName = safeName,
                email = effectiveEmail,
                phoneNumber = effectivePhone,
                authMethod = effectiveMethod,
                preferredLanguage = effectiveLang,
                blockedUids = saved?.blockedUids ?: emptyList(),
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
        if (myProfileFlow.value == null || myProfileFlow.value?.userId != effectiveUid) {
            myProfileFlow.value = PublicProfile(
                id = effectiveUid,
                userId = effectiveUid,
                displayName = safeName,
                bio = saved?.bio ?: "Free live video & friendly chat",
                category = saved?.category ?: "Chat",
                country = saved?.country ?: "Bangladesh",
                avatarKey = saved?.avatarKey ?: "south_asian",
                customPhotoPath = saved?.customPhotoPath ?: "",
                phoneNumber = effectivePhone,
                email = effectiveEmail,
                discoverable = saved?.discoverable ?: true,
                online = saved?.online ?: true,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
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
        val cleanBio = bio.trim().take(200)
        val cleanCountry = country.trim().take(60)
        val cleanKey = avatarKey.take(64)

        myProfileFlow.update { current ->
            (current ?: PublicProfile(id = activeUid, userId = activeUid)).copy(
                displayName = safeName,
                bio = cleanBio,
                country = cleanCountry,
                category = safeCategory,
                avatarKey = cleanKey,
                discoverable = discoverable,
                online = online,
                updatedAt = Timestamp.now()
            )
        }
        accountFlow.update { current ->
            current?.copy(displayName = safeName, updatedAt = Timestamp.now())
        }
        persistCurrentToStorage()
        return Result.success(Unit)
    }

    fun saveProfilePhoto(uri: Uri): Result<String> {
        val store = storage ?: return Result.failure(IllegalStateException("Storage unavailable"))
        return store.saveProfilePhoto(uri).onSuccess { savedPath ->
            myProfileFlow.update { current ->
                current?.copy(customPhotoPath = savedPath, updatedAt = Timestamp.now())
            }
        }
    }

    fun clearProfilePhoto(): Result<Unit> {
        storage?.clearProfilePhoto()
        myProfileFlow.update { current ->
            current?.copy(customPhotoPath = "", updatedAt = Timestamp.now())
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
        persistCurrentToStorage()
        return Result.success(Unit)
    }

    fun setOnlineStatus(online: Boolean): Result<Unit> {
        myProfileFlow.update { current -> current?.copy(online = online, updatedAt = Timestamp.now()) }
        persistCurrentToStorage()
        return Result.success(Unit)
    }

    fun signOutLocal() {
        storage?.signOutSession()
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

    fun openCreatorLiveRoom(creator: CreatorSpotlight, useBengali: Boolean): Result<String> {
        val roomId = "creator_live_${creator.id}"
        val existing = roomsFlow.value.firstOrNull { it.id == roomId }
        if (existing == null || existing.status != "live") {
            val room = LiveRoom(
                id = roomId,
                hostId = "spot_host_${creator.id}",
                hostName = creator.name,
                title = if (useBengali) creator.vibeNoteBn else creator.vibeNoteEn,
                category = creator.category,
                coverKey = creator.coverKey,
                roomCode = "LUM${creator.id.takeLast(3)}",
                status = "live",
                viewerCount = creator.loungeCount.toLong(),
                likeCount = (45L + creator.loungeCount % 90),
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            roomsFlow.update { current ->
                listOf(room) + current.filterNot { it.id == roomId }
            }
        }
        if (messagesByRoomFlow.value[roomId].isNullOrEmpty()) {
            val seeded = seedRoomMessages(roomId, creator.name)
            messagesByRoomFlow.update { current -> current + (roomId to seeded) }
        }
        return Result.success(roomId)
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

    // --- 1-on-1 Chat History ---

    fun observeChatThreads(): Flow<List<ChatThreadSummary>> =
        directChatsFlow.map { map ->
            map.entries
                .mapNotNull { (peerId, messages) ->
                    val last = messages.maxByOrNull { it.timestampMillis } ?: return@mapNotNull null
                    val creator = CommunityDirectoryData.findCreator(peerId)
                        ?: CommunityDirectoryData.findCreator(last.peerName)
                    ChatThreadSummary(
                        peerId = peerId,
                        peerName = creator?.name ?: last.peerName.ifBlank { "Creator" },
                        peerCoverKey = creator?.coverKey ?: last.peerCoverKey,
                        peerRegion = creator?.region ?: "Global",
                        lastMessage = last.text,
                        lastTimestampMillis = last.timestampMillis,
                        unreadCount = if (!last.isOutgoing) 1 else 0
                    )
                }
                .sortedByDescending { it.lastTimestampMillis }
        }

    fun observeDirectMessages(peerId: String): Flow<List<DirectMessage>> =
        directChatsFlow.map { map ->
            map[peerId].orEmpty().sortedBy { it.timestampMillis }
        }

    fun sendDirectMessage(
        peerId: String,
        peerName: String,
        peerCoverKey: String,
        text: String
    ): Result<Unit> {
        val clean = text.trim().take(500)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        val msg = DirectMessage(
            id = UUID.randomUUID().toString(),
            peerId = peerId,
            peerName = peerName,
            peerCoverKey = peerCoverKey.ifBlank { "south_asian" },
            senderId = activeUid,
            text = clean,
            timestampMillis = System.currentTimeMillis(),
            isOutgoing = true
        )
        directChatsFlow.update { current ->
            val updated = current + (peerId to (current[peerId].orEmpty() + msg))
            storage?.saveDirectChats(updated)
            updated
        }
        return Result.success(Unit)
    }

    fun appendIncomingDirectReply(
        peerId: String,
        peerName: String,
        peerCoverKey: String,
        text: String
    ) {
        val msg = DirectMessage(
            id = UUID.randomUUID().toString(),
            peerId = peerId,
            peerName = peerName,
            peerCoverKey = peerCoverKey.ifBlank { "south_asian" },
            senderId = peerId,
            text = text.trim().take(500),
            timestampMillis = System.currentTimeMillis(),
            isOutgoing = false
        )
        directChatsFlow.update { current ->
            val updated = current + (peerId to (current[peerId].orEmpty() + msg))
            storage?.saveDirectChats(updated)
            updated
        }
    }

    // --- Video Calls ---

    fun observeMyCalls(): Flow<List<VideoCall>> = callsFlow

    fun observeCall(callId: String): Flow<VideoCall?> =
        callsFlow.map { list -> list.firstOrNull { it.id == callId } }

    fun createDirectCall(
        callerName: String,
        calleeId: String,
        calleeName: String,
        calleeCoverKey: String = ""
    ): Result<String> {
        val id = "local_call_${UUID.randomUUID().toString().take(8)}"
        val resolvedCreator = CommunityDirectoryData.findCreator(calleeId)
            ?: CommunityDirectoryData.findCreator(calleeName)
        val resolvedCover = calleeCoverKey.ifBlank { resolvedCreator?.coverKey ?: "south_asian" }
        val call = VideoCall(
            id = id,
            callerId = activeUid,
            callerName = callerName.trim().ifBlank { "Caller" }.take(60),
            calleeId = calleeId.trim().take(128),
            calleeName = calleeName.trim().take(60),
            calleeCoverKey = resolvedCover,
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
                if (it.id == callId && it.status != "ended") {
                    it.copy(status = "active", answerSdp = answerSdp ?: it.answerSdp, updatedAt = Timestamp.now())
                } else it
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
        persistCurrentToStorage()
        return Result.success(Unit)
    }

    fun submitReport(reason: String): Result<Unit> {
        if (reason.trim().isEmpty()) return Result.failure(IllegalArgumentException("Reason cannot be empty"))
        return Result.success(Unit)
    }

    private fun persistCurrentToStorage() {
        val store = storage ?: return
        val acc = accountFlow.value ?: return
        val prof = myProfileFlow.value ?: return
        val existing = store.loadSession()
        store.saveSession(
            existing.copy(
                isSignedIn = true,
                userId = acc.userId,
                authMethod = acc.authMethod.ifBlank { existing.authMethod },
                phoneNumber = acc.phoneNumber.ifBlank { existing.phoneNumber },
                email = acc.email.ifBlank { existing.email },
                displayName = prof.displayName,
                bio = prof.bio,
                country = prof.country,
                category = prof.category,
                avatarKey = prof.avatarKey,
                customPhotoPath = prof.customPhotoPath,
                discoverable = prof.discoverable,
                online = prof.online,
                preferredLanguage = acc.preferredLanguage,
                blockedUids = acc.blockedUids
            )
        )
    }

    private fun seedRoomMessages(roomId: String, hostName: String): List<ChatMessage> {
        return listOf(
            ChatMessage(
                id = "${roomId}_seed_1",
                roomId = roomId,
                senderId = "host_$roomId",
                senderName = hostName,
                text = "সবাইকে স্বাগতম! ফ্রি লাইভে চ্যাট ও রিঅ্যাকশন দিন ✨",
                messageType = "chat",
                createdAt = Timestamp.now()
            ),
            ChatMessage(
                id = "${roomId}_seed_2",
                roomId = roomId,
                senderId = "viewer_1",
                senderName = "Rafiq",
                text = "দারুণ লাইভ হচ্ছে ❤️",
                messageType = "chat",
                createdAt = Timestamp.now()
            )
        )
    }
}
