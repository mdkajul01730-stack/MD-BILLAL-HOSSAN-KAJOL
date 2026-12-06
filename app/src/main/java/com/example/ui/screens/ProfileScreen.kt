package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.LumoCopy
import com.example.model.PublicProfile
import com.example.model.UiState
import com.example.ui.components.CategoryChip
import com.example.ui.components.FreeBadge
import com.example.ui.components.coverDrawableForKey
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh

@Composable
fun ProfileScreen(
    copy: LumoCopy,
    language: AppLanguage,
    profileState: UiState<PublicProfile?>,
    onToggleLanguage: () -> Unit,
    onSaveProfile: (
        displayName: String,
        bio: String,
        country: String,
        category: String,
        avatarKey: String,
        discoverable: Boolean,
        online: Boolean
    ) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    var displayName by remember(profile?.userId) { mutableStateOf(profile?.displayName ?: "") }
    var bio by remember(profile?.userId) { mutableStateOf(profile?.bio ?: "") }
    var country by remember(profile?.userId) { mutableStateOf(profile?.country ?: "") }
    var category by remember(profile?.userId) { mutableStateOf(profile?.category ?: "Chat") }
    var avatarKey by remember(profile?.userId) { mutableStateOf(profile?.avatarKey ?: "south_asian") }
    var discoverable by remember(profile?.userId) { mutableStateOf(profile?.discoverable ?: true) }
    var online by remember(profile?.userId) { mutableStateOf(profile?.online ?: true) }

    LaunchedEffect(profile) {
        if (profile != null && displayName.isBlank()) {
            displayName = profile.displayName
            bio = profile.bio
            country = profile.country
            category = profile.category
            avatarKey = profile.avatarKey
            discoverable = profile.discoverable
            online = profile.online
        }
    }

    val categories = listOf("Chat", "Music", "Global", "Art", "Lifestyle")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = coverDrawableForKey(avatarKey)),
                        contentDescription = displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = displayName.ifBlank { copy.profileTitle },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FreeBadge(copy.freeBadge)
                    }
                    OutlinedButton(
                        onClick = onToggleLanguage,
                        shape = CircleShape,
                        modifier = Modifier.testTag("profile_language_toggle")
                    ) {
                        Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (language == AppLanguage.ENGLISH) "বাংলা" else "EN")
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ObsidianSurfaceHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 60) displayName = it },
                        label = { Text(copy.displayNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 200) bio = it },
                        label = { Text(copy.bioLabel) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = country,
                        onValueChange = { if (it.length <= 60) country = it },
                        label = { Text(copy.countryLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(copy.categoryLabel, style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.take(3).forEach { cat ->
                            CategoryChip(
                                label = cat,
                                selected = category == cat,
                                onClick = { category = cat },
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
                                selected = category == cat,
                                onClick = { category = cat },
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
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { avatarKey = key },
                                shape = RoundedCornerShape(16.dp),
                                border = if (avatarKey == key) BorderStroke(2.dp, CoralPrimary) else null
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(copy.onlineToggle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = online, onCheckedChange = { online = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(copy.discoverableToggle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = discoverable, onCheckedChange = { discoverable = it })
                    }

                    Button(
                        onClick = {
                            onSaveProfile(displayName, bio, country, category, avatarKey, discoverable, online)
                        },
                        enabled = displayName.isNotBlank(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_profile_button")
                    ) {
                        Text(copy.saveProfile, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(copy.signOut)
            }
        }
    }
}
