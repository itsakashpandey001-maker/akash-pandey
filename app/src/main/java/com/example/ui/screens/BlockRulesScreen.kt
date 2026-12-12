package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NoAdultContent
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppBlockRule
import com.example.data.model.AppRuleType
import com.example.data.model.BlockedKeywordRule
import com.example.data.model.BlockedSiteRule
import com.example.data.model.InstalledAppInfo
import com.example.data.model.KeywordSeverity
import com.example.data.model.SiteCategory
import com.example.data.model.TimetableBlock
import com.example.data.model.TimetableModeTag
import com.example.data.model.UserProfile
import com.example.ui.components.GuardSwitchCard
import com.example.util.DeviceMonitorUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockRulesScreen(
    profile: UserProfile,
    appRules: List<AppBlockRule>,
    blockedSites: List<BlockedSiteRule>,
    blockedKeywords: List<BlockedKeywordRule>,
    timetables: List<TimetableBlock>,
    installedApps: List<InstalledAppInfo>,
    onRequestParentAction: (() -> Unit) -> Unit,
    onSaveAppRule: (AppBlockRule) -> Unit,
    onDeleteAppRule: (String) -> Unit,
    onAddBlockedSite: (String, SiteCategory) -> Unit,
    onToggleBlockedSite: (String, Boolean) -> Unit,
    onDeleteBlockedSite: (String) -> Unit,
    onAddBlockedKeyword: (String, KeywordSeverity) -> Unit,
    onToggleBlockedKeyword: (String, Boolean) -> Unit,
    onDeleteBlockedKeyword: (String) -> Unit,
    onSaveTimetable: (TimetableBlock) -> Unit,
    onDeleteTimetable: (String) -> Unit,
    onToggleAdultFilter: (Boolean) -> Unit,
    onToggleSchoolMode: (Boolean) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddAppDialog by remember { mutableStateOf(false) }
    var showAddSiteDialog by remember { mutableStateOf(false) }
    var showAddKeywordDialog by remember { mutableStateOf(false) }
    var showAddTimetableDialog by remember { mutableStateOf(false) }

    val tabs = listOf("Apps", "Timetable", "Sites & Adult", "Keywords")

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    onRequestParentAction {
                        when (selectedTab) {
                            0 -> showAddAppDialog = true
                            1 -> showAddTimetableDialog = true
                            2 -> showAddSiteDialog = true
                            3 -> showAddKeywordDialog = true
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_rule_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add blocking rule")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("rules_tab_$index")
                    )
                }
            }

            when (selectedTab) {
                0 -> AppRulesTab(
                    appRules = appRules,
                    onToggleRule = { rule, enabled ->
                        onRequestParentAction { onSaveAppRule(rule.copy(enabled = enabled)) }
                    },
                    onToggleSchoolBlocked = { rule, schoolBlocked ->
                        onRequestParentAction { onSaveAppRule(rule.copy(schoolBlocked = schoolBlocked)) }
                    },
                    onDeleteRule = { id ->
                        onRequestParentAction { onDeleteAppRule(id) }
                    }
                )
                1 -> TimetableTab(
                    profile = profile,
                    timetables = timetables,
                    onToggleSchoolMode = { enabled ->
                        onRequestParentAction { onToggleSchoolMode(enabled) }
                    },
                    onToggleSlot = { slot, enabled ->
                        onRequestParentAction { onSaveTimetable(slot.copy(enabled = enabled)) }
                    },
                    onDeleteSlot = { id ->
                        onRequestParentAction { onDeleteTimetable(id) }
                    }
                )
                2 -> SitesTab(
                    adultFilterEnabled = profile.adultFilterEnabled,
                    sites = blockedSites,
                    onToggleAdultFilter = { enabled ->
                        onRequestParentAction { onToggleAdultFilter(enabled) }
                    },
                    onToggleSite = { id, enabled ->
                        onRequestParentAction { onToggleBlockedSite(id, enabled) }
                    },
                    onDeleteSite = { id ->
                        onRequestParentAction { onDeleteBlockedSite(id) }
                    }
                )
                3 -> KeywordsTab(
                    keywords = blockedKeywords,
                    onToggleKeyword = { id, enabled ->
                        onRequestParentAction { onToggleBlockedKeyword(id, enabled) }
                    },
                    onDeleteKeyword = { id ->
                        onRequestParentAction { onDeleteBlockedKeyword(id) }
                    }
                )
            }
        }
    }

    if (showAddAppDialog) {
        AddAppRuleDialog(
            installedApps = installedApps,
            onDismiss = { showAddAppDialog = false },
            onSave = { rule ->
                onSaveAppRule(rule)
                showAddAppDialog = false
            }
        )
    }

    if (showAddTimetableDialog) {
        AddTimetableDialog(
            onDismiss = { showAddTimetableDialog = false },
            onSave = { slot ->
                onSaveTimetable(slot)
                showAddTimetableDialog = false
            }
        )
    }

    if (showAddSiteDialog) {
        AddSiteDialog(
            onDismiss = { showAddSiteDialog = false },
            onSave = { domain, category ->
                onAddBlockedSite(domain, category)
                showAddSiteDialog = false
            }
        )
    }

    if (showAddKeywordDialog) {
        AddKeywordDialog(
            onDismiss = { showAddKeywordDialog = false },
            onSave = { word, severity ->
                onAddBlockedKeyword(word, severity)
                showAddKeywordDialog = false
            }
        )
    }
}

@Composable
private fun AppRulesTab(
    appRules: List<AppBlockRule>,
    onToggleRule: (AppBlockRule, Boolean) -> Unit,
    onToggleSchoolBlocked: (AppBlockRule, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (appRules.isEmpty()) {
            item {
                EmptyRuleHint(
                    icon = Icons.Filled.Apps,
                    title = "No app rules yet",
                    subtitle = "Tap + to block an app by daily limit, timetable, always, or custom hours."
                )
            }
        }
        items(appRules, key = { it.id.ifBlank { it.packageName } }) { rule ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rule.appName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when (rule.ruleTypeEnum()) {
                                    AppRuleType.ALWAYS -> "Always blocked"
                                    AppRuleType.DAILY_LIMIT -> "Daily limit: ${rule.dailyLimitMinutes} min (used ${rule.usedMinutesToday}m)"
                                    AppRuleType.TIMETABLE -> "Timetable: ${DeviceMonitorUtils.formatMinutesOfDay(rule.scheduleStartMinutes)} - ${DeviceMonitorUtils.formatMinutesOfDay(rule.scheduleEndMinutes)}"
                                    AppRuleType.CUSTOM -> "Custom schedule (${DeviceMonitorUtils.formatMinutesOfDay(rule.scheduleStartMinutes)} - ${DeviceMonitorUtils.formatMinutesOfDay(rule.scheduleEndMinutes)})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { onToggleRule(rule, it) }
                        )
                        IconButton(onClick = { onDeleteRule(rule.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete ${rule.appName} rule")
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    FilterChip(
                        selected = rule.schoolBlocked,
                        onClick = { onToggleSchoolBlocked(rule, !rule.schoolBlocked) },
                        label = { Text(if (rule.schoolBlocked) "Blocked in School Mode" else "Allowed in School Mode") }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimetableTab(
    profile: UserProfile,
    timetables: List<TimetableBlock>,
    onToggleSchoolMode: (Boolean) -> Unit,
    onToggleSlot: (TimetableBlock, Boolean) -> Unit,
    onDeleteSlot: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            GuardSwitchCard(
                title = "School Mode Master Block",
                subtitle = "Blocks all school-flagged apps & social feeds (${DeviceMonitorUtils.formatMinutesOfDay(profile.schoolStartMinutes)} - ${DeviceMonitorUtils.formatMinutesOfDay(profile.schoolEndMinutes)}).",
                icon = Icons.Filled.Schedule,
                checked = profile.schoolModeEnabled,
                onCheckedChange = onToggleSchoolMode
            )
        }
        if (timetables.isEmpty()) {
            item {
                EmptyRuleHint(
                    icon = Icons.Filled.Schedule,
                    title = "No custom timetables",
                    subtitle = "Tap + to add School, Study, or Sleep schedules with Parent PIN protection."
                )
            }
        }
        items(timetables, key = { it.id.ifBlank { it.title } }) { slot ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${slot.title} (${slot.modeTag})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${DeviceMonitorUtils.formatMinutesOfDay(slot.startMinutes)} – ${DeviceMonitorUtils.formatMinutesOfDay(slot.endMinutes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = buildString {
                                if (slot.blockAllSocial) append("Blocks Social")
                                if (slot.blockAllSocial && slot.blockBrowsers) append(" • ")
                                if (slot.blockBrowsers) append("Blocks Browsers")
                            }.ifBlank { "Custom app rules only" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Switch(checked = slot.enabled, onCheckedChange = { onToggleSlot(slot, it) })
                    IconButton(onClick = { onDeleteSlot(slot.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${slot.title}")
                    }
                }
            }
        }
    }
}

@Composable
private fun SitesTab(
    adultFilterEnabled: Boolean,
    sites: List<BlockedSiteRule>,
    onToggleAdultFilter: (Boolean) -> Unit,
    onToggleSite: (String, Boolean) -> Unit,
    onDeleteSite: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            GuardSwitchCard(
                title = "Adult Content Website Filter",
                subtitle = "Automatically blocks adult domains and NSFW search URLs across browsers.",
                icon = Icons.Filled.NoAdultContent,
                checked = adultFilterEnabled,
                onCheckedChange = onToggleAdultFilter
            )
        }
        if (sites.isEmpty()) {
            item {
                EmptyRuleHint(
                    icon = Icons.Filled.Language,
                    title = "No custom blocked websites",
                    subtitle = "Tap + to add specific domains like youtube.com/shorts or distraction sites."
                )
            }
        }
        items(sites, key = { it.id.ifBlank { it.domain } }) { site ->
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
                        Text(site.domain, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(site.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Switch(checked = site.enabled, onCheckedChange = { onToggleSite(site.id, it) })
                    IconButton(onClick = { onDeleteSite(site.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove ${site.domain}")
                    }
                }
            }
        }
    }
}

@Composable
private fun KeywordsTab(
    keywords: List<BlockedKeywordRule>,
    onToggleKeyword: (String, Boolean) -> Unit,
    onDeleteKeyword: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "When a sensitive keyword appears on screen or in messages, FocusWall logs it, starts Screen Mirroring, and locks the device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
        items(keywords, key = { it.id.ifBlank { it.keyword } }) { kw ->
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
                        Text("\"${kw.keyword}\"", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = when (kw.severityEnum()) {
                                KeywordSeverity.WARN -> "Warn & Log"
                                KeywordSeverity.BLOCK_AND_LOCK -> "Block & Lock Screen"
                                KeywordSeverity.MIRROR_AND_LOCK -> "Screen Mirror + Remote Lock"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Switch(checked = kw.enabled, onCheckedChange = { onToggleKeyword(kw.id, it) })
                    IconButton(onClick = { onDeleteKeyword(kw.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete keyword ${kw.keyword}")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyRuleHint(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddAppRuleDialog(
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (AppBlockRule) -> Unit
) {
    var selectedPkg by remember { mutableStateOf(installedApps.firstOrNull()?.packageName ?: "com.google.android.youtube") }
    var customAppName by remember { mutableStateOf(installedApps.firstOrNull()?.appName ?: "YouTube") }
    var customPkgInput by remember { mutableStateOf("") }
    var ruleType by remember { mutableStateOf(AppRuleType.DAILY_LIMIT) }
    var limitMinutes by remember { mutableIntStateOf(30) }
    var startHour by remember { mutableIntStateOf(8) }
    var endHour by remember { mutableIntStateOf(15) }
    var schoolBlocked by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add App Block Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (installedApps.isNotEmpty()) {
                    Text("Pick Installed App:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        installedApps.take(6).forEach { app ->
                            FilterChip(
                                selected = selectedPkg == app.packageName && customPkgInput.isBlank(),
                                onClick = {
                                    selectedPkg = app.packageName
                                    customAppName = app.appName
                                    customPkgInput = ""
                                },
                                label = { Text(app.appName) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customAppName,
                    onValueChange = { customAppName = it },
                    label = { Text("App Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customPkgInput,
                    onValueChange = { customPkgInput = it },
                    label = { Text("Or Package ID (optional)") },
                    placeholder = { Text(selectedPkg) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Blocking Mode:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppRuleType.entries.forEach { type ->
                        FilterChip(
                            selected = ruleType == type,
                            onClick = { ruleType = type },
                            label = { Text(type.name.replace('_', ' ')) }
                        )
                    }
                }
                if (ruleType == AppRuleType.DAILY_LIMIT) {
                    Text("Daily Limit: $limitMinutes minutes", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = limitMinutes.toFloat(),
                        onValueChange = { limitMinutes = it.toInt() },
                        valueRange = 5f..240f
                    )
                }
                if (ruleType == AppRuleType.TIMETABLE || ruleType == AppRuleType.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startHour.toString(),
                            onValueChange = { startHour = it.toIntOrNull()?.coerceIn(0, 23) ?: 0 },
                            label = { Text("Start Hr (0-23)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endHour.toString(),
                            onValueChange = { endHour = it.toIntOrNull()?.coerceIn(0, 23) ?: 0 },
                            label = { Text("End Hr (0-23)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                FilterChip(
                    selected = schoolBlocked,
                    onClick = { schoolBlocked = !schoolBlocked },
                    label = { Text("Block during School Mode") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pkg = customPkgInput.trim().ifBlank { selectedPkg }
                    val name = customAppName.trim().ifBlank { pkg }
                    onSave(
                        AppBlockRule(
                            packageName = pkg,
                            appName = name,
                            ruleType = ruleType.name,
                            dailyLimitMinutes = limitMinutes,
                            scheduleStartMinutes = startHour * 60,
                            scheduleEndMinutes = endHour * 60,
                            schoolBlocked = schoolBlocked
                        )
                    )
                }
            ) { Text("Save Rule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTimetableDialog(
    onDismiss: () -> Unit,
    onSave: (TimetableBlock) -> Unit
) {
    var title by remember { mutableStateOf("Homework Focus") }
    var modeTag by remember { mutableStateOf(TimetableModeTag.STUDY) }
    var startHour by remember { mutableIntStateOf(16) }
    var endHour by remember { mutableIntStateOf(18) }
    var blockSocial by remember { mutableStateOf(true) }
    var blockBrowsers by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Timetable Block") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Schedule Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TimetableModeTag.entries.forEach { tag ->
                        FilterChip(
                            selected = modeTag == tag,
                            onClick = { modeTag = tag },
                            label = { Text(tag.name) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startHour.toString(),
                        onValueChange = { startHour = it.toIntOrNull()?.coerceIn(0, 23) ?: 0 },
                        label = { Text("Start Hour") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHour.toString(),
                        onValueChange = { endHour = it.toIntOrNull()?.coerceIn(0, 23) ?: 0 },
                        label = { Text("End Hour") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = blockSocial,
                        onClick = { blockSocial = !blockSocial },
                        label = { Text("Block Social Apps") }
                    )
                    FilterChip(
                        selected = blockBrowsers,
                        onClick = { blockBrowsers = !blockBrowsers },
                        label = { Text("Block Browsers") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            TimetableBlock(
                                title = title,
                                modeTag = modeTag.name,
                                startMinutes = startHour * 60,
                                endMinutes = endHour * 60,
                                blockAllSocial = blockSocial,
                                blockBrowsers = blockBrowsers
                            )
                        )
                    }
                }
            ) { Text("Save Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddSiteDialog(
    onDismiss: () -> Unit,
    onSave: (String, SiteCategory) -> Unit
) {
    var domain by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SiteCategory.CUSTOM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Block Website") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("Domain or URL keyword") },
                    placeholder = { Text("e.g. instagram.com/reels") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SiteCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (domain.isNotBlank()) onSave(domain, category)
                }
            ) { Text("Block Site") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddKeywordDialog(
    onDismiss: () -> Unit,
    onSave: (String, KeywordSeverity) -> Unit
) {
    var keyword by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(KeywordSeverity.MIRROR_AND_LOCK) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Sensitive Keyword") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("Sensitive word or phrase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Action when detected:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeywordSeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = severity == sev,
                            onClick = { severity = sev },
                            label = {
                                Text(
                                    when (sev) {
                                        KeywordSeverity.WARN -> "Warn"
                                        KeywordSeverity.BLOCK_AND_LOCK -> "Lock"
                                        KeywordSeverity.MIRROR_AND_LOCK -> "Mirror + Lock"
                                    }
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (keyword.isNotBlank()) onSave(keyword, severity)
                }
            ) { Text("Save Keyword") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
