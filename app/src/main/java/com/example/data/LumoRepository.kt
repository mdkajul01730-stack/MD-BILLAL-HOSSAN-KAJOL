package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.model.ChatMessage
import com.example.model.ChatThreadSummary
import com.example.model.CreatorSpotlight
import com.example.model.DirectMessage
import com.example.model.IceCandidateRecord
import com.example.model.LiveRoom
import com.example.model.PublicProfile
import com.example.model.UserAccount
import com.example.model.VideoCall
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class LumoRepository private constructor(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth?,
    isLocalMode: Boolean,
    context: Context? = null
) {
    private val localStore: LocalLumoStore? =
        if (isLocalMode || db == null || auth == null) LocalLumoStore(context) else null

    val isLocalOnly: Boolean get() = localStore != null

    constructor(db: FirebaseFirestore, auth: FirebaseAuth = Firebase.auth) : this(db, auth, false, null)

    constructor(context: Context) : this(
        db = if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) {
            FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
        } else null,
        auth = if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) Firebase.auth else null,
        isLocalMode = FirebaseApp.getApps(context.applicationContext).isEmpty(),
        context = context.applicationContext
    )

    companion object {
        fun local(context: Context? = null): LumoRepository =
            LumoRepository(db = null, auth = null, isLocalMode = true, context = context?.applicationContext)
    }

    private fun requireDb(): FirebaseFirestore =
        db ?: throw IllegalStateException("Firestore is not initialized.")

    private fun requireUserId(): String {
        return auth?.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- 1. User Account & Public Profile ---

    suspend fun ensureUserInitialized(
        userId: String,
        displayName: String,
        email: String?
    ): Result<Unit> {
        localStore?.let { return it.ensureUserInitialized(userId, displayName, email) }
        val activeDb = requireDb()
        val accountPath = "users/$userId"
        val profilePath = "profiles/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = displayName.trim().ifBlank { "Creator" }.take(60)

            val accountRef = activeDb.collection("users").document(uid)
            val accountSnap = accountRef.get().await()
            if (!accountSnap.exists()) {
                val accountPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(160),
                    "preferredLanguage" to "en",
                    "blockedUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                accountRef.set(accountPayload).await()
            }

            val profileRef = activeDb.collection("profiles").document(uid)
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                val avatarChoices = listOf("south_asian", "east_asian", "afro_latina")
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "bio" to "Free live video & friendly chat",
                    "category" to "Chat",
                    "country" to "Global",
                    "avatarKey" to avatarChoices[Random.nextInt(avatarChoices.size)],
                    "discoverable" to true,
                    "online" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profileRef.set(profilePayload).await()
            } else {
                profileRef.update(
                    mapOf(
                        "online" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$accountPath / $profilePath")
            Result.failure(e)
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> =
        localStore?.observeUserAccount() ?: flow {
            val uid = requireUserId()
            check(uid == userId)
            val path = "users/$uid"
            emitAll(
                requireDb().collection("users").document(uid)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        logStreamErrorIfActive(error, OperationType.GET, path, uid)
                        throw error
                    }
            )
        }

    fun observeMyProfile(userId: String): Flow<PublicProfile?> =
        localStore?.observeMyProfile() ?: flow {
            val uid = requireUserId()
            check(uid == userId)
            val path = "profiles/$uid"
            emitAll(
                requireDb().collection("profiles").document(uid)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        logStreamErrorIfActive(error, OperationType.GET, path, uid)
                        throw error
                    }
            )
        }

    fun observeDiscoverableProfiles(): Flow<List<PublicProfile>> =
        localStore?.observeDiscoverableProfiles() ?: flow {
            val uid = requireUserId()
            val path = "profiles"
            emitAll(
                requireDb().collection("profiles")
                    .whereEqualTo("discoverable", true)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.online }
                    }
                    .catch { error ->
                        logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                        throw error
                    }
            )
        }

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        country: String,
        category: String,
        avatarKey: String,
        discoverable: Boolean,
        online: Boolean
    ): Result<Unit> {
        localStore?.let { return it.updateProfile(displayName, bio, country, category, avatarKey, discoverable, online) }
        val activeDb = requireDb()
        val uid = auth?.currentUser?.uid
        val path = "profiles/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val safeName = displayName.trim().take(60)
            require(safeName.isNotEmpty()) { "Display name is required" }
            val safeCategory = if (category in setOf("Chat", "Music", "Global", "Art", "Lifestyle")) category else "Chat"
            activeDb.collection("profiles").document(activeUid).update(
                mapOf(
                    "displayName" to safeName,
                    "bio" to bio.trim().take(200),
                    "country" to country.trim().take(60),
                    "category" to safeCategory,
                    "avatarKey" to avatarKey.take(64),
                    "discoverable" to discoverable,
                    "online" to online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            activeDb.collection("users").document(activeUid).update(
                mapOf(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setLanguage(languageCode: String): Result<Unit> {
        localStore?.let { return it.setLanguage(languageCode) }
        val activeDb = requireDb()
        val uid = auth?.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val validLang = if (languageCode == "bn") "bn" else "en"
            activeDb.collection("users").document(activeUid).update(
                mapOf(
                    "preferredLanguage" to validLang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        localStore?.let { return it.setOnlineStatus(online) }
        val activeDb = requireDb()
        val uid = auth?.currentUser?.uid
        val path = "profiles/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            activeDb.collection("profiles").document(activeUid).update(
                mapOf(
                    "online" to online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun saveProfilePhoto(uri: Uri): Result<String> =
        localStore?.saveProfilePhoto(uri)
            ?: Result.failure(UnsupportedOperationException("Photo storage requires local profile store"))

    fun clearProfilePhoto(): Result<Unit> =
        localStore?.clearProfilePhoto() ?: Result.success(Unit)

    fun signOutLocal() {
        localStore?.signOutLocal()
    }

    // --- 2. Live Rooms & Live Chat ---

    fun observeLiveRooms(): Flow<List<LiveRoom>> =
        localStore?.observeLiveRooms() ?: flow {
            val uid = requireUserId()
            val path = "rooms"
            emitAll(
                requireDb().collection("rooms")
                    .whereEqualTo("status", "live")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(LiveRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
                    .catch { error ->
                        logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                        throw error
                    }
            )
        }

    fun observeRoom(roomId: String): Flow<LiveRoom?> =
        localStore?.observeRoom(roomId) ?: flow {
            val uid = requireUserId()
            val path = "rooms/$roomId"
            emitAll(
                requireDb().collection("rooms").document(roomId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObject(LiveRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        logStreamErrorIfActive(error, OperationType.GET, path, uid)
                        throw error
                    }
            )
        }

    suspend fun createLiveRoom(
        hostName: String,
        title: String,
        category: String,
        coverKey: String
    ): Result<String> {
        localStore?.let { return it.createLiveRoom(hostName, title, category, coverKey) }
        val docRef = requireDb().collection("rooms").document()
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().ifBlank { "Free Live Hangout" }.take(80)
            val safeHost = hostName.trim().ifBlank { "Creator" }.take(60)
            val safeCategory = if (category in setOf("Trending", "Music", "Chat", "Global", "Art")) category else "Trending"
            val roomCode = generateCode("LUM")

            val payload = mapOf(
                "hostId" to uid,
                "hostName" to safeHost,
                "title" to safeTitle,
                "category" to safeCategory,
                "coverKey" to coverKey.ifBlank { "south_asian" }.take(64),
                "roomCode" to roomCode,
                "status" to "live",
                "viewerCount" to 1L,
                "likeCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun openCreatorLiveRoom(creator: CreatorSpotlight, useBengali: Boolean): Result<String> {
        localStore?.let { return it.openCreatorLiveRoom(creator, useBengali) }
        return createLiveRoom(
            hostName = creator.name,
            title = if (useBengali) creator.vibeNoteBn else creator.vibeNoteEn,
            category = creator.category,
            coverKey = creator.coverKey
        )
    }

    suspend fun endLiveRoom(roomId: String): Result<Unit> {
        localStore?.let { return it.endLiveRoom(roomId) }
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            requireDb().collection("rooms").document(roomId).update(
                mapOf(
                    "status" to "ended",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendRoomReaction(roomId: String, senderName: String, emojiLabel: String): Result<Unit> {
        localStore?.let { return it.sendRoomReaction(roomId, senderName, emojiLabel) }
        val activeDb = requireDb()
        val roomPath = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            activeDb.collection("rooms").document(roomId).update(
                mapOf(
                    "likeCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val msgRef = activeDb.collection("rooms").document(roomId).collection("messages").document()
            msgRef.set(
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to senderName.trim().ifBlank { "Friend" }.take(60),
                    "text" to emojiLabel.trim().take(300),
                    "messageType" to "reaction",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomPath)
            Result.failure(e)
        }
    }

    suspend fun adjustViewerCount(roomId: String, delta: Long): Result<Unit> {
        localStore?.let { return it.adjustViewerCount(roomId, delta) }
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            requireDb().collection("rooms").document(roomId).update(
                mapOf(
                    "viewerCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRoomMessages(roomId: String): Flow<List<ChatMessage>> =
        localStore?.observeRoomMessages(roomId) ?: flow {
            val uid = requireUserId()
            val path = "rooms/$roomId/messages"
            emitAll(
                requireDb().collection("rooms").document(roomId).collection("messages")
                    .whereEqualTo("roomId", roomId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                            .takeLast(80)
                    }
                    .catch { error ->
                        logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                        throw error
                    }
            )
        }

    suspend fun sendRoomMessage(
        roomId: String,
        senderName: String,
        text: String,
        messageType: String = "chat"
    ): Result<Unit> {
        localStore?.let { return it.sendRoomMessage(roomId, senderName, text, messageType) }
        val msgRef = requireDb().collection("rooms").document(roomId).collection("messages").document()
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(300)
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            val safeType = if (messageType in setOf("chat", "reaction", "join")) messageType else "chat"
            msgRef.set(
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to senderName.trim().ifBlank { "Friend" }.take(60),
                    "text" to cleanText,
                    "messageType" to safeType,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    // --- 2B. Separate 1-on-1 Chat History ---

    fun observeChatThreads(): Flow<List<ChatThreadSummary>> =
        localStore?.observeChatThreads() ?: flowOf(emptyList())

    fun observeDirectMessages(peerId: String): Flow<List<DirectMessage>> =
        localStore?.observeDirectMessages(peerId) ?: flowOf(emptyList())

    fun sendDirectMessage(
        peerId: String,
        peerName: String,
        peerCoverKey: String,
        text: String
    ): Result<Unit> =
        localStore?.sendDirectMessage(peerId, peerName, peerCoverKey, text)
            ?: Result.failure(UnsupportedOperationException("Direct chat requires local store"))

    fun appendIncomingDirectReply(
        peerId: String,
        peerName: String,
        peerCoverKey: String,
        text: String
    ) {
        localStore?.appendIncomingDirectReply(peerId, peerName, peerCoverKey, text)
    }

    // --- 3. 1-on-1 Free Video Calls & WebRTC Signaling ---

    fun observeMyCalls(userId: String): Flow<List<VideoCall>> =
        localStore?.observeMyCalls() ?: flow {
            val uid = requireUserId()
            check(uid == userId)
            val path = "calls"
            emitAll(
                requireDb().collection("calls")
                    .whereArrayContains("participantUids", uid)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(VideoCall::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
                    .catch { error ->
                        logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                        throw error
                    }
            )
        }

    fun observeCall(callId: String): Flow<VideoCall?> =
        localStore?.observeCall(callId) ?: flow {
            val uid = requireUserId()
            val path = "calls/$callId"
            emitAll(
                requireDb().collection("calls").document(callId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObject(VideoCall::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        logStreamErrorIfActive(error, OperationType.GET, path, uid)
                        throw error
                    }
            )
        }

    suspend fun createDirectCall(
        callerName: String,
        calleeId: String,
        calleeName: String,
        calleeCoverKey: String = ""
    ): Result<String> {
        localStore?.let { return it.createDirectCall(callerName, calleeId, calleeName, calleeCoverKey) }
        val docRef = requireDb().collection("calls").document()
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to callerName.trim().ifBlank { "Caller" }.take(60),
                "calleeId" to calleeId.trim().take(128),
                "calleeName" to calleeName.trim().take(60),
                "callCode" to generateCode("CALL"),
                "participantUids" to if (calleeId.isBlank()) listOf(uid) else listOf(uid, calleeId),
                "status" to if (calleeId.isBlank()) "waiting" else "ringing",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinCallByCode(callCode: String, guestName: String): Result<String> {
        localStore?.let { return it.joinCallByCode(callCode, guestName) }
        val cleanCode = callCode.trim().uppercase()
        return try {
            val uid = requireUserId()
            require(cleanCode.length in 4..12) { "Enter a valid call code" }
            val querySnap = requireDb().collection("calls")
                .whereEqualTo("callCode", cleanCode)
                .whereEqualTo("status", "waiting")
                .get()
                .await()
            val doc = querySnap.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("No active waiting call found for code $cleanCode"))
            val call = doc.toObject(VideoCall::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid call session"))

            val updatedParticipants = listOf(call.callerId, uid).distinct().take(2)
            doc.reference.update(
                mapOf(
                    "calleeId" to uid,
                    "calleeName" to guestName.trim().ifBlank { "Friend" }.take(60),
                    "participantUids" to updatedParticipants,
                    "status" to "active",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(doc.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/code:$cleanCode")
            Result.failure(e)
        }
    }

    suspend fun updateCallOffer(callId: String, offerSdp: String): Result<Unit> {
        localStore?.let { return it.updateCallOffer(callId, offerSdp) }
        val path = "calls/$callId"
        return try {
            requireUserId()
            requireDb().collection("calls").document(callId).update(
                mapOf(
                    "offerSdp" to offerSdp.take(25000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun answerCall(callId: String, answerSdp: String? = null): Result<Unit> {
        localStore?.let { return it.answerCall(callId, answerSdp) }
        val path = "calls/$callId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "status" to "active",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!answerSdp.isNullOrBlank()) {
                payload["answerSdp"] = answerSdp.take(25000)
            }
            requireDb().collection("calls").document(callId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endCall(callId: String): Result<Unit> {
        localStore?.let { return it.endCall(callId) }
        val path = "calls/$callId"
        return try {
            requireUserId()
            requireDb().collection("calls").document(callId).update(
                mapOf(
                    "status" to "ended",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeIceCandidates(callId: String, currentUserId: String): Flow<List<IceCandidateRecord>> =
        localStore?.observeIceCandidates(callId) ?: flow {
            val uid = requireUserId()
            check(uid == currentUserId)
            val path = "calls/$callId/candidates"
            emitAll(
                requireDb().collection("calls").document(callId).collection("candidates")
                    .whereArrayContains("participantUids", uid)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(IceCandidateRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                        throw error
                    }
            )
        }

    suspend fun sendIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        localStore?.let { return it.sendIceCandidate(callId, participantUids, sdpMid, sdpMLineIndex, candidate) }
        val candRef = requireDb().collection("calls").document(callId).collection("candidates").document()
        return try {
            val uid = requireUserId()
            val safeParticipants = (participantUids + uid).distinct().take(2)
            candRef.set(
                mapOf(
                    "callId" to callId,
                    "senderId" to uid,
                    "participantUids" to safeParticipants,
                    "sdpMid" to sdpMid.take(64),
                    "sdpMLineIndex" to sdpMLineIndex.toLong(),
                    "candidate" to candidate.take(2000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, candRef.path)
            Result.failure(e)
        }
    }

    // --- 4. Safety: Block & Report ---

    suspend fun blockUser(targetUid: String): Result<Unit> {
        localStore?.let { return it.blockUser(targetUid) }
        val activeDb = requireDb()
        val uid = auth?.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            activeDb.collection("users").document(activeUid).update(
                mapOf(
                    "blockedUids" to FieldValue.arrayUnion(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetId: String, targetType: String, reason: String): Result<Unit> {
        localStore?.let { return it.submitReport(reason) }
        val docRef = requireDb().collection("reports").document()
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().take(200)
            require(cleanReason.isNotEmpty()) { "Reason cannot be empty" }
            val safeType = if (targetType in setOf("room", "user", "message")) targetType else "room"
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetId" to targetId.take(128),
                    "targetType" to safeType,
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth?.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    private fun generateCode(prefix: String): String {
        val digits = (100..999).random()
        return "$prefix$digits"
    }
}
