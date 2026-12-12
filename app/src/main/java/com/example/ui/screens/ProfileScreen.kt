package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.LockOverlayActivity
import com.example.data.model.RoleMode
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperPreset
import com.example.ui.components.MotivationalWallpaperBackground
import com.example.ui.components.SectionHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    hasPinConfigured: Boolean,
    onRequestParentAction: (() -> Unit) -> Unit,
    onOpenPinSetup: () -> Unit,
    onSwitchRole: (RoleMode) -> Unit,
    onSaveProfile: (
        childName: String,
        parentName: String,
        wallpaperPreset: WallpaperPreset,
        customWallpaperUri: String?,
        motivationalQuote: String
    ) -> Unit
) {
    val context = LocalContext.current

    var childName by remember(profile.childName) { mutableStateOf(profile.childName) }
    var parentName by remember(profile.parentName) { mutableStateOf(profile.parentName) }
    var selectedPreset by remember(profile.wallpaperPreset) { mutableStateOf(profile.wallpaperEnum()) }
    var customUri by remember(profile.customWallpaperUri) { mutableStateOf(profile.customWallpaperUri) }
    var quote by remember(profile.motivationalQuote) { mutableStateOf(profile.motivationalQuote) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            customUri = uri.toString()
            selectedPreset = WallpaperPreset.CUSTOM
        }
    }

    val presetQuotes = listOf(
        "Take a deep breath. Small daily focus builds an extraordinary future.",
        "Great minds rest from screens so creativity can grow.",
        "Pause, stretch, and hydrate. Your goals are waiting for you!",
        "Real-world moments matter most. Proud of your discipline!"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Profile & Lock Wallpaper",
                subtitle = "Edit family profile and design calming motivational lock screens"
            )
        }

        // Profile Details Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Family Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = childName,
                        onValueChange = { childName = it },
                        label = { Text("Child / Device Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_child_name_input")
                    )
                    OutlinedTextField(
                        value = parentName,
                        onValueChange = { parentName = it },
                        label = { Text("Parent / Admin Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_parent_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = profile.roleEnum() == RoleMode.PARENT,
                            onClick = { onRequestParentAction { onSwitchRole(RoleMode.PARENT) } },
                            label = { Text("Parent Admin Mode") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = profile.roleEnum() == RoleMode.CHILD,
                            onClick = { onSwitchRole(RoleMode.CHILD) },
                            label = { Text("Child Device Mode") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (hasPinConfigured) {
                                onRequestParentAction(onOpenPinSetup)
                            } else {
                                onOpenPinSetup()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_pin_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (hasPinConfigured) "Change Parent PIN" else "Set Parent PIN (Recommended)")
                    }
                }
            }
        }

        // Motivational Lock Screen Wallpaper Designer
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Motivational Lock Wallpaper (Admin Choice)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Choose a peaceful wallpaper and warm message so when an app is locked, ${childName.ifBlank { "your child" }} feels calm and motivated rather than frustrated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Live preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        MotivationalWallpaperBackground(
                            preset = selectedPreset,
                            customUri = customUri,
                            scrimAlpha = 0.42f,
                            modifier = Modifier.fillMaxSize()
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Take a calm moment, ${childName.ifBlank { "Alex" }}",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "\"$quote\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.95f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedPreset == WallpaperPreset.SUNRISE_PEAK,
                            onClick = { selectedPreset = WallpaperPreset.SUNRISE_PEAK },
                            label = { Text("Sunrise Peak") }
                        )
                        FilterChip(
                            selected = selectedPreset == WallpaperPreset.STARRY_FOCUS,
                            onClick = { selectedPreset = WallpaperPreset.STARRY_FOCUS },
                            label = { Text("Starry Aurora") }
                        )
                        FilterChip(
                            selected = selectedPreset == WallpaperPreset.ZEN_GARDEN,
                            onClick = { selectedPreset = WallpaperPreset.ZEN_GARDEN },
                            label = { Text("Zen Bamboo") }
                        )
                        FilledTonalButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pick Custom Photo")
                        }
                    }

                    OutlinedTextField(
                        value = quote,
                        onValueChange = { if (it.length <= 200) quote = it },
                        label = { Text("Encouraging Lock Message") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("motivational_quote_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetQuotes.forEachIndexed { idx, presetText ->
                            FilterChip(
                                selected = quote == presetText,
                                onClick = { quote = presetText },
                                label = { Text("Quote ${idx + 1}") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onRequestParentAction {
                                    onSaveProfile(childName, parentName, selectedPreset, customUri, quote)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("save_profile_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Profile")
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(context, LockOverlayActivity::class.java).apply {
                                    putExtra(LockOverlayActivity.EXTRA_REASON, "Wallpaper Preview")
                                    putExtra(LockOverlayActivity.EXTRA_TARGET_NAME, "Calm Break")
                                }
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("Full Preview")
                        }
                    }
                }
            }
        }
    }
}
