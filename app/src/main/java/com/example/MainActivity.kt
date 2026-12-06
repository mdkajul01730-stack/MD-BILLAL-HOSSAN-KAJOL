package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LumoRepository
import com.example.model.AppLanguage
import com.example.model.UiState
import com.example.model.stringsFor
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.FreeBadge
import com.example.ui.components.GoLiveDialog
import com.example.ui.components.IncomingCallBanner
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.LiveRoomScreen
import com.example.ui.screens.PeopleCallScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.VideoCallScreen
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.LumoLiveTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.VioletSecondary
import com.example.ui.viewmodel.LumoViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class LumoTab {
    LIVE, CALLS, PROFILE
}

private sealed interface LumoDestination {
    data object Home : LumoDestination
    data class LiveRoom(val roomId: String) : LumoDestination
    data class VideoCallRoom(val callId: String) : LumoDestination
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LumoLiveTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth? = null) {
    val context = LocalContext.current
    val firebaseReady = remember(context, auth) {
        auth != null || FirebaseApp.getApps(context).isNotEmpty()
    }
    val activeAuth = remember(firebaseReady, auth) {
        if (!firebaseReady) null else auth ?: runCatching { Firebase.auth }.getOrNull()
    }
    var currentUser by remember(activeAuth) { mutableStateOf(activeAuth?.currentUser) }
    var localModeActive by remember { mutableStateOf(false) }

    if (activeAuth != null) {
        DisposableEffect(activeAuth) {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                currentUser = firebaseAuth.currentUser
            }
            activeAuth.addAuthStateListener(listener)
            onDispose { activeAuth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                AuthenticatedLumoApp(
                    userId = user.uid,
                    initialDisplayName = user.displayName ?: "Creator",
                    initialEmail = user.email,
                    isLocalMode = false,
                    onExitLocalMode = {}
                )
            }
        }

        localModeActive -> {
            key("local_guest") {
                AuthenticatedLumoApp(
                    userId = "local_guest",
                    initialDisplayName = "Creator",
                    initialEmail = null,
                    isLocalMode = true,
                    onExitLocalMode = { localModeActive = false }
                )
            }
        }

        else -> {
            AuthScreen(
                onAuthSuccess = { currentUser = activeAuth?.currentUser },
                isFirebaseConfigured = firebaseReady && activeAuth != null,
                onContinueLocal = { localModeActive = true }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedLumoApp(
    userId: String,
    initialDisplayName: String,
    initialEmail: String?,
    isLocalMode: Boolean,
    onExitLocalMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { runCatching { CredentialManager.create(context) }.getOrNull() }

    val viewModel: LumoViewModel = viewModel(
        key = "${userId}_$isLocalMode",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val repository = if (isLocalMode) {
                    LumoRepository.local()
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    LumoRepository(FirebaseFirestore.getInstance(databaseId))
                }
                LumoViewModel(
                    repository = repository,
                    currentUserId = userId,
                    initialDisplayName = initialDisplayName,
                    initialEmail = initialEmail
                )
            }
        }
    )

    val accountState by viewModel.userAccountState.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val roomsState by viewModel.liveRoomsState.collectAsStateWithLifecycle()
    val profilesState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()
    val myCallsState by viewModel.myCallsState.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val activeRoomState by viewModel.activeRoomState.collectAsStateWithLifecycle()
    val activeRoomMessagesState by viewModel.activeRoomMessagesState.collectAsStateWithLifecycle()
    val activeCallState by viewModel.activeCallState.collectAsStateWithLifecycle()
    val activeIceState by viewModel.activeIceCandidatesState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val account = (accountState as? UiState.Success)?.data
    val myProfile = (myProfileState as? UiState.Success)?.data
    val language = AppLanguage.fromCode(account?.preferredLanguage)
    val copy = stringsFor(language)
    val blockedUids = remember(account?.blockedUids) { account?.blockedUids?.toSet() ?: emptySet() }

    var activeTab by remember { mutableStateOf(LumoTab.LIVE) }
    var destination by remember { mutableStateOf<LumoDestination>(LumoDestination.Home) }
    var showGoLiveDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val incomingCall = remember(myCallsState, destination, blockedUids) {
        val calls = (myCallsState as? UiState.Success)?.data ?: emptyList()
        calls.firstOrNull { call ->
            call.status == "ringing" &&
                call.calleeId == userId &&
                call.callerId !in blockedUids &&
                destination !is LumoDestination.VideoCallRoom
        }
    }

    when (val dest = destination) {
        is LumoDestination.LiveRoom -> {
            LiveRoomScreen(
                roomId = dest.roomId,
                currentUserId = userId,
                copy = copy,
                roomState = activeRoomState,
                messagesState = activeRoomMessagesState,
                onSendMessage = { text -> viewModel.sendLiveChat(dest.roomId, text) },
                onSendReaction = { emoji -> viewModel.sendFreeReaction(dest.roomId, emoji) },
                onReportRoom = { targetId, reason -> viewModel.reportContent(targetId, "room", reason) },
                onBlockHost = { hostUid -> viewModel.blockUser(hostUid) },
                onLeaveRoom = { isHost ->
                    viewModel.leaveLiveRoom(dest.roomId, isHost)
                    destination = LumoDestination.Home
                }
            )
            return
        }

        is LumoDestination.VideoCallRoom -> {
            VideoCallScreen(
                callId = dest.callId,
                currentUserId = userId,
                copy = copy,
                callState = activeCallState,
                iceCandidatesState = activeIceState,
                onPublishOffer = { sdp -> viewModel.publishOfferSdp(dest.callId, sdp) },
                onPublishAnswer = { sdp -> viewModel.publishAnswerSdp(dest.callId, sdp) },
                onPublishIceCandidate = { participants, sdpMid, mLineIndex, cand ->
                    viewModel.publishIceCandidate(dest.callId, participants, sdpMid, mLineIndex, cand)
                },
                onShowMessage = { msg -> viewModel.showStatus(msg) },
                onEndCall = {
                    viewModel.declineOrEndCall(dest.callId)
                    destination = LumoDestination.Home
                },
                onCallEndedRemotely = {
                    viewModel.clearActiveCallSelection()
                    destination = LumoDestination.Home
                }
            )
            return
        }

        LumoDestination.Home -> Unit
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.size(16.dp))
                    LumoTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { activeTab = tab },
                            icon = { TabIcon(tab = tab, selected = selected) },
                            label = { Text(tabLabel(tab, copy)) }
                        )
                    }
                }
            }

            Scaffold(
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(CoralPrimary, VioletSecondary))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Videocam,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = "LumoLive",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            FreeBadge(copy.freeBadge)
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = ObsidianSurfaceHigh,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.toggleLanguage(language) }
                                    .testTag("topbar_language_toggle")
                            ) {
                                Text(
                                    text = if (language == AppLanguage.ENGLISH) "বাংলা" else "EN",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    )
                },
                floatingActionButton = {
                    if (activeTab == LumoTab.LIVE) {
                        ExtendedFloatingActionButton(
                            onClick = { showGoLiveDialog = true },
                            containerColor = CoralPrimary,
                            contentColor = Color.White,
                            icon = { Icon(Icons.Filled.VideoCall, contentDescription = null) },
                            text = { Text(copy.goLive, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("fab_go_live")
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(containerColor = ObsidianSurface) {
                            LumoTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = { TabIcon(tab = tab, selected = selected) },
                                    label = { Text(tabLabel(tab, copy)) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (incomingCall != null) {
                        IncomingCallBanner(
                            call = incomingCall,
                            copy = copy,
                            onAccept = {
                                viewModel.acceptIncomingCall(incomingCall.id) { callId ->
                                    destination = LumoDestination.VideoCallRoom(callId)
                                }
                            },
                            onDecline = { viewModel.declineOrEndCall(incomingCall.id) }
                        )
                    }

                    when (activeTab) {
                        LumoTab.LIVE -> DiscoverScreen(
                            copy = copy,
                            language = language,
                            selectedCategory = selectedCategory,
                            spotlights = viewModel.communitySpotlights,
                            roomsState = roomsState,
                            blockedUids = blockedUids,
                            onSelectCategory = viewModel::selectCategory,
                            onOpenLiveRoom = { room ->
                                val isHost = room.hostId == userId
                                viewModel.enterLiveRoom(room.id, isHost)
                                destination = LumoDestination.LiveRoom(room.id)
                            },
                            onStartThemedLive = { title, category, coverKey ->
                                viewModel.startLiveStream(title, category, coverKey) { roomId ->
                                    destination = LumoDestination.LiveRoom(roomId)
                                }
                            },
                            onOpenGoLiveDialog = { showGoLiveDialog = true }
                        )

                        LumoTab.CALLS -> PeopleCallScreen(
                            copy = copy,
                            language = language,
                            currentUserId = userId,
                            profilesState = profilesState,
                            spotlights = viewModel.communitySpotlights,
                            blockedUids = blockedUids,
                            onCallUser = { person ->
                                viewModel.startCallToUser(person.userId, person.displayName) { callId ->
                                    destination = LumoDestination.VideoCallRoom(callId)
                                }
                            },
                            onCreateCallCode = {
                                viewModel.createWaitingCallRoom { callId ->
                                    destination = LumoDestination.VideoCallRoom(callId)
                                }
                            },
                            onJoinCallByCode = { code ->
                                viewModel.joinCallWithCode(code) { callId ->
                                    destination = LumoDestination.VideoCallRoom(callId)
                                }
                            },
                            onOpenCreatorLounge = { creator ->
                                viewModel.startLiveStream(
                                    "${creator.name} • ${creator.category}",
                                    creator.category,
                                    creator.coverKey
                                ) { roomId ->
                                    destination = LumoDestination.LiveRoom(roomId)
                                }
                            },
                            onReportUser = { targetUid, reason ->
                                viewModel.reportContent(targetUid, "user", reason)
                            },
                            onBlockUser = viewModel::blockUser
                        )

                        LumoTab.PROFILE -> ProfileScreen(
                            copy = copy,
                            language = language,
                            profileState = myProfileState,
                            onToggleLanguage = { viewModel.toggleLanguage(language) },
                            onSaveProfile = { name, bio, country, cat, avatarKey, discoverable, online ->
                                viewModel.saveProfile(
                                    displayName = name,
                                    bio = bio,
                                    country = country,
                                    category = cat,
                                    avatarKey = avatarKey,
                                    discoverable = discoverable,
                                    online = online,
                                    savedMessage = copy.profileSaved
                                )
                            },
                            onSignOut = {
                                viewModel.prepareSignOut()
                                if (isLocalMode) {
                                    onExitLocalMode()
                                } else {
                                    signOut(credentialManager, scope)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showGoLiveDialog) {
        GoLiveDialog(
            copy = copy,
            defaultCoverKey = myProfile?.avatarKey ?: "south_asian",
            onDismiss = { showGoLiveDialog = false },
            onStartLive = { title, category, coverKey ->
                showGoLiveDialog = false
                viewModel.startLiveStream(title, category, coverKey) { roomId ->
                    destination = LumoDestination.LiveRoom(roomId)
                }
            }
        )
    }
}

@Composable
private fun TabIcon(tab: LumoTab, selected: Boolean) {
    val icon = when (tab) {
        LumoTab.LIVE -> if (selected) Icons.Filled.LiveTv else Icons.Outlined.LiveTv
        LumoTab.CALLS -> if (selected) Icons.Filled.Videocam else Icons.Outlined.Videocam
        LumoTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
    }
    Icon(imageVector = icon, contentDescription = null)
}

private fun tabLabel(tab: LumoTab, copy: com.example.model.LumoCopy): String = when (tab) {
    LumoTab.LIVE -> copy.navLive
    LumoTab.CALLS -> copy.navCalls
    LumoTab.PROFILE -> copy.navProfile
}
