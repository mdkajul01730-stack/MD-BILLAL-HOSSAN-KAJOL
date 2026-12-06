package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AppLanguage
import com.example.model.ChatMessage
import com.example.model.GiftSticker
import com.example.model.LiveRoom
import com.example.model.LumoCopy
import com.example.model.UiState
import com.example.ui.components.CameraPreviewBox
import com.example.ui.components.FreeBadge
import com.example.ui.components.FreeGiftPickerSheet
import com.example.ui.components.GiftBurstEvent
import com.example.ui.components.GiftCelebrationOverlay
import com.example.ui.components.LivePulsePill
import com.example.ui.components.ReportAndBlockDialog
import com.example.ui.components.coverDrawableForKey
import com.example.ui.theme.AquaFreeAccent
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VioletSecondary
import kotlinx.coroutines.delay

@Composable
fun LiveRoomScreen(
    roomId: String,
    currentUserId: String,
    currentDisplayName: String,
    language: AppLanguage,
    copy: LumoCopy,
    roomState: UiState<LiveRoom?>,
    messagesState: UiState<List<ChatMessage>>,
    onSendMessage: (String) -> Unit,
    onSendReaction: (String) -> Unit,
    onSendGift: (hostName: String, gift: GiftSticker, comboCount: Int) -> Unit,
    onCommunityPulse: (senderName: String, text: String) -> Unit = { _, _ -> },
    onReportRoom: (String, String) -> Unit,
    onBlockHost: (String) -> Unit,
    onLeaveRoom: (isHost: Boolean) -> Unit
) {
    val context = LocalContext.current
    val room = (roomState as? UiState.Success)?.data
    val isHost = room?.hostId == currentUserId
    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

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

    var useFrontCamera by remember { mutableStateOf(true) }
    var isMicOn by remember { mutableStateOf(true) }
    var isCamOn by remember { mutableStateOf(true) }
    var chatInput by remember { mutableStateOf("") }
    var floatingBurst by remember { mutableStateOf<String?>(null) }
    var activeGiftBurst by remember { mutableStateOf<GiftBurstEvent?>(null) }
    var showGiftSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    val chatListState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            chatListState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(floatingBurst) {
        if (floatingBurst != null) {
            delay(1100)
            floatingBurst = null
        }
    }

    LaunchedEffect(activeGiftBurst?.id) {
        if (activeGiftBurst != null) {
            delay(2500)
            activeGiftBurst = null
        }
    }

    // Keep creator live broadcast feeling alive with periodic viewer comments when watching
    LaunchedEffect(roomId, isHost, room?.hostName) {
        val hostName = room?.hostName ?: return@LaunchedEffect
        if (isHost) return@LaunchedEffect
        val viewerPulses = listOf(
            hostName to "সবাইকে স্বাগতম আমার লাইভে! ❤️",
            "Tanvir" to "দারুণ লাগছে ভাই/আপু 🔥",
            "Nusrat" to "আজকের লাইভ অনেক সুন্দর ✨",
            hostName to "Thank you all for joining free live! 🌹",
            "Mateo" to "Hello from Brazil! 👏"
        )
        var step = 0
        while (true) {
            delay(4800)
            val (sender, text) = viewerPulses[step % viewerPulses.size]
            onCommunityPulse(sender, text)
            step++
        }
    }

    BackHandler {
        onLeaveRoom(isHost)
    }

    val stageMotion = rememberInfiniteTransition(label = "live_stage_motion")
    val stageScale by stageMotion.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stage_scale"
    )
    val eqBar1 by stageMotion.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq1"
    )
    val eqBar2 by stageMotion.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(510), RepeatMode.Reverse),
        label = "eq2"
    )
    val eqBar3 by stageMotion.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(370), RepeatMode.Reverse),
        label = "eq3"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Video Stage
        if (isHost && hasCamMicPerms) {
            CameraPreviewBox(
                useFrontCamera = useFrontCamera,
                isCameraEnabled = isCamOn,
                fallbackCoverKey = room?.coverKey ?: "south_asian",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = coverDrawableForKey(room?.coverKey ?: "south_asian")),
                contentDescription = room?.title ?: "Live stream",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = stageScale
                        scaleY = stageScale
                    }
            )
        }

        // Scrim gradient for legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.65f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.85f)
                        )
                    )
                )
        )

        // Top Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = ObsidianBg.copy(alpha = 0.68f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LivePulsePill()
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = room?.hostName ?: "Live Studio",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Text(
                                text = room?.title ?: "Free Live Room",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ObsidianBg.copy(alpha = 0.68f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.RemoveRedEye, contentDescription = null, tint = AquaFreeAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = (room?.viewerCount ?: 1L).toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }

                    if (!isHost && room != null) {
                        IconButton(
                            onClick = { showReportDialog = true },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(ObsidianBg.copy(alpha = 0.68f))
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = copy.reportTitle, tint = Color.White)
                        }
                    }

                    IconButton(
                        onClick = { onLeaveRoom(isHost) },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(CoralPrimary)
                            .testTag("leave_live_room_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = copy.endLive, tint = Color.White)
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FreeBadge(copy.freeBadge)
                Surface(
                    shape = CircleShape,
                    color = ObsidianBg.copy(alpha = 0.68f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = CoralPrimary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${room?.likeCount ?: 0L}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                if (!isHost) {
                    Surface(
                        shape = CircleShape,
                        color = ObsidianBg.copy(alpha = 0.68f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            listOf(eqBar1, eqBar2, eqBar3).forEach { barHeight ->
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height((12 * barHeight).dp.coerceAtLeast(4.dp))
                                        .clip(CircleShape)
                                        .background(AquaFreeAccent)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = copy.liveWatchingLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = AquaFreeAccent
                            )
                        }
                    }
                }
            }

            if (isHost && !hasCamMicPerms) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianBg.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, CoralPrimary)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(copy.cameraPermTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(copy.cameraPermDesc, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
                        ) {
                            Text(copy.allowCameraMic)
                        }
                    }
                }
            }
        }

        // Floating reaction pop
        AnimatedVisibility(
            visible = floatingBurst != null,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 24.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = CoralPrimary.copy(alpha = 0.9f)
            ) {
                Text(
                    text = floatingBurst ?: "",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                )
            }
        }

        // Floating Gift Celebration Overlay
        GiftCelebrationOverlay(
            burst = activeGiftBurst,
            language = language,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp)
        )

        // Bottom Live Chat & Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LazyColumn(
                state = chatListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isGiftMsg = msg.text.startsWith("🎁")
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isGiftMsg) VioletSecondary.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.62f),
                        border = if (isGiftMsg) BorderStroke(1.dp, AquaFreeAccent.copy(alpha = 0.7f)) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg.senderName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (msg.messageType == "reaction") CoralPrimary else AquaFreeAccent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Free Reactions + Gift Picker Trigger Row (0 Coins!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(CoralPrimary, VioletSecondary)))
                            .clickable { showGiftSheet = true }
                            .testTag("live_open_gift_sheet")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CardGiftcard,
                                contentDescription = copy.sendGiftLabel,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = copy.sendGiftLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    listOf("Heart", "Rose", "Star", "Clap").forEach { gift ->
                        val emojiLabel = when (gift) {
                            "Heart" -> "❤️ Love"
                            "Rose" -> "🌹 Rose"
                            "Star" -> "⭐ Star"
                            else -> "👏 Clap"
                        }
                        Surface(
                            shape = CircleShape,
                            color = ObsidianBg.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, AquaFreeAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    floatingBurst = emojiLabel
                                    onSendReaction(emojiLabel)
                                }
                                .testTag("reaction_chip_$gift")
                        ) {
                            Text(
                                text = emojiLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                if (isHost && hasCamMicPerms) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { isMicOn = !isMicOn },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isMicOn) ObsidianBg.copy(alpha = 0.72f) else CoralPrimary)
                        ) {
                            Icon(
                                imageVector = if (isMicOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                                contentDescription = "Toggle mic",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { isCamOn = !isCamOn },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isCamOn) ObsidianBg.copy(alpha = 0.72f) else CoralPrimary)
                        ) {
                            Icon(
                                imageVector = if (isCamOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                contentDescription = "Toggle camera",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { useFrontCamera = !useFrontCamera },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ObsidianBg.copy(alpha = 0.72f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cameraswitch,
                                contentDescription = "Flip camera",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Chat Input + Gift Icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { if (it.length <= 300) chatInput = it },
                    placeholder = { Text(copy.typeMessageHint, color = Color.White.copy(alpha = 0.65f)) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianBg.copy(alpha = 0.76f),
                        unfocusedContainerColor = ObsidianBg.copy(alpha = 0.76f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = VioletSecondary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_chat_input")
                )
                IconButton(
                    onClick = { showGiftSheet = true },
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(VioletSecondary, CoralPrimary)))
                        .testTag("live_gift_icon_button")
                ) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = copy.sendGiftLabel, tint = Color.White)
                }
                Button(
                    onClick = {
                        if (chatInput.isNotBlank()) {
                            onSendMessage(chatInput)
                            chatInput = ""
                        }
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("live_chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = copy.send, tint = Color.White)
                }
            }
        }
    }

    if (showGiftSheet) {
        val targetHost = room?.hostName ?: "Live Host"
        FreeGiftPickerSheet(
            recipientName = targetHost,
            language = language,
            onDismiss = { showGiftSheet = false },
            onSendGift = { gift, combo ->
                activeGiftBurst = GiftBurstEvent(
                    id = System.currentTimeMillis(),
                    senderName = currentDisplayName,
                    recipientName = targetHost,
                    gift = gift,
                    comboCount = combo
                )
                onSendGift(targetHost, gift, combo)
            }
        )
    }

    if (showReportDialog && room != null) {
        ReportAndBlockDialog(
            copy = copy,
            targetLabel = "${room.hostName} • ${room.title}",
            onDismiss = { showReportDialog = false },
            onSubmitReport = { reason -> onReportRoom(room.id, reason) },
            onBlockUser = {
                onBlockHost(room.hostId)
                onLeaveRoom(false)
            }
        )
    }
}
