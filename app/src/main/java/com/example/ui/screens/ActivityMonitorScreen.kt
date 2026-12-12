package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityEntryType
import com.example.data.model.ActivityLogEntry
import com.example.data.model.AppUsageStatItem
import com.example.data.model.ProtectionStatus
import com.example.ui.components.SectionHeader
import com.example.util.DeviceMonitorUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityMonitorScreen(
    selectedDayOffset: Int,
    deviceUsageStats: List<AppUsageStatItem>,
    activityLogs: List<ActivityLogEntry>,
    todayCalls: Int,
    todayMessages: Int,
    protectionStatus: ProtectionStatus,
    onSelectDayOffset: (Int) -> Unit,
    onSyncActivityToCloud: () -> Unit
) {
    val context = LocalContext.current
    val totalMinutes = deviceUsageStats.sumOf { it.minutesUsed }
    val sensitiveCount = activityLogs.count { it.entryTypeEnum() == ActivityEntryType.SENSITIVE_ALERT }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Daily Activity Monitor",
                    subtitle = "App-wise, day, time, call & message activity",
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onSyncActivityToCloud,
                    modifier = Modifier.testTag("sync_activity_button")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sync")
                }
            }
        }

        // Day selector chips
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Today", 1 to "Yesterday", 2 to "2 Days Ago").forEach { (offset, label) ->
                    FilterChip(
                        selected = selectedDayOffset == offset,
                        onClick = { onSelectDayOffset(offset) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("day_chip_$offset")
                    )
                }
            }
        }

        // 4 Summary Metric Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    icon = Icons.Filled.AccessTime,
                    label = "Screen Time",
                    value = "${totalMinutes}m",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Filled.Call,
                    label = "Calls",
                    value = "$todayCalls",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Filled.Message,
                    label = "Messages",
                    value = "$todayMessages",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Filled.Warning,
                    label = "Alerts",
                    value = "$sensitiveCount",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Permission callouts if Usage Access or Notification Listener missing
        if (!protectionStatus.usageAccessGranted || !protectionStatus.notificationListenerEnabled) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Enable Live Device Telemetry",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (!protectionStatus.usageAccessGranted) {
                            Button(
                                onClick = { DeviceMonitorUtils.openUsageAccessSettings(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Grant Usage Access (App & Time Stats)")
                            }
                        }
                        if (!protectionStatus.notificationListenerEnabled) {
                            FilledTonalButton(
                                onClick = { DeviceMonitorUtils.openNotificationListenerSettings(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Enable Call & Message Monitor")
                            }
                        }
                    }
                }
            }
        }

        // App-wise usage bar chart
        if (deviceUsageStats.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "App-Wise Screen Time",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val topApps = deviceUsageStats.take(5)
                        val maxMin = (topApps.maxOfOrNull { it.minutesUsed } ?: 1).coerceAtLeast(1)
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        val accentColor = MaterialTheme.colorScheme.tertiary

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        ) {
                            val barCount = topApps.size
                            val slotWidth = size.width / barCount.coerceAtLeast(1)
                            val barWidth = (slotWidth * 0.48f).coerceAtMost(48.dp.toPx())
                            topApps.forEachIndexed { idx, app ->
                                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(x, 0f),
                                    size = Size(barWidth, size.height),
                                    cornerRadius = CornerRadius(10.dp.toPx())
                                )
                                val ratio = (app.minutesUsed.toFloat() / maxMin.toFloat()).coerceIn(0.08f, 1f)
                                val barH = size.height * ratio
                                drawRoundRect(
                                    color = if (idx == 0) accentColor else primaryColor,
                                    topLeft = Offset(x, size.height - barH),
                                    size = Size(barWidth, barH),
                                    cornerRadius = CornerRadius(10.dp.toPx())
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            topApps.forEach { app ->
                                Text(
                                    text = "${app.appName.take(7)}\n${app.minutesUsed}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "App-Wise Breakdown")
        }

        if (deviceUsageStats.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "No recorded app usage for this day yet. Grant Usage Access above or check synced cloud logs below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(deviceUsageStats.take(15), key = { it.packageName }) { item ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(item.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${item.minutesUsed} min",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Synced Activity, Call, Message & Alert Log",
                subtitle = "Real-time cloud stream for remote parent monitoring"
            )
        }

        items(activityLogs.take(20), key = { it.id.ifBlank { "${it.entryType}_${it.targetName}_${it.createdAt}" } }) { log ->
            val isAlert = log.entryTypeEnum() == ActivityEntryType.SENSITIVE_ALERT
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isAlert) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (log.entryTypeEnum()) {
                            ActivityEntryType.CALL_SUMMARY -> Icons.Filled.Call
                            ActivityEntryType.MESSAGE_SUMMARY -> Icons.Filled.Message
                            ActivityEntryType.SENSITIVE_ALERT -> Icons.Filled.Warning
                            ActivityEntryType.BLOCK_EVENT -> Icons.Filled.NotificationsActive
                            ActivityEntryType.APP_USAGE -> Icons.Filled.Apps
                        },
                        contentDescription = null,
                        tint = if (isAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${log.targetName} (${log.dateKey})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = log.detailNote.ifBlank { log.entryType },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (log.triggeredMirroring || log.triggeredRemoteLock) {
                            Text(
                                text = buildString {
                                    if (log.triggeredMirroring) append("Mirroring Triggered ")
                                    if (log.triggeredRemoteLock) append("• Remote Locked")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Text(
                        text = if (log.durationMinutes > 0) "${log.durationMinutes}m" else "${log.countValue}x",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
