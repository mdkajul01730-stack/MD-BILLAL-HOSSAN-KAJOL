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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.model.IceCandidateRecord
import com.example.model.LumoCopy
import com.example.model.UiState
import com.example.model.VideoCall
import com.example.rtc.WebRtcCallClient
import com.example.ui.components.FreeBadge
import com.example.ui.theme.AquaFreeAccent
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.VioletSecondary
import org.webrtc.PeerConnection
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@Composable
fun VideoCallScreen(
    callId: String,
    currentUserId: String,
    copy: LumoCopy,
    callState: UiState<VideoCall?>,
    iceCandidatesState: UiState<List<IceCandidateRecord>>,
    onPublishOffer: (String) -> Unit,
    onPublishAnswer: (String) -> Unit,
    onPublishIceCandidate: (participantUids: List<String>, sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit,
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

    LaunchedEffect(call?.status) {
        if (call?.status == "ended") {
            onCallEndedRemotely()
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        if (hasCamMicPerms && rtcClient != null) {
            val isRemoteConnected = peerState == PeerConnection.PeerConnectionState.CONNECTED

            // Remote full-screen video (or local full-screen while waiting)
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

            // Local preview (full screen while waiting, PiP corner when remote connects)
            val localModifier = if (isRemoteConnected) {
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 72.dp, end = 16.dp)
                    .size(width = 116.dp, height = 168.dp)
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
        } else {
            // Permission Request Stage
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
                Text(copy.cameraPermDesc, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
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

        // Top Call Status Overlay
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
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        val peerDisplayName = if (isCaller) {
                            call.calleeName.ifBlank { null } ?: copy.callWaitingTitle
                        } else {
                            call?.callerName ?: "Friend"
                        }
                        Text(
                            text = peerDisplayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        val statusLabel = when {
                            peerState == PeerConnection.PeerConnectionState.CONNECTED -> copy.connectedStatus
                            call?.status == "waiting" -> copy.callWaitingTitle
                            else -> copy.callingStatus
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = AquaFreeAccent
                        )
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

        // Bottom Controls Dock
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            shape = RoundedCornerShape(32.dp),
            color = ObsidianBg.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        isMicOn = !isMicOn
                        rtcClient?.setMicEnabled(isMicOn)
                    },
                    modifier = Modifier
                        .size(50.dp)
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
                        .size(50.dp)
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
                        .size(50.dp)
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
                        .size(50.dp)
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
                    onClick = onEndCall,
                    modifier = Modifier
                        .size(56.dp)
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
}
