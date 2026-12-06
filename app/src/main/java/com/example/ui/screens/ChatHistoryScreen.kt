package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.ChatThreadSummary
import com.example.model.CreatorSpotlight
import com.example.model.LumoCopy
import com.example.model.UiState
import com.example.ui.components.FreeBadge
import com.example.ui.components.coverDrawableForKey
import com.example.ui.theme.AquaFreeAccent
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.VioletSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatHistoryScreen(
    copy: LumoCopy,
    language: AppLanguage,
    threadsState: UiState<List<ChatThreadSummary>>,
    spotlights: List<CreatorSpotlight>,
    onOpenChat: (peerId: String, peerName: String, peerCoverKey: String) -> Unit,
    onCallCreator: (CreatorSpotlight) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    val threads = (threadsState as? UiState.Success)?.data ?: emptyList()
    val filteredThreads = remember(threads, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) threads
        else threads.filter {
            it.peerName.lowercase().contains(q) ||
                it.lastMessage.lowercase().contains(q) ||
                it.peerRegion.lowercase().contains(q)
        }
    }

    val existingPeerIds = remember(threads) { threads.map { it.peerId }.toSet() }
    val suggestedCreators = remember(spotlights, existingPeerIds, searchQuery) {
        val q = searchQuery.trim().lowercase()
        spotlights.filter { creator ->
            val matches = q.isEmpty() ||
                creator.name.lowercase().contains(q) ||
                creator.region.lowercase().contains(q) ||
                creator.category.lowercase().contains(q)
            matches && (q.isNotEmpty() || creator.id !in existingPeerIds)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = copy.chatHistoryTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FreeBadge(copy.freeBadge)
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(copy.chatSearchHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_history_search")
                )
            }
        }

        if (threadsState is UiState.Loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CoralPrimary)
                }
            }
        } else if (filteredThreads.isNotEmpty()) {
            items(filteredThreads, key = { "thread_${it.peerId}" }) { thread ->
                ChatThreadRow(
                    thread = thread,
                    onClick = {
                        onOpenChat(thread.peerId, thread.peerName, thread.peerCoverKey)
                    },
                    onVideoCall = {
                        val creator = spotlights.firstOrNull {
                            it.id == thread.peerId || it.name.equals(thread.peerName, ignoreCase = true)
                        } ?: CreatorSpotlight(
                            id = thread.peerId,
                            name = thread.peerName,
                            region = thread.peerRegion,
                            category = "Chat",
                            languages = "EN",
                            vibeNoteEn = "",
                            vibeNoteBn = "",
                            coverKey = thread.peerCoverKey,
                            accentHex = 0xFFFF4D6D,
                            loungeCount = 120
                        )
                        onCallCreator(creator)
                    }
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = copy.startNewChatTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = CircleShape,
                    color = AquaFreeAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${suggestedCreators.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AquaFreeAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        items(suggestedCreators, key = { "new_chat_${it.id}" }) { creator ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        onOpenChat(creator.id, creator.name, creator.coverKey)
                    }
                    .testTag("start_chat_creator_${creator.id}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(52.dp)) {
                        Image(
                            painter = painterResource(id = coverDrawableForKey(creator.coverKey)),
                            contentDescription = creator.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(AquaFreeAccent)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = creator.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = creator.region,
                            style = MaterialTheme.typography.labelSmall,
                            color = AquaFreeAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (language == AppLanguage.BENGALI) creator.vibeNoteBn else creator.vibeNoteEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onOpenChat(creator.id, creator.name, creator.coverKey) },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(VioletSecondary.copy(alpha = 0.22f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = copy.chatAction,
                            tint = VioletSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = { onCallCreator(creator) },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(CoralPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = copy.callFreeButton,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatThreadRow(
    thread: ChatThreadSummary,
    onClick: () -> Unit,
    onVideoCall: () -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val formattedTime = remember(thread.lastTimestampMillis) {
        timeFormat.format(Date(thread.lastTimestampMillis))
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ObsidianSurfaceHigh,
        border = BorderStroke(1.dp, AquaFreeAccent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("chat_thread_row_${thread.peerId}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(56.dp)) {
                Image(
                    painter = painterResource(id = coverDrawableForKey(thread.peerCoverKey)),
                    contentDescription = thread.peerName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(AquaFreeAccent)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = thread.peerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = AquaFreeAccent
                    )
                }
                Text(
                    text = thread.lastMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onVideoCall,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(CoralPrimary.copy(alpha = 0.9f))
            ) {
                Icon(
                    imageVector = Icons.Filled.Videocam,
                    contentDescription = "Video Call",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
