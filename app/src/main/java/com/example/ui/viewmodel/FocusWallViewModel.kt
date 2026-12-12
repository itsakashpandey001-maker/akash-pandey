package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CachedPolicySnapshot
import com.example.data.local.PolicyCacheManager
import com.example.data.model.ActivityEntryType
import com.example.data.model.ActivityLogEntry
import com.example.data.model.AppBlockRule
import com.example.data.model.AppUsageStatItem
import com.example.data.model.BackupSnapshot
import com.example.data.model.BlockedKeywordRule
import com.example.data.model.BlockedSiteRule
import com.example.data.model.InstalledAppInfo
import com.example.data.model.KeywordSeverity
import com.example.data.model.ProtectionStatus
import com.example.data.model.RoleMode
import com.example.data.model.SiteCategory
import com.example.data.model.TimetableBlock
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperPreset
import com.example.data.remote.FocusWallRepository
import com.example.service.FocusMonitorService
import com.example.service.ScreenMirrorService
import com.example.util.DeviceMonitorUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FocusWallViewModel(
    private val repository: FocusWallRepository,
    private val policyCache: PolicyCacheManager,
    val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _selectedDayOffset = MutableStateFlow(0)
    val selectedDayOffset: StateFlow<Int> = _selectedDayOffset.asStateFlow()

    private val _deviceUsageStats = MutableStateFlow<List<AppUsageStatItem>>(emptyList())
    val deviceUsageStats: StateFlow<List<AppUsageStatItem>> = _deviceUsageStats.asStateFlow()

    private val _protectionStatus = MutableStateFlow(ProtectionStatus())
    val protectionStatus: StateFlow<ProtectionStatus> = _protectionStatus.asStateFlow()

    val localCacheSnapshot: StateFlow<CachedPolicySnapshot> = policyCache.snapshot

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .asUiState("Failed to load FocusWall profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val appRulesState: StateFlow<UiState<List<AppBlockRule>>> = repository.observeAppRules(currentUserId)
        .asUiState("Failed to load app rules")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val blockedSitesState: StateFlow<UiState<List<BlockedSiteRule>>> = repository.observeBlockedSites(currentUserId)
        .asUiState("Failed to load blocked websites")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val blockedKeywordsState: StateFlow<UiState<List<BlockedKeywordRule>>> = repository.observeBlockedKeywords(currentUserId)
        .asUiState("Failed to load sensitive keywords")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val timetablesState: StateFlow<UiState<List<TimetableBlock>>> = repository.observeTimetables(currentUserId)
        .asUiState("Failed to load timetables")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activityLogsState: StateFlow<UiState<List<ActivityLogEntry>>> = repository.observeActivityLogs(currentUserId)
        .asUiState("Failed to load activity logs")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val backupsState: StateFlow<UiState<List<BackupSnapshot>>> = repository.observeBackups(currentUserId)
        .asUiState("Failed to load cloud backups")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(userEmail, userDisplayName)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to initialize profile" }
        }

        // Sync live cloud policy to local cache so Accessibility & Monitor services stay in sync offline too
        viewModelScope.launch {
            combine(
                profileState,
                appRulesState,
                blockedSitesState,
                blockedKeywordsState,
                timetablesState
            ) { profileUi, appsUi, sitesUi, kwUi, ttUi ->
                val profile = (profileUi as? UiState.Success)?.data
                val apps = (appsUi as? UiState.Success)?.data.orEmpty()
                val sites = (sitesUi as? UiState.Success)?.data.orEmpty()
                val kws = (kwUi as? UiState.Success)?.data.orEmpty()
                val tts = (ttUi as? UiState.Success)?.data.orEmpty()
                listOf(profile, apps, sites, kws, tts)
            }.collect { tuple ->
                @Suppress("UNCHECKED_CAST")
                val profile = tuple[0] as? UserProfile
                @Suppress("UNCHECKED_CAST")
                val apps = tuple[1] as List<AppBlockRule>
                @Suppress("UNCHECKED_CAST")
                val sites = tuple[2] as List<BlockedSiteRule>
                @Suppress("UNCHECKED_CAST")
                val kws = tuple[3] as List<BlockedKeywordRule>
                @Suppress("UNCHECKED_CAST")
                val tts = tuple[4] as List<TimetableBlock>
                if (profile != null) {
                    policyCache.updateFromCloud(
                        userId = currentUserId,
                        profile = profile,
                        appRules = apps,
                        blockedSites = sites,
                        blockedKeywords = kws,
                        timetables = tts
                    )
                }
            }
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun postMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun refreshDeviceTelemetry(context: Context) {
        viewModelScope.launch {
            val appCtx = context.applicationContext
            val status = withContext(Dispatchers.IO) { DeviceMonitorUtils.collectProtectionStatus(appCtx) }
            _protectionStatus.value = status
            val apps = withContext(Dispatchers.IO) { DeviceMonitorUtils.getInstalledLaunchableApps(appCtx) }
            _installedApps.value = apps
            val stats = withContext(Dispatchers.IO) {
                DeviceMonitorUtils.queryDailyAppUsage(appCtx, _selectedDayOffset.value)
            }
            _deviceUsageStats.value = stats
            if (_selectedDayOffset.value == 0 && stats.isNotEmpty()) {
                policyCache.updateLiveUsage(stats.associate { it.packageName to it.minutesUsed })
            }
            val currentProfile = (profileState.value as? UiState.Success)?.data
            if (currentProfile?.backgroundGuardEnabled == true && !FocusMonitorService.isRunning) {
                runCatching { FocusMonitorService.start(appCtx) }
            }
        }
    }

    fun selectDayOffset(context: Context, offset: Int) {
        _selectedDayOffset.value = offset
        viewModelScope.launch {
            val stats = withContext(Dispatchers.IO) {
                DeviceMonitorUtils.queryDailyAppUsage(context.applicationContext, offset)
            }
            _deviceUsageStats.value = stats
        }
    }

    fun verifyParentPin(pin: String): Boolean = policyCache.verifyPin(pin)

    fun hasPinConfigured(): Boolean = policyCache.snapshot.value.profile.pinHash.isNotBlank()

    fun setParentPin(newPin: String) {
        if (newPin.length < 4) {
            _statusMessage.value = "PIN must be at least 4 digits"
            return
        }
        val hash = PolicyCacheManager.sha256(newPin)
        updateProfile(mapOf("pinHash" to hash), "Parent PIN updated")
    }

    fun switchRoleMode(mode: RoleMode) {
        updateProfile(mapOf("roleMode" to mode.name), "Switched to ${mode.name.lowercase().replaceFirstChar { it.uppercase() }} mode")
    }

    fun toggleScrollLock(enabled: Boolean) {
        updateProfile(mapOf("scrollLockEnabled" to enabled), if (enabled) "Scroll Lock enabled" else "Scroll Lock paused")
    }

    fun toggleAdultFilter(enabled: Boolean) {
        updateProfile(mapOf("adultFilterEnabled" to enabled), if (enabled) "Adult content filter active" else "Adult content filter off")
    }

    fun toggleSchoolMode(enabled: Boolean) {
        updateProfile(mapOf("schoolModeEnabled" to enabled), if (enabled) "School Mode activated" else "School Mode turned off")
    }

    fun toggleRemoteLock(context: Context, active: Boolean) {
        updateProfile(mapOf("remoteLockActive" to active), if (active) "Remote Lock activated" else "Remote Lock released")
        if (active) {
            viewModelScope.launch {
                repository.logActivityEvent(
                    entryType = ActivityEntryType.BLOCK_EVENT,
                    targetName = "Remote Parent Lock",
                    detailNote = "Parent locked device remotely",
                    triggeredRemoteLock = true
                )
            }
        } else {
            viewModelScope.launch { policyCache.grantTemporaryBypass(2) }
        }
    }

    fun toggleMirroring(context: Context, active: Boolean) {
        updateProfile(mapOf("mirroringActive" to active), if (active) "Live Screen Mirroring started" else "Screen Mirroring stopped")
        if (active) {
            if (ScreenMirrorService.hasConsentToken()) {
                ScreenMirrorService.start(context.applicationContext)
            }
        } else {
            ScreenMirrorService.stop(context.applicationContext)
        }
    }

    fun toggleDiscreetMode(context: Context, enabled: Boolean) {
        runCatching { DeviceMonitorUtils.setDiscreetLauncherMode(context.applicationContext, enabled) }
            .onSuccess {
                updateProfile(
                    mapOf("discreetModeEnabled" to enabled),
                    if (enabled) "Stealth mode active: launcher icon changed to Study Notes"
                    else "Standard FocusWall launcher icon restored"
                )
            }
            .onFailure {
                _statusMessage.value = "Unable to switch launcher alias: ${it.localizedMessage}"
            }
    }

    fun toggleBackgroundGuard(context: Context, enabled: Boolean) {
        updateProfile(mapOf("backgroundGuardEnabled" to enabled), if (enabled) "Background guard enabled" else "Background guard paused")
        if (enabled) {
            runCatching { FocusMonitorService.start(context.applicationContext) }
        } else {
            runCatching { FocusMonitorService.stop(context.applicationContext) }
        }
    }

    fun toggleUninstallGuard(enabled: Boolean) {
        updateProfile(mapOf("uninstallGuardEnabled" to enabled), if (enabled) "Uninstall & update guard enabled" else "Uninstall guard paused")
    }

    fun toggleAutoSensitiveResponse(mirror: Boolean, lock: Boolean) {
        updateProfile(
            mapOf("autoMirrorOnSensitive" to mirror, "autoRemoteLockOnSensitive" to lock),
            "Sensitive alert automation saved"
        )
    }

    fun updateProfileCustomization(
        childName: String,
        parentName: String,
        wallpaperPreset: WallpaperPreset,
        customWallpaperUri: String?,
        motivationalQuote: String
    ) {
        val cleanChild = childName.trim().ifBlank { "Alex" }.take(50)
        val cleanParent = parentName.trim().ifBlank { "Parent" }.take(50)
        val cleanQuote = motivationalQuote.trim().take(200)
        updateProfile(
            mapOf(
                "childName" to cleanChild,
                "parentName" to cleanParent,
                "wallpaperPreset" to wallpaperPreset.name,
                "customWallpaperUri" to customWallpaperUri?.take(500),
                "motivationalQuote" to cleanQuote
            ),
            "Profile & motivational lock screen updated"
        )
    }

    fun saveAppRule(rule: AppBlockRule) {
        viewModelScope.launch {
            repository.saveAppRule(rule)
                .onSuccess { _statusMessage.value = "Saved rule for ${rule.appName}" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save rule" }
        }
    }

    fun deleteAppRule(ruleId: String) {
        viewModelScope.launch {
            repository.deleteAppRule(ruleId)
                .onSuccess { _statusMessage.value = "App rule removed" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete rule" }
        }
    }

    fun addBlockedSite(domain: String, category: SiteCategory) {
        viewModelScope.launch {
            repository.addBlockedSite(domain, category)
                .onSuccess { _statusMessage.value = "Website added to blocklist" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to block website" }
        }
    }

    fun toggleBlockedSite(siteId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleBlockedSite(siteId, enabled)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update site" }
        }
    }

    fun deleteBlockedSite(siteId: String) {
        viewModelScope.launch {
            repository.deleteBlockedSite(siteId)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to remove site" }
        }
    }

    fun addBlockedKeyword(keyword: String, severity: KeywordSeverity) {
        viewModelScope.launch {
            repository.addBlockedKeyword(keyword, severity)
                .onSuccess { _statusMessage.value = "Sensitive keyword \"$keyword\" added" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to add keyword" }
        }
    }

    fun toggleBlockedKeyword(keywordId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleBlockedKeyword(keywordId, enabled)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update keyword" }
        }
    }

    fun deleteBlockedKeyword(keywordId: String) {
        viewModelScope.launch {
            repository.deleteBlockedKeyword(keywordId)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to remove keyword" }
        }
    }

    fun saveTimetable(slot: TimetableBlock) {
        viewModelScope.launch {
            repository.saveTimetable(slot)
                .onSuccess { _statusMessage.value = "Timetable \"${slot.title}\" saved" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save timetable" }
        }
    }

    fun deleteTimetable(slotId: String) {
        viewModelScope.launch {
            repository.deleteTimetable(slotId)
                .onSuccess { _statusMessage.value = "Timetable deleted" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete timetable" }
        }
    }

    fun triggerSensitiveContentIncident(context: Context, keyword: String, sourceApp: String) {
        val profile = (profileState.value as? UiState.Success)?.data ?: UserProfile()
        val shouldMirror = profile.autoMirrorOnSensitive
        val shouldLock = profile.autoRemoteLockOnSensitive
        viewModelScope.launch {
            policyCache.triggerSensitiveContentLock(keyword, shouldMirror, shouldLock)
            repository.updateProfileFields(
                mapOf(
                    "mirroringActive" to (profile.mirroringActive || shouldMirror),
                    "remoteLockActive" to (profile.remoteLockActive || shouldLock)
                )
            )
            repository.logActivityEvent(
                entryType = ActivityEntryType.SENSITIVE_ALERT,
                targetName = keyword,
                packageName = sourceApp,
                countValue = 1,
                detailNote = "Sensitive keyword detected in $sourceApp; safety response triggered",
                triggeredMirroring = shouldMirror,
                triggeredRemoteLock = shouldLock
            )
            if (shouldMirror && ScreenMirrorService.hasConsentToken()) {
                ScreenMirrorService.start(context.applicationContext)
            }
            _statusMessage.value = "Sensitive alert logged & safety lock triggered"
        }
    }

    fun syncDailyActivitySnapshotToCloud() {
        viewModelScope.launch {
            val stats = _deviceUsageStats.value
            val cache = policyCache.snapshot.value
            stats.take(5).forEach { item ->
                repository.logActivityEvent(
                    entryType = ActivityEntryType.APP_USAGE,
                    targetName = item.appName,
                    packageName = item.packageName,
                    durationMinutes = item.minutesUsed,
                    countValue = item.launchCount,
                    detailNote = "Daily app usage synced from device"
                )
            }
            repository.logActivityEvent(
                entryType = ActivityEntryType.CALL_SUMMARY,
                targetName = "Daily Calls",
                countValue = cache.todayCallCount,
                detailNote = "Call notifications tracked today"
            )
            repository.logActivityEvent(
                entryType = ActivityEntryType.MESSAGE_SUMMARY,
                targetName = "Daily Messages",
                countValue = cache.todayMessageCount,
                detailNote = "Message notifications tracked today"
            )
            _statusMessage.value = "Daily activity synced to parent cloud monitor"
        }
    }

    fun createCloudBackup(label: String) {
        viewModelScope.launch {
            val snapshot = policyCache.snapshot.value
            repository.createCloudBackup(label, snapshot)
                .onSuccess { _statusMessage.value = "Cloud backup saved" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Backup failed" }
        }
    }

    fun restoreCloudBackup(backup: BackupSnapshot) {
        viewModelScope.launch {
            repository.restoreFromBackupJson(backup.payloadJson)
                .onSuccess { _statusMessage.value = "Restored backup \"${backup.label}\"" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Restore failed" }
        }
    }

    fun deleteCloudBackup(backupId: String) {
        viewModelScope.launch {
            repository.deleteBackup(backupId)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete backup" }
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = PolicyCacheManager.encodePolicyJson(policyCache.snapshot.value)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray())
                    } ?: error("Cannot open destination file")
                }
            }.onSuccess {
                _statusMessage.value = "Backup file exported"
            }.onFailure {
                _statusMessage.value = "Export failed: ${it.localizedMessage}"
            }
        }
    }

    fun importBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Cannot read backup file")
                }
            }.onSuccess { json ->
                repository.restoreFromBackupJson(json)
                    .onSuccess { _statusMessage.value = "Backup restored from file" }
                    .onFailure { _statusMessage.value = it.localizedMessage ?: "Restore failed" }
            }.onFailure {
                _statusMessage.value = "Import failed: ${it.localizedMessage}"
            }
        }
    }

    fun handleScreenMirrorPermissionResult(context: Context, resultCode: Int, data: Intent?) {
        ScreenMirrorService.storeConsentToken(resultCode, data)
        refreshDeviceTelemetry(context)
        if (ScreenMirrorService.hasConsentToken()) {
            _statusMessage.value = "Screen Mirroring safety consent enabled"
        } else {
            _statusMessage.value = "Screen Mirroring consent was cancelled"
        }
    }

    private fun updateProfile(fields: Map<String, Any?>, successMsg: String) {
        viewModelScope.launch {
            repository.updateProfileFields(fields)
                .onSuccess { _statusMessage.value = successMsg }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("FocusWallVM", fallbackError, rootError)
                emit(UiState.Error(rootError.message ?: fallbackError))
            }
}
