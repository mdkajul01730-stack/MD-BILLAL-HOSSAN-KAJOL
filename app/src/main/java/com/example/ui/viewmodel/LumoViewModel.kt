package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CommunityDirectoryData
import com.example.data.LumoRepository
import com.example.model.AppLanguage
import com.example.model.ChatMessage
import com.example.model.ChatThreadSummary
import com.example.model.CreatorSpotlight
import com.example.model.DirectMessage
import com.example.model.GiftSticker
import com.example.model.IceCandidateRecord
import com.example.model.LiveRoom
import com.example.model.PublicProfile
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.model.VideoCall
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LumoViewModel(
    private val repository: LumoRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String?
) : ViewModel() {

    val communitySpotlights: List<CreatorSpotlight> = CommunityDirectoryData.creators
    val isLocalMode: Boolean get() = repository.isLocalOnly

    val userAccountState: StateFlow<UiState<UserAccount?>> = repository.observeUserAccount(currentUserId)
        .asUiState("Error observing account")

    val myProfileState: StateFlow<UiState<PublicProfile?>> = repository.observeMyProfile(currentUserId)
        .asUiState("Error observing profile")

    val liveRoomsState: StateFlow<UiState<List<LiveRoom>>> = repository.observeLiveRooms()
        .asUiState("Error observing live rooms")

    val discoverableProfilesState: StateFlow<UiState<List<PublicProfile>>> = repository.observeDiscoverableProfiles()
        .asUiState("Error observing directory")

    val myCallsState: StateFlow<UiState<List<VideoCall>>> = repository.observeMyCalls(currentUserId)
        .asUiState("Error observing video calls")

    val chatThreadsState: StateFlow<UiState<List<ChatThreadSummary>>> = repository.observeChatThreads()
        .asUiState("Error observing chat history")

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    private val _activeCallId = MutableStateFlow<String?>(null)
    val activeCallId: StateFlow<String?> = _activeCallId.asStateFlow()

    private val _activeChatPeerId = MutableStateFlow<String?>(null)
    val activeChatPeerId: StateFlow<String?> = _activeChatPeerId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val activeRoomState: StateFlow<UiState<LiveRoom?>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId == null) flowOf(UiState.Success(null))
            else repository.observeRoom(roomId).map { UiState.Success(it) as UiState<LiveRoom?> }
                .catchFirestore("Error observing live room")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(null))

    val activeRoomMessagesState: StateFlow<UiState<List<ChatMessage>>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeRoomMessages(roomId).map { UiState.Success(it) as UiState<List<ChatMessage>> }
                .catchFirestore("Error observing chat messages")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val activeCallState: StateFlow<UiState<VideoCall?>> = _activeCallId
        .flatMapLatest { callId ->
            if (callId == null) flowOf(UiState.Success(null))
            else repository.observeCall(callId).map { UiState.Success(it) as UiState<VideoCall?> }
                .catchFirestore("Error observing video call")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(null))

    val activeIceCandidatesState: StateFlow<UiState<List<IceCandidateRecord>>> = _activeCallId
        .flatMapLatest { callId ->
            if (callId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeIceCandidates(callId, currentUserId)
                .map { UiState.Success(it) as UiState<List<IceCandidateRecord>> }
                .catchFirestore("Error observing ICE candidates")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val activeDirectMessagesState: StateFlow<UiState<List<DirectMessage>>> = _activeChatPeerId
        .flatMapLatest { peerId ->
            if (peerId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeDirectMessages(peerId).map { UiState.Success(it) as UiState<List<DirectMessage>> }
                .catchFirestore("Error observing direct chat")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    init {
        viewModelScope.launch {
            val result = repository.ensureUserInitialized(currentUserId, initialDisplayName, initialEmail)
            if (result.isFailure) {
                _statusBanner.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to initialize profile"
            }
        }
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    fun toggleLanguage(current: AppLanguage) {
        val next = if (current == AppLanguage.ENGLISH) "bn" else "en"
        viewModelScope.launch {
            repository.setLanguage(next).onFailure {
                _statusBanner.value = it.localizedMessage ?: "Language update failed"
            }
        }
    }

    fun currentDisplayName(): String {
        val profile = (myProfileState.value as? UiState.Success)?.data
        val account = (userAccountState.value as? UiState.Success)?.data
        return profile?.displayName?.ifBlank { null }
            ?: account?.displayName?.ifBlank { null }
            ?: initialDisplayName.ifBlank { "Creator" }
    }

    fun currentLanguage(): AppLanguage {
        val account = (userAccountState.value as? UiState.Success)?.data
        return AppLanguage.fromCode(account?.preferredLanguage)
    }

    // --- Live Room Actions ---

    fun startLiveStream(title: String, category: String, coverKey: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.createLiveRoom(
                hostName = currentDisplayName(),
                title = title,
                category = category,
                coverKey = coverKey
            )
            result.onSuccess { roomId ->
                _activeRoomId.value = roomId
                onCreated(roomId)
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not start live stream"
            }
        }
    }

    fun openCreatorLive(creator: CreatorSpotlight, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            val useBengali = currentLanguage() == AppLanguage.BENGALI
            val result = repository.openCreatorLiveRoom(creator, useBengali)
            result.onSuccess { roomId ->
                _activeRoomId.value = roomId
                repository.sendRoomMessage(
                    roomId,
                    currentDisplayName(),
                    if (useBengali) "লাইভে যুক্ত হয়েছেন!" else "Joined the live!",
                    "join"
                )
                onOpened(roomId)
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not open creator live"
            }
        }
    }

    fun enterLiveRoom(roomId: String, isHost: Boolean) {
        _activeRoomId.value = roomId
        if (!isHost) {
            viewModelScope.launch {
                repository.adjustViewerCount(roomId, 1L)
                repository.sendRoomMessage(roomId, currentDisplayName(), "Joined the live room!", "join")
            }
        }
    }

    fun leaveLiveRoom(roomId: String, isHost: Boolean) {
        viewModelScope.launch {
            if (isHost) {
                repository.endLiveRoom(roomId)
            } else {
                repository.adjustViewerCount(roomId, -1L)
            }
            if (_activeRoomId.value == roomId) {
                _activeRoomId.value = null
            }
        }
    }

    fun sendLiveChat(roomId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendRoomMessage(roomId, currentDisplayName(), text, "chat").onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to send message"
            }
        }
    }

    fun sendLiveCommunityPulse(roomId: String, senderName: String, text: String) {
        viewModelScope.launch {
            repository.sendRoomMessage(roomId, senderName, text, "chat")
        }
    }

    fun sendFreeReaction(roomId: String, reactionText: String) {
        viewModelScope.launch {
            repository.sendRoomReaction(roomId, currentDisplayName(), reactionText).onFailure {
                _statusBanner.value = it.localizedMessage ?: "Reaction failed"
            }
        }
    }

    fun sendLiveGift(roomId: String, hostName: String, gift: GiftSticker, comboCount: Int) {
        val lang = currentLanguage()
        val giftTitle = if (lang == AppLanguage.BENGALI) gift.nameBn else gift.nameEn
        val label = if (lang == AppLanguage.BENGALI) {
            "🎁 ফ্রি গিভ পাঠিয়েছেন: ${gift.emoji} $giftTitle x$comboCount"
        } else {
            "🎁 Sent Free Gift: ${gift.emoji} $giftTitle x$comboCount"
        }
        viewModelScope.launch {
            repository.sendRoomReaction(roomId, currentDisplayName(), label)
                .onSuccess {
                    _statusBanner.value = if (lang == AppLanguage.BENGALI) {
                        "$hostName-কে ${gift.emoji} $giftTitle x$comboCount ফ্রি গিভ পাঠানো হয়েছে!"
                    } else {
                        "Sent ${gift.emoji} $giftTitle x$comboCount free gift to $hostName!"
                    }
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Gift failed"
                }
        }
    }

    fun sendGiftToPerson(
        peerId: String,
        peerName: String,
        peerCoverKey: String,
        gift: GiftSticker,
        comboCount: Int
    ) {
        val lang = currentLanguage()
        val giftTitle = if (lang == AppLanguage.BENGALI) gift.nameBn else gift.nameEn
        val giftMessage = if (lang == AppLanguage.BENGALI) {
            "🎁 ফ্রি গিভ: ${gift.emoji} $giftTitle (x$comboCount) • ১০০% ফ্রি"
        } else {
            "🎁 Free Gift: ${gift.emoji} $giftTitle (x$comboCount) • 100% Free"
        }
        viewModelScope.launch {
            if (repository.isLocalOnly) {
                repository.sendDirectMessage(peerId, peerName, peerCoverKey, giftMessage)
                    .onSuccess {
                        _statusBanner.value = if (lang == AppLanguage.BENGALI) {
                            "$peerName-কে ${gift.emoji} $giftTitle x$comboCount ফ্রি গিভ পাঠানো হয়েছে!"
                        } else {
                            "Sent ${gift.emoji} $giftTitle x$comboCount free gift to $peerName!"
                        }
                        val myName = currentDisplayName()
                        viewModelScope.launch {
                            delay(950)
                            val thanks = if (lang == AppLanguage.BENGALI) {
                                "অসংখ্য ধন্যবাদ $myName! ${gift.emoji} $giftTitle গিভটি পেয়ে অনেক ভালো লাগলো ❤️🙏"
                            } else {
                                "Thank you so much $myName for the ${gift.emoji} $giftTitle gift! ❤️🙏"
                            }
                            repository.appendIncomingDirectReply(peerId, peerName, peerCoverKey, thanks)
                        }
                    }
            } else {
                _statusBanner.value = "Sent ${gift.emoji} $giftTitle x$comboCount to $peerName!"
            }
        }
    }

    // --- 1-on-1 Direct Chat Actions ---

    fun openDirectChat(peerId: String) {
        _activeChatPeerId.value = peerId
    }

    fun closeDirectChat() {
        _activeChatPeerId.value = null
    }

    fun sendDirectMessage(
        peerId: String,
        peerName: String,
        peerCoverKey: String,
        text: String
    ) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendDirectMessage(peerId, peerName, peerCoverKey, text)
                .onSuccess {
                    // Schedule friendly creator reply in local mode so 1-on-1 chat feels responsive
                    if (repository.isLocalOnly) {
                        val lang = currentLanguage()
                        val myName = currentDisplayName()
                        val trimmed = text.trim()
                        viewModelScope.launch {
                            delay(950)
                            val reply = buildCreatorReply(peerName, myName, trimmed, lang)
                            repository.appendIncomingDirectReply(peerId, peerName, peerCoverKey, reply)
                        }
                    }
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to send message"
                }
        }
    }

    private fun buildCreatorReply(
        creatorName: String,
        userName: String,
        userMessage: String,
        lang: AppLanguage
    ): String {
        val lower = userMessage.lowercase()
        val firstCreator = creatorName.substringBefore(" ")
        return if (lang == AppLanguage.BENGALI) {
            when {
                lower.contains("call") || lower.contains("কল") ->
                    "হ্যাঁ $userName! উপরের ভিডিও কল বাটনে ট্যাপ করুন, আমি রিসিভ করছি 📹"
                lower.contains("live") || lower.contains("লাইভ") ->
                    "আমি এখন লাইভে আছি! চাইলে আমার লাইভ রুমে জয়েন করতে পারেন ✨"
                lower.contains("hi") || lower.contains("hello") || lower.contains("হ্যালো") || lower.contains("সালাম") ->
                    "হ্যালো $userName! কেমন আছেন? কথা বলতে ভালো লাগছে 😊"
                else ->
                    "ধন্যবাদ $userName! আমি $firstCreator — ফ্রি চ্যাট বা ভিডিও কলে যুক্ত থাকতে পারেন 💬"
            }
        } else {
            when {
                lower.contains("call") ->
                    "Sure $userName! Tap the Video Call button above and I'll pick right up 📹"
                lower.contains("live") ->
                    "I'm live right now! Tap Live above to watch and hang out ✨"
                lower.contains("hi") || lower.contains("hello") || lower.contains("hey") ->
                    "Hey $userName! So nice to hear from you — how's your day going? 😊"
                else ->
                    "Thanks for messaging, $userName! Let's chat anytime or hop on a free video call 💬"
            }
        }
    }

    // --- 1-on-1 Video Call Actions ---

    fun startCallToCreator(creator: CreatorSpotlight, onCreated: (String) -> Unit) {
        startCallToUser(
            calleeId = "spot_user_${creator.id}",
            calleeName = creator.name,
            calleeCoverKey = creator.coverKey,
            onCreated = onCreated
        )
    }

    fun startCallToUser(
        calleeId: String,
        calleeName: String,
        calleeCoverKey: String = "",
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createDirectCall(currentDisplayName(), calleeId, calleeName, calleeCoverKey)
            result.onSuccess { callId ->
                _activeCallId.value = callId
                onCreated(callId)
                // Auto-answer local / community creator calls after brief ring so calls pick up reliably
                if (calleeId.isNotBlank() && (repository.isLocalOnly || calleeId.startsWith("spot_"))) {
                    viewModelScope.launch {
                        delay(1800)
                        repository.answerCall(callId)
                    }
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Unable to place video call"
            }
        }
    }

    fun createWaitingCallRoom(onCreated: (String) -> Unit) {
        startCallToUser("", "", "", onCreated)
    }

    fun joinCallWithCode(code: String, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.joinCallByCode(code, currentDisplayName())
            result.onSuccess { callId ->
                _activeCallId.value = callId
                onJoined(callId)
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Invalid or expired call code"
            }
        }
    }

    fun acceptIncomingCall(callId: String, onAccepted: (String) -> Unit) {
        _activeCallId.value = callId
        viewModelScope.launch {
            repository.answerCall(callId).onSuccess {
                onAccepted(callId)
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Could not answer call"
            }
        }
    }

    fun declineOrEndCall(callId: String) {
        viewModelScope.launch {
            repository.endCall(callId)
            if (_activeCallId.value == callId) {
                _activeCallId.value = null
            }
        }
    }

    fun clearActiveCallSelection() {
        _activeCallId.value = null
    }

    fun publishOfferSdp(callId: String, sdp: String) {
        viewModelScope.launch {
            repository.updateCallOffer(callId, sdp)
        }
    }

    fun publishAnswerSdp(callId: String, sdp: String) {
        viewModelScope.launch {
            repository.answerCall(callId, sdp)
        }
    }

    fun publishIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ) {
        viewModelScope.launch {
            repository.sendIceCandidate(callId, participantUids, sdpMid, sdpMLineIndex, candidate)
        }
    }

    // --- Profile & Safety Actions ---

    fun updateProfilePhoto(uri: Uri, savedMessage: String) {
        viewModelScope.launch {
            repository.saveProfilePhoto(uri)
                .onSuccess { _statusBanner.value = savedMessage }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save photo" }
        }
    }

    fun clearProfilePhoto(savedMessage: String) {
        viewModelScope.launch {
            repository.clearProfilePhoto()
                .onSuccess { _statusBanner.value = savedMessage }
        }
    }

    fun saveProfile(
        displayName: String,
        bio: String,
        country: String,
        category: String,
        avatarKey: String,
        discoverable: Boolean,
        online: Boolean,
        savedMessage: String
    ) {
        viewModelScope.launch {
            repository.updateProfile(displayName, bio, country, category, avatarKey, discoverable, online)
                .onSuccess { _statusBanner.value = savedMessage }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save profile" }
        }
    }

    fun blockUser(targetUid: String) {
        viewModelScope.launch {
            repository.blockUser(targetUid)
                .onSuccess { _statusBanner.value = "User blocked" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to block user" }
        }
    }

    fun reportContent(targetId: String, targetType: String, reason: String) {
        viewModelScope.launch {
            repository.submitReport(targetId, targetType, reason)
                .onSuccess { _statusBanner.value = "Report submitted. Thank you for keeping LumoLive safe." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to submit report" }
        }
    }

    fun prepareSignOut() {
        viewModelScope.launch {
            repository.setOnlineStatus(false)
            repository.signOutLocal()
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catchFirestore(fallbackMessage)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private fun <T> Flow<UiState<T>>.catchFirestore(fallbackMessage: String): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, fallbackMessage, rootError)
            emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
        }

    private companion object {
        const val TAG = "LumoViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
