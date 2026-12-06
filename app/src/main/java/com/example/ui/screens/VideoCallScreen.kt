package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.CommunityDirectoryData
import com.example.model.AppLanguage
import com.example.model.GiftSticker
import com.example.model.IceCandidateRecord
import com.example.model.LumoCopy
import com.example.model.UiState
import com.example.model.VideoCall
import com.example.rtc.WebRtcCallClient
import com.example.ui.components.FreeBadge
import com.example.ui.components.FreeGiftPickerSheet
import com.example.ui.components.GiftBurstEvent
import com.example.ui.components.GiftCelebrationOverlay
import com.example.ui.components.coverDrawableForKey
import com.example.ui.theme.AquaFreeAccent
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.VioletSecondary
import kotlinx.coroutines.delay
import org.webrtc.PeerConnection
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@Composable
fun VideoCallScreen(
    callId: String,
    currentUserId: String,
    currentDisplayName: String,
    language: AppLanguage,
    copy: LumoCopy,
    callState: UiState<VideoCall?>,
    iceCandidatesState: UiState<List<IceCandidateRecord>>,
    onPublishOffer: (String) -> Unit,
    onPublishAnswer: (String) -> Unit,
    onPublishIceCandidate: (participantUids: List<String>, sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit,
    onSendGift: (peerId: String, peerName: String, coverKey: String, gift: GiftSticker, comboCount: Int) -> Unit,
    onShowMessage: (String) -> Unit,
    onEndCall: () -> Unit,
    onCallEndedRemotely: () -> Unit
) {
    val context = LocalContext.current
    val call = (callState as? UiState.Success)?.data
    val iceCandidates = (iceCandidatesState as? UiState.Success)?.data ?: emptyList()

    var hasCamMicPerms by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCamMicPerms = grants[Manifest.permission.CAMERA] == true &&
            grants[Manifest.permission.RECORD_AUDIO] == true
    }

    var isMicOn by remember { mutableStateOf(true) }
    var isCamOn by remember { mutableStateOf(true) }
    var isSpeakerOn by remember { mutableStateOf(true) }
    var peerState by remember { mutableStateOf(PeerConnection.PeerConnectionState.NEW) }
    var offerSent by remember { mutableStateOf(false) }
    var answerSent by remember { mutableStateOf(false) }
    var remoteAnswerHandled by remember { mutableStateOf(false) }
    val appliedRemoteCandidateIds = remember { mutableSetOf<String>() }
    var elapsedSeconds by remember(callId) { mutableIntStateOf(0) }
    var showGiftSheet by remember { mutableStateOf(false) }
    var activeGiftBurst by remember { mutableStateOf<GiftBurstEvent?>(null) }

    LaunchedEffect(activeGiftBurst?.id) {
        if (activeGiftBurst != null) {
            delay(2500)
            activeGiftBurst = null
        }
    }

    LaunchedEffect(call?.status) {
        if (call?.status == "ended") {
            onCallEndedRemotely()
        }
    }

    LaunchedEffect(call?.status, peerState) {
        if (call?.status == "active" || peerState == PeerConnection.PeerConnectionState.CONNECTED) {
            while (true) {
                delay(1000)
                elapsedSeconds++
            }
        }
    }

    LaunchedEffect(isSpeakerOn) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        audioManager?.isSpeakerphoneOn = isSpeakerOn
    }

    BackHandler {
        onEndCall()
    }

    val isCaller = call?.callerId == currentUserId
    val participantUids = call?.participantUids ?: listOf(currentUserId)
    val peerDisplayName = if (isCaller) {
        call?.calleeName?.ifBlank { null } ?: copy.callWaitingTitle
    } else {
        call?.callerName ?: "Friend"
    }
    val resolvedRemoteCoverKey = remember(call?.calleeCoverKey, call?.calleeId, call?.calleeName) {
        val fromCall = call?.calleeCoverKey?.takeIf { it.isNotBlank() }
        fromCall ?: CommunityDirectoryData.findCreator(call?.calleeId ?: "")?.coverKey
            ?: CommunityDirectoryData.findCreator(call?.calleeName ?: "")?.coverKey
            ?: "south_asian"
    }

    val rtcClient = remember(callId, hasCamMicPerms) {
        if (!hasCamMicPerms) null
        else WebRtcCallClient(
            context = context,
            onLocalOfferCreated = { sdp -> onPublishOffer(sdp) },
            onLocalAnswerCreated = { sdp -> onPublishAnswer(sdp) },
            onIceCandidateGenerated = { ice ->
                onPublishIceCandidate(
                    participantUids,
                    ice.sdpMid ?: "0",
                    ice.sdpMLineIndex,
                    ice.sdp
                )
            },
            onConnectionStateChanged = { state -> peerState = state }
        )
    }

    val localRenderer = remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    val remoteRenderer = remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(rtcClient) {
        onDispose {
            localRenderer.value?.release()
            remoteRenderer.value?.release()
            rtcClient?.release()
        }
    }

    // Drive SDP offer/answer handshake over Firestore
    LaunchedEffect(rtcClient, call?.offerSdp, call?.answerSdp, call?.status) {
        val client = rtcClient ?: return@LaunchedEffect
        val activeCall = call ?: return@LaunchedEffect

        if (isCaller && activeCall.offerSdp.isNullOrBlank() && !offerSent) {
            offerSent = true
            client.createOffer()
        } else if (!isCaller && !activeCall.offerSdp.isNullOrBlank() && activeCall.answerSdp.isNullOrBlank() && !answerSent) {
            answerSent = true
            client.handleRemoteOfferAndCreateAnswer(activeCall.offerSdp)
        } else if (isCaller && !activeCall.answerSdp.isNullOrBlank() && !remoteAnswerHandled) {
            remoteAnswerHandled = true
            client.handleRemoteAnswer(activeCall.answerSdp)
        }
    }

    LaunchedEffect(rtcClient, iceCandidates) {
        val client = rtcClient ?: return@LaunchedEffect
        iceCandidates
            .filter { it.senderId != currentUserId && it.id !in appliedRemoteCandidateIds }
            .forEach { cand ->
                appliedRemoteCandidateIds.add(cand.id)
                client.addRemoteIceCandidate(cand.sdpMid, cand.sdpMLineIndex.toInt(), cand.candidate)
            }
    }

    val isRemoteWebRtcConnected = peerState == PeerConnection.PeerConnectionState.CONNECTED
    val isCreatorCallActive = call?.status == "active" && !isRemoteWebRtcConnected
    val isRingingCreator = call?.status == "ringing" && !isRemoteWebRtcConnected

    val motionTransition = rememberInfiniteTransition(label = "call_motion")
    val videoZoom by motionTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "video_zoom"
    )
    val ringPulse by motionTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "ring_pulse"
    )
    val voiceBar1 by motionTransition.animateFloat(0.3f, 1f, infiniteRepeatable(tween(340), RepeatMode.Reverse), "vb1")
    val voiceBar2 by motionTransition.animateFloat(1f, 0.35f, infiniteRepeatable(tween(430), RepeatMode.Reverse), "vb2")
    val voiceBar3 by motionTransition.animateFloat(0.4f, 0.95f, infiniteRepeatable(tween(290), RepeatMode.Reverse), "vb3")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // 1. Remote Video Stage
        if (isCreatorCallActive) {
            // Creator answered! Full-screen animated HD creator feed
            Image(
                painter = painterResource(id = coverDrawableForKey(resolvedRemoteCoverKey)),
                contentDescription = peerDisplayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = videoZoom
                        scaleY = videoZoom
                    }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.55f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.8f)
                            )
                        )
                    )
            )
        } else if (hasCamMicPerms && rtcClient != null) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(rtcClient.eglContext, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        setEnableHardwareScaler(true)
                        remoteRenderer.value = this
                        rtcClient.initialize(localRenderer.value, this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = coverDrawableForKey(resolvedRemoteCoverKey)),
                contentDescription = peerDisplayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.35f)
            )
        }

        // 2. Local Preview (full screen when waiting/ringing, PiP top-right when connected/active)
        if (hasCamMicPerms && rtcClient != null && isCamOn) {
            val usePip = isRemoteWebRtcConnected || isCreatorCallActive
            val localModifier = if (usePip) {
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 84.dp, end = 16.dp)
                    .size(width = 114.dp, height = 164.dp)
                    .clip(RoundedCornerShape(20.dp))
            } else {
                Modifier.fillMaxSize()
            }

            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(rtcClient.eglContext, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        setMirror(true)
                        setEnableHardwareScaler(true)
                        setZOrderMediaOverlay(true)
                        localRenderer.value = this
                        rtcClient.initialize(this, remoteRenderer.value)
                    }
                },
                modifier = localModifier
            )
        }

        // 3. Ringing Center Stage or Camera Permission Prompt
        if (isRingingCreator) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .graphicsLayer {
                                scaleX = ringPulse
                                scaleY = ringPulse
                            }
                            .clip(CircleShape)
                            .background(CoralPrimary.copy(alpha = 0.25f))
                    )
                    Image(
                        painter = painterResource(id = coverDrawableForKey(resolvedRemoteCoverKey)),
                        contentDescription = peerDisplayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                    )
                }
                Text(
                    text = peerDisplayName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Surface(
                    shape = CircleShape,
                    color = ObsidianBg.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, AquaFreeAccent.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = copy.callingStatus,
                        style = MaterialTheme.typography.labelLarge,
                        color = AquaFreeAccent,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        } else if (!hasCamMicPerms && !isCreatorCallActive) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(CoralPrimary, VioletSecondary))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                }
                Text(copy.cameraPermTitle, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text(copy.cameraPermDesc, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                Button(
                    onClick = {
                        permissionLauncher.launch(
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                    modifier = Modifier.testTag("video_call_grant_perms_button")
                ) {
                    Text(copy.allowCameraMic)
                }
            }
        }

        // Compact Camera Permission Pill when Creator is already live & user hasn't granted cam yet
        if (isCreatorCallActive && !hasCamMicPerms) {
            Surface(
                shape = CircleShape,
                color = ObsidianBg.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, CoralPrimary),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 84.dp, end = 16.dp)
                    .clip(CircleShape)
                    .clickable {
                        permissionLauncher.launch(
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                        )
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, tint = CoralPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(copy.allowCameraMic, style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }

        // 4. Top Call Status Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianBg.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = coverDrawableForKey(resolvedRemoteCoverKey)),
                            contentDescription = peerDisplayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                        )
                        Column {
                            Text(
                                text = peerDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            val isActive = isRemoteWebRtcConnected || isCreatorCallActive
                            val timerStr = "%02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60)
                            val statusLabel = when {
                                isActive -> "${copy.connectedStatus} • $timerStr"
                                call?.status == "waiting" -> copy.callWaitingTitle
                                else -> copy.callingStatus
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isActive) {
                                    listOf(voiceBar1, voiceBar2, voiceBar3).forEach { bar ->
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height((10 * bar).dp.coerceAtLeast(3.dp))
                                                .clip(CircleShape)
                                                .background(AquaFreeAccent)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(2.dp))
                                }
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AquaFreeAccent
                                )
                            }
                        }
                    }
                }
                FreeBadge(copy.freeBadge)
            }

            if (call != null && call.callCode.isNotBlank() && call.status == "waiting") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianSurfaceHigh.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, AquaFreeAccent),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Call Code", call.callCode))
                            onShowMessage(copy.codeCopied)
                        }
                        .testTag("copy_call_code_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(copy.callCodeShareHint, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                            Text(call.callCode, style = MaterialTheme.typography.headlineMedium, color = AquaFreeAccent, fontWeight = FontWeight.Bold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = copy.copyCode, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(copy.copyCode, style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                }
            }
        }

        // Gift Celebration Overlay
        GiftCelebrationOverlay(
            burst = activeGiftBurst,
            language = language,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp)
        )

        // 5. Bottom Controls Dock
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 20.dp),
            shape = RoundedCornerShape(32.dp),
            color = ObsidianBg.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        isMicOn = !isMicOn
                        rtcClient?.setMicEnabled(isMicOn)
                    },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (isMicOn) ObsidianSurfaceHigh else CoralPrimary)
                ) {
                    Icon(
                        imageVector = if (isMicOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                        contentDescription = "Mic",
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = {
                        isCamOn = !isCamOn
                        rtcClient?.setVideoEnabled(isCamOn)
                    },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (isCamOn) ObsidianSurfaceHigh else CoralPrimary)
                ) {
                    Icon(
                        imageVector = if (isCamOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                        contentDescription = "Camera",
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = { rtcClient?.switchCamera() },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(ObsidianSurfaceHigh)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cameraswitch,
                        contentDescription = "Flip Camera",
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = { isSpeakerOn = !isSpeakerOn },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (isSpeakerOn) VioletSecondary else ObsidianSurfaceHigh)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Speaker",
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = { showGiftSheet = true },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(CoralPrimary, VioletSecondary)))
                        .testTag("video_call_gift_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CardGiftcard,
                        contentDescription = copy.sendGiftLabel,
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = onEndCall,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE11D48))
                        .testTag("end_video_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "End Call",
                        tint = Color.White
                    )
                }
            }
        }
    }

    if (showGiftSheet) {
        val rawPeerId = if (isCaller) call?.calleeId.orEmpty() else call?.callerId.orEmpty()
        val peerId = rawPeerId.removePrefix("spot_user_").ifBlank { peerDisplayName }
        FreeGiftPickerSheet(
            recipientName = peerDisplayName,
            language = language,
            onDismiss = { showGiftSheet = false },
            onSendGift = { gift, combo ->
                activeGiftBurst = GiftBurstEvent(
                    id = System.currentTimeMillis(),
                    senderName = currentDisplayName,
                    recipientName = peerDisplayName,
                    gift = gift,
                    comboCount = combo
                )
                onSendGift(peerId, peerDisplayName, resolvedRemoteCoverKey, gift, combo)
            }
        )
    }
}
