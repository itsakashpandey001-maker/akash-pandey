package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoAdultContent
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwipeVertical
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.LockOverlayActivity
import com.example.data.model.ActivityEntryType
import com.example.data.model.ActivityLogEntry
import com.example.data.model.ProtectionStatus
import com.example.data.model.RoleMode
import com.example.data.model.UserProfile
import com.example.ui.components.GuardSwitchCard
import com.example.ui.components.MotivationalWallpaperBackground
import com.example.ui.components.SectionHeader
import com.example.util.DeviceMonitorUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    profile: UserProfile,
    protectionStatus: ProtectionStatus,
    activeAppRulesCount: Int,
    activeSitesCount: Int,
    activeKeywordsCount: Int,
    activeTimetablesCount: Int,
    recentLogs: List<ActivityLogEntry>,
    todayCalls: Int,
    todayMessages: Int,
    onRequestParentAction: (() -> Unit) -> Unit,
    onSwitchRole: (RoleMode) -> Unit,
    onToggleScrollLock: (Boolean) -> Unit,
    onToggleAdultFilter: (Boolean) -> Unit,
    onToggleSchoolMode: (Boolean) -> Unit,
    onToggleRemoteLock: (Boolean) -> Unit,
    onToggleMirroring: (Boolean) -> Unit,
    onTriggerSensitiveTest: () -> Unit,
    onRequestScreenMirrorConsent: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onOpenWallpaperProfile: () -> Unit
) {
    val context = LocalContext.current
    val isParent = profile.roleEnum() == RoleMode.PARENT
    val alerts = recentLogs.filter { it.entryTypeEnum() == ActivityEntryType.SENSITIVE_ALERT }.take(3)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Status Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "FocusWall",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = "Protecting ${profile.childName}'s focus",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }
                        }

                        AssistChip(
                            onClick = {
                                if (isParent) {
                                    onSwitchRole(RoleMode.CHILD)
                                } else {
                                    onRequestParentAction { onSwitchRole(RoleMode.PARENT) }
                                }
                            },
                            label = {
                                Text(
                                    text = if (isParent) "Parent Mode" else "Child Mode",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isParent) Icons.Filled.AdminPanelSettings else Icons.Filled.ChildCare,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                labelColor = MaterialTheme.colorScheme.onPrimary,
                                leadingIconContentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("role_switch_chip")
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatBadge(label = "App Rules", value = "$activeAppRulesCount", modifier = Modifier.weight(1f))
                        StatBadge(label = "Sites", value = "$activeSitesCount", modifier = Modifier.weight(1f))
                        StatBadge(label = "Keywords", value = "$activeKeywordsCount", modifier = Modifier.weight(1f))
                        StatBadge(label = "Schedules", value = "$activeTimetablesCount", modifier = Modifier.weight(1f))
                    }

                    if (profile.remoteLockActive || profile.mirroringActive) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = buildString {
                                        if (profile.remoteLockActive) append("Remote Lock Active")
                                        if (profile.remoteLockActive && profile.mirroringActive) append(" • ")
                                        if (profile.mirroringActive) append("Screen Mirroring Active")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // System Protection Permissions Checklist
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Device Guard Permissions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Enable system guards for real-time app, scroll, site, keyword, and uninstall protection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PermissionChip(
                            label = "Accessibility Guard",
                            granted = protectionStatus.accessibilityEnabled,
                            onClick = { DeviceMonitorUtils.openAccessibilitySettings(context) }
                        )
                        PermissionChip(
                            label = "Usage Access",
                            granted = protectionStatus.usageAccessGranted,
                            onClick = { DeviceMonitorUtils.openUsageAccessSettings(context) }
                        )
                        PermissionChip(
                            label = "Call/Msg Monitor",
                            granted = protectionStatus.notificationListenerEnabled,
                            onClick = { DeviceMonitorUtils.openNotificationListenerSettings(context) }
                        )
                        PermissionChip(
                            label = "Uninstall Guard",
                            granted = protectionStatus.deviceAdminActive,
                            onClick = onRequestDeviceAdmin
                        )
                        PermissionChip(
                            label = "Screen Mirror Ready",
                            granted = protectionStatus.screenMirrorConsentReady,
                            onClick = onRequestScreenMirrorConsent
                        )
                        PermissionChip(
                            label = "Background Keep-Alive",
                            granted = protectionStatus.batteryOptimizationIgnored || protectionStatus.backgroundServiceRunning,
                            onClick = { DeviceMonitorUtils.openBatteryOptimizationSettings(context) }
                        )
                    }
                }
            }
        }

        // Core Protections
        item {
            SectionHeader(
                title = "Focus & Safety Controls",
                subtitle = if (isParent) "Protected by Parent PIN" else "View-only in Child Mode (PIN required to edit)"
            )
        }

        item {
            GuardSwitchCard(
                title = "Scroll Lock (No Shorts & Reels)",
                subtitle = "Automatically blocks YouTube Shorts, Instagram Reels, and TikTok feeds.",
                icon = Icons.Filled.SwipeVertical,
                checked = profile.scrollLockEnabled,
                onCheckedChange = { next ->
                    onRequestParentAction { onToggleScrollLock(next) }
                },
                testTag = "switch_scroll_lock"
            )
        }

        item {
            GuardSwitchCard(
                title = "Adult Content Shield",
                subtitle = "Blocks adult domains and sensitive phrases with clean dashboard controls.",
                icon = Icons.Filled.NoAdultContent,
                checked = profile.adultFilterEnabled,
                onCheckedChange = { next ->
                    onRequestParentAction { onToggleAdultFilter(next) }
                },
                testTag = "switch_adult_filter"
            )
        }

        item {
            GuardSwitchCard(
                title = "School Mode Block",
                subtitle = "Locks distracting social & gaming apps during school hours.",
                icon = Icons.Filled.School,
                checked = profile.schoolModeEnabled,
                onCheckedChange = { next ->
                    onRequestParentAction { onToggleSchoolMode(next) }
                },
                testTag = "switch_school_mode"
            )
        }

        item {
            GuardSwitchCard(
                title = "Remote Device Lock",
                subtitle = "Immediately shows the calm motivational lock screen on child's device.",
                icon = Icons.Filled.PhonelinkLock,
                checked = profile.remoteLockActive,
                onCheckedChange = { next ->
                    onRequestParentAction { onToggleRemoteLock(next) }
                },
                accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
                accentContent = MaterialTheme.colorScheme.onTertiaryContainer,
                testTag = "switch_remote_lock"
            )
        }

        item {
            GuardSwitchCard(
                title = "Live Screen Mirroring",
                subtitle = "Triggers automatically on sensitive content or when toggled by parent.",
                icon = Icons.Filled.Cast,
                checked = profile.mirroringActive,
                onCheckedChange = { next ->
                    onRequestParentAction { onToggleMirroring(next) }
                },
                testTag = "switch_screen_mirror"
            )
        }

        // Motivational Lock Wallpaper Preview
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Calming Lock Screen Wallpaper",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Designed so ${profile.childName} feels encouraged, never angry.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = { onRequestParentAction(onOpenWallpaperProfile) }) {
                            Text("Customize")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        MotivationalWallpaperBackground(
                            preset = profile.wallpaperEnum(),
                            customUri = profile.customWallpaperUri,
                            scrimAlpha = 0.4f,
                            modifier = Modifier.fillMaxSize()
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "\"${profile.motivationalQuote}\"",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(context, LockOverlayActivity::class.java).apply {
                                        putExtra(LockOverlayActivity.EXTRA_REASON, "Lock Screen Preview")
                                        putExtra(LockOverlayActivity.EXTRA_TARGET_NAME, "Calm Break")
                                    }
                                    context.startActivity(intent)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier.testTag("preview_lock_screen_button")
                            ) {
                                Icon(Icons.Filled.ScreenLockPortrait, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Preview Lock Screen")
                            }
                        }
                    }
                }
            }
        }

        // Daily Calls & Messages Quick Strip + Sensitive Incident Test
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Today's Safety Pulse",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tracked today: $todayCalls call events • $todayMessages message alerts • ${alerts.size} sensitive flags",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (alerts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        alerts.forEach { alert ->
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Detected: \"${alert.targetName}\"",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = alert.detailNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (isParent) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onTriggerSensitiveTest,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_sensitive_alert_button")
                        ) {
                            Text("Test Sensitive Content Alert (Mirror + Lock)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun PermissionChip(
    label: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (granted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            labelColor = if (granted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
            leadingIconContentColor = if (granted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
        )
    )
}
