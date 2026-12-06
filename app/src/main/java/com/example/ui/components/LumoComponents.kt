package com.example.ui.components

import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.LumoCopy
import com.example.model.VideoCall
import com.example.ui.theme.AquaFreeAccent
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.VioletSecondary

fun coverDrawableForKey(key: String): Int = when (key) {
    "east_asian" -> R.drawable.img_creator_east_asian
    "afro_latina" -> R.drawable.img_creator_afro_latina
    "south_asian_male" -> R.drawable.creator_south_asian_male_1796543922025
    "arab_turkish" -> R.drawable.creator_arab_turkish_1796543922614
    "african_female" -> R.drawable.creator_african_female_1796543922931
    "latino_male" -> R.drawable.creator_latino_male_1796543923156
    "european_artist" -> R.drawable.creator_european_artist_1796543924252
    else -> R.drawable.img_creator_south_asian
}

val allStudioCoverKeys: List<String> = listOf(
    "south_asian",
    "south_asian_male",
    "east_asian",
    "afro_latina",
    "arab_turkish",
    "african_female",
    "latino_male",
    "european_artist"
)

@Composable
fun ProfileAvatarImage(
    customPhotoPath: String?,
    fallbackCoverKey: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val fileStamp = remember(customPhotoPath) {
        if (customPhotoPath.isNullOrBlank()) 0L
        else runCatching { java.io.File(customPhotoPath).takeIf { it.exists() }?.lastModified() ?: 0L }.getOrDefault(0L)
    }
    val customBitmap = remember(customPhotoPath, fileStamp) {
        if (customPhotoPath.isNullOrBlank() || fileStamp == 0L) null
        else runCatching {
            android.graphics.BitmapFactory.decodeFile(customPhotoPath)?.asImageBitmap()
        }.getOrNull()
    }

    if (customBitmap != null) {
        Image(
            bitmap = customBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = coverDrawableForKey(fallbackCoverKey)),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@Composable
fun FreeBadge(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = AquaFreeAccent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, AquaFreeAccent.copy(alpha = 0.5f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = AquaFreeAccent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun LivePulsePill(label: String = "LIVE", modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = CoralPrimary
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(Color.White)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun CameraPreviewBox(
    useFrontCamera: Boolean,
    isCameraEnabled: Boolean,
    fallbackCoverKey: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraError by remember { mutableStateOf(false) }

    if (!isCameraEnabled || cameraError) {
        Box(
            modifier = modifier.background(ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = coverDrawableForKey(fallbackCoverKey)),
                contentDescription = "Camera paused",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.35f)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.Videocam,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (cameraError) "Camera Preview Ready" else "Camera Off",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
            }
        }
        return
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(useFrontCamera, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var boundProvider: ProcessCameraProvider? = null

        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                boundProvider = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = if (useFrontCamera && cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)
                cameraError = false
            } catch (e: Exception) {
                Log.w("CameraPreviewBox", "Camera binding fallback: ${e.message}")
                cameraError = true
            }
        }, executor)

        onDispose {
            boundProvider?.unbindAll()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
fun IncomingCallBanner(
    call: VideoCall,
    copy: LumoCopy,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurfaceHigh,
        border = BorderStroke(1.5.dp, AquaFreeAccent),
        tonalElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(CoralPrimary, VioletSecondary))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Videocam, contentDescription = null, tint = Color.White)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = copy.incomingCallFrom,
                    style = MaterialTheme.typography.labelSmall,
                    color = AquaFreeAccent
                )
                Text(
                    text = call.callerName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDecline,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.2f))
                    .testTag("decline_incoming_call")
            ) {
                Icon(Icons.Filled.CallEnd, contentDescription = copy.declineCall, tint = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onAccept,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(AquaFreeAccent)
                    .testTag("accept_incoming_call")
            ) {
                Icon(Icons.Filled.Call, contentDescription = copy.acceptCall, tint = ObsidianBg)
            }
        }
    }
}

@Composable
fun GoLiveDialog(
    copy: LumoCopy,
    defaultCoverKey: String,
    onDismiss: () -> Unit,
    onStartLive: (title: String, category: String, coverKey: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Trending") }
    var selectedCover by remember { mutableStateOf(defaultCoverKey.ifBlank { "south_asian" }) }
    val categories = listOf("Trending", "Music", "Chat", "Global", "Art")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(copy.goLive, style = MaterialTheme.typography.headlineSmall)
                FreeBadge(copy.freeBadge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text(copy.streamTitleHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("go_live_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.take(3).forEach { cat ->
                        CategoryChip(
                            label = cat,
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.drop(3).forEach { cat ->
                        CategoryChip(
                            label = cat,
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(copy.themeArtLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf("south_asian", "east_asian", "afro_latina").forEach { key ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedCover = key },
                            border = if (selectedCover == key) BorderStroke(2.dp, CoralPrimary) else null,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = coverDrawableForKey(key)),
                                contentDescription = key,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onStartLive(title.ifBlank { "Live & Free Hangout" }, selectedCategory, selectedCover) },
                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                modifier = Modifier.testTag("confirm_start_live_button")
            ) {
                Text(copy.startBroadcast)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(copy.cancel)
            }
        }
    )
}

@Composable
fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) CoralPrimary else ObsidianSurfaceHigh,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ReportAndBlockDialog(
    copy: LumoCopy,
    targetLabel: String,
    onDismiss: () -> Unit,
    onSubmitReport: (String) -> Unit,
    onBlockUser: (() -> Unit)? = null
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(copy.reportTitle, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = copy.cancel)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(targetLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 200) reason = it },
                    label = { Text(copy.reportHint) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (onBlockUser != null) {
                    OutlinedButton(
                        onClick = {
                            onBlockUser()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(copy.blockUser, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reason.isNotBlank()) {
                        onSubmitReport(reason)
                        onDismiss()
                    }
                },
                enabled = reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
            ) {
                Text(copy.submitReport)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(copy.cancel)
            }
        }
    )
}
