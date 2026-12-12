package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PolicyCacheManager
import com.example.data.model.BackupSnapshot
import com.example.data.model.ProtectionStatus
import com.example.data.model.UserProfile
import com.example.ui.components.GuardSwitchCard
import com.example.ui.components.SectionHeader
import com.example.util.DeviceMonitorUtils

@Composable
fun SettingsScreen(
    profile: UserProfile,
    userEmail: String,
    protectionStatus: ProtectionStatus,
    backups: List<BackupSnapshot>,
    hasPinConfigured: Boolean,
    onRequestParentAction: (() -> Unit) -> Unit,
    onOpenPinSetup: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onToggleUninstallGuard: (Boolean) -> Unit,
    onToggleBackgroundGuard: (Boolean) -> Unit,
    onToggleDiscreetMode: (Boolean) -> Unit,
    onToggleAutoSensitive: (mirror: Boolean, lock: Boolean) -> Unit,
    onRequestScreenMirrorConsent: () -> Unit,
    onCreateCloudBackup: (String) -> Unit,
    onRestoreCloudBackup: (BackupSnapshot) -> Unit,
    onDeleteCloudBackup: (String) -> Unit,
    onExportBackupUri: (android.net.Uri) -> Unit,
    onImportBackupUri: (android.net.Uri) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var showBackupDialog by remember { mutableStateOf(false) }
    var backupLabel by remember { mutableStateOf("Backup ${PolicyCacheManager.todayDateKey()}") }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackupUri(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackupUri(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Parental Settings & Security",
                subtitle = "PIN lock, tamper protection, stealth icon, and backups"
            )
        }

        // PIN & Uninstall / Update Protection
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("PIN & Uninstall Protection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = if (hasPinConfigured) "Parent PIN is active. Settings, rule edits, and uninstall attempts require your PIN."
                        else "No Parent PIN set yet. Set a 4-6 digit PIN to lock FocusWall settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (hasPinConfigured) onRequestParentAction(onOpenPinSetup) else onOpenPinSetup()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_pin_button")
                        ) {
                            Text(if (hasPinConfigured) "Change PIN" else "Set Parent PIN")
                        }
                        FilledTonalButton(
                            onClick = onRequestDeviceAdmin,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_device_admin_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (protectionStatus.deviceAdminActive) "Admin Active" else "Enable Admin")
                        }
                    }
                }
            }
        }

        item {
            GuardSwitchCard(
                title = "Prevent Uninstall & Update Removal",
                subtitle = "Blocks Settings -> App Info, Force Stop, and Uninstall Updates without Parent PIN.",
                icon = Icons.Filled.Security,
                checked = profile.uninstallGuardEnabled,
                onCheckedChange = { next -> onRequestParentAction { onToggleUninstallGuard(next) } },
                testTag = "switch_uninstall_guard"
            )
        }

        item {
            GuardSwitchCard(
                title = "Keep FocusWall Active in Background",
                subtitle = "Runs persistent guard service so Android doesn't pause limits in the background.",
                icon = Icons.Filled.BatteryChargingFull,
                checked = profile.backgroundGuardEnabled,
                onCheckedChange = { next -> onRequestParentAction { onToggleBackgroundGuard(next) } },
                testTag = "switch_background_guard"
            )
        }

        item {
            OutlinedButton(
                onClick = { DeviceMonitorUtils.openBatteryOptimizationSettings(context) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open Battery Optimization Exemption Settings")
            }
        }

        // Stealth / Hide FocusWall in Child App
        item {
            GuardSwitchCard(
                title = "Hide FocusWall Icon (Stealth Mode)",
                subtitle = "Switches the launcher icon & label to \"Study Notes\" on the child's home screen.",
                icon = Icons.Filled.VisibilityOff,
                checked = profile.discreetModeEnabled,
                onCheckedChange = { next -> onRequestParentAction { onToggleDiscreetMode(next) } },
                testTag = "switch_discreet_mode"
            )
        }

        // Sensitive Content Auto Mirror & Lock
        item {
            SectionHeader(
                title = "Sensitive Content Auto-Response",
                subtitle = "Action taken when blocked words or adult phrases appear"
            )
        }

        item {
            GuardSwitchCard(
                title = "Auto-Start Screen Mirroring",
                subtitle = "Activates live screen mirroring session when sensitive content is detected.",
                icon = Icons.Filled.Cast,
                checked = profile.autoMirrorOnSensitive,
                onCheckedChange = { next ->
                    onRequestParentAction { onToggleAutoSensitive(next, profile.autoRemoteLockOnSensitive) }
                }
            )
        }

        item {
            GuardSwitchCard(
                title = "Auto-Trigger Remote Lock",
                subtitle = "Locks the device with calming motivational wallpaper upon sensitive detection.",
                icon = Icons.Filled.PhonelinkLock,
                checked = profile.autoRemoteLockOnSensitive,
                onCheckedChange = { next ->
                    onRequestParentAction { onToggleAutoSensitive(profile.autoMirrorOnSensitive, next) }
                }
            )
        }

        item {
            FilledTonalButton(
                onClick = onRequestScreenMirrorConsent,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grant_mirror_consent_button")
            ) {
                Icon(Icons.Filled.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (protectionStatus.screenMirrorConsentReady) "Screen Mirroring Consent Ready"
                    else "Authorize Screen Mirroring Capture"
                )
            }
        }

        // Backup & Restore
        item {
            SectionHeader(
                title = "Backup & Restore",
                subtitle = "Save rules, timetables, and wallpaper settings to cloud or file"
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onRequestParentAction { showBackupDialog = true } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_cloud_backup_button")
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create Cloud Backup Snapshot")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onRequestParentAction {
                                    exportLauncher.launch("focuswall_backup_${PolicyCacheManager.todayDateKey()}.json")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(
                            onClick = {
                                onRequestParentAction {
                                    importLauncher.launch(arrayOf("application/json", "*/*"))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Import JSON")
                        }
                    }
                }
            }
        }

        items(backups, key = { it.id.ifBlank { it.label } }) { backup ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(backup.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${backup.ruleCount} rules & settings saved",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { onRequestParentAction { onRestoreCloudBackup(backup) } }
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Restore")
                    }
                    IconButton(onClick = { onRequestParentAction { onDeleteCloudBackup(backup.id) } }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete backup")
                    }
                }
            }
        }

        // Account & Remote Monitoring Login
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Remote Monitoring Account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Signed in as: ${userEmail.ifBlank { profile.email }}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Sign in with this same Google account on a parent device to view activity, toggle Remote Lock, and restore backups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { onRequestParentAction(onSignOut) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Create Cloud Backup") },
            text = {
                OutlinedTextField(
                    value = backupLabel,
                    onValueChange = { backupLabel = it },
                    label = { Text("Backup Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateCloudBackup(backupLabel)
                        showBackupDialog = false
                    }
                ) { Text("Save Backup") }
            },
            dismissButton = {
                TextButton(onClick = { showBackupDialog = false }) { Text("Cancel") }
            }
        )
    }
}
