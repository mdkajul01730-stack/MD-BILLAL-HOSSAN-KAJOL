package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CreatorSpotlight
import com.example.model.GiftSticker
import com.example.model.LumoCopy
import com.example.model.PublicProfile
import com.example.model.UiState
import com.example.ui.components.FreeBadge
import com.example.ui.components.FreeGiftPickerSheet
import com.example.ui.components.ReportAndBlockDialog
import com.example.ui.components.coverDrawableForKey
import com.example.ui.theme.AquaFreeAccent
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.VioletSecondary

private data class GiftRecipient(
    val peerId: String,
    val peerName: String,
    val peerCoverKey: String
)

@Composable
fun PeopleCallScreen(
    copy: LumoCopy,
    language: AppLanguage,
    currentUserId: String,
    profilesState: UiState<List<PublicProfile>>,
    spotlights: List<CreatorSpotlight>,
    blockedUids: Set<String>,
    onCallUser: (PublicProfile) -> Unit,
    onCallCreator: (CreatorSpotlight) -> Unit,
    onChatCreator: (peerId: String, peerName: String, peerCoverKey: String) -> Unit,
    onSendGiftToPerson: (peerId: String, peerName: String, peerCoverKey: String, gift: GiftSticker, comboCount: Int) -> Unit,
    onCreateCallCode: () -> Unit,
    onJoinCallByCode: (String) -> Unit,
    onOpenCreatorLounge: (CreatorSpotlight) -> Unit,
    onReportUser: (String, String) -> Unit,
    onBlockUser: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var callCodeInput by remember { mutableStateOf("") }
    var hostSearchQuery by remember { mutableStateOf("") }
    var reportTarget by remember { mutableStateOf<PublicProfile?>(null) }
    var giftTarget by remember { mutableStateOf<GiftRecipient?>(null) }

    val filteredHosts = remember(spotlights, hostSearchQuery) {
        val q = hostSearchQuery.trim().lowercase()
        if (q.isEmpty()) spotlights
        else spotlights.filter {
            it.name.lowercase().contains(q) ||
                it.region.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, VioletSecondary.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = copy.navCalls,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FreeBadge(copy.freeBadge)
                    }

                    Button(
                        onClick = onCreateCallCode,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("create_call_code_button")
                    ) {
                        Icon(Icons.Filled.AddLink, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(copy.createCallCode, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = callCodeInput,
                            onValueChange = { if (it.length <= 12) callCodeInput = it.uppercase() },
                            label = { Text(copy.joinCodeLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("join_call_code_input")
                        )
                        Button(
                            onClick = { onJoinCallByCode(callCodeInput) },
                            enabled = callCodeInput.trim().length >= 4,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AquaFreeAccent,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("join_call_code_button")
                        ) {
                            Text(copy.joinCallButton, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = copy.onlinePeopleTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        when (profilesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CoralPrimary)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Text(
                        text = profilesState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            is UiState.Success -> {
                val others = profilesState.data.filter {
                    it.userId != currentUserId && it.userId !in blockedUids
                }
                if (others.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.People,
                                    contentDescription = null,
                                    tint = VioletSecondary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = copy.noOnlinePeopleDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(others, key = { it.userId }) { person ->
                        PersonCallCard(
                            person = person,
                            copy = copy,
                            onCall = { onCallUser(person) },
                            onChat = {
                                val peerKey = person.userId.removePrefix("spot_user_")
                                onChatCreator(peerKey, person.displayName, person.avatarKey)
                            },
                            onGift = {
                                val peerKey = person.userId.removePrefix("spot_user_")
                                giftTarget = GiftRecipient(peerKey, person.displayName, person.avatarKey)
                            },
                            onReport = { reportTarget = person }
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = copy.featuredDirectoryTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = CircleShape,
                        color = AquaFreeAccent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${filteredHosts.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AquaFreeAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = hostSearchQuery,
                    onValueChange = { hostSearchQuery = it },
                    placeholder = {
                        Text(
                            if (language == AppLanguage.BENGALI) "২০০ জন হোস্টের মধ্যে খুঁজুন..."
                            else "Search 200 hosts by name or country..."
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (hostSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { hostSearchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hosts_search_input")
                )
            }
        }

        items(filteredHosts, key = { "host_${it.id}" }) { creator ->
            FeaturedHostCard(
                creator = creator,
                language = language,
                copy = copy,
                onCallCreator = { onCallCreator(creator) },
                onChatCreator = { onChatCreator(creator.id, creator.name, creator.coverKey) },
                onGiftCreator = {
                    giftTarget = GiftRecipient(creator.id, creator.name, creator.coverKey)
                },
                onOpenLounge = { onOpenCreatorLounge(creator) }
            )
        }
    }

    giftTarget?.let { target ->
        FreeGiftPickerSheet(
            recipientName = target.peerName,
            language = language,
            onDismiss = { giftTarget = null },
            onSendGift = { gift, combo ->
                onSendGiftToPerson(target.peerId, target.peerName, target.peerCoverKey, gift, combo)
            }
        )
    }

    reportTarget?.let { target ->
        ReportAndBlockDialog(
            copy = copy,
            targetLabel = target.displayName,
            onDismiss = { reportTarget = null },
            onSubmitReport = { reason -> onReportUser(target.userId, reason) },
            onBlockUser = { onBlockUser(target.userId) }
        )
    }
}

@Composable
private fun FeaturedHostCard(
    creator: CreatorSpotlight,
    language: AppLanguage,
    copy: LumoCopy,
    onCallCreator: () -> Unit,
    onChatCreator: () -> Unit,
    onGiftCreator: () -> Unit,
    onOpenLounge: () -> Unit
) {
    val accent = Color(creator.accentHex)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ObsidianSurfaceHigh,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(58.dp)) {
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
                            .size(14.dp)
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
                        text = "${creator.region} • ${creator.languages}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (language == AppLanguage.BENGALI) creator.vibeNoteBn else creator.vibeNoteEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onCallCreator,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(CoralPrimary, VioletSecondary)))
                        .testTag("call_creator_button_${creator.id}")
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(copy.callFreeButton, color = Color.White, style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = onChatCreator,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ObsidianSurface,
                        contentColor = AquaFreeAccent
                    ),
                    border = BorderStroke(1.dp, AquaFreeAccent.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(42.dp)
                        .testTag("chat_creator_button_${creator.id}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(copy.chatAction, style = MaterialTheme.typography.labelSmall)
                }

                Button(
                    onClick = onOpenLounge,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ObsidianSurface,
                        contentColor = accent
                    ),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(42.dp)
                        .testTag("featured_host_button_${creator.id}")
                ) {
                    Icon(Icons.Filled.LiveTv, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(copy.inviteToLounge, style = MaterialTheme.typography.labelSmall)
                }

                IconButton(
                    onClick = onGiftCreator,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(VioletSecondary, CoralPrimary)))
                        .testTag("gift_creator_button_${creator.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CardGiftcard,
                        contentDescription = copy.sendGiftLabel,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonCallCard(
    person: PublicProfile,
    copy: LumoCopy,
    onCall: () -> Unit,
    onChat: () -> Unit,
    onGift: () -> Unit,
    onReport: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ObsidianSurfaceHigh,
        border = BorderStroke(
            1.dp,
            if (person.online) AquaFreeAccent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(56.dp)) {
                Image(
                    painter = painterResource(id = coverDrawableForKey(person.avatarKey)),
                    contentDescription = person.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(if (person.online) AquaFreeAccent else Color.Gray)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = person.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(person.category, person.country).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = VioletSecondary
                )
                if (person.bio.isNotBlank()) {
                    Text(
                        text = person.bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onGift,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CardGiftcard,
                    contentDescription = copy.sendGiftLabel,
                    tint = CoralPrimary
                )
            }
            IconButton(
                onClick = onChat,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = copy.chatAction,
                    tint = AquaFreeAccent
                )
            }
            IconButton(
                onClick = onReport,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Flag,
                    contentDescription = copy.reportTitle,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onCall,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(CoralPrimary, VioletSecondary)))
                    .testTag("call_user_button_${person.userId}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(copy.callFreeButton, color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
