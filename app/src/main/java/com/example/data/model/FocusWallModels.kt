package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RoleMode { PARENT, CHILD }
enum class WallpaperPreset { SUNRISE_PEAK, STARRY_FOCUS, ZEN_GARDEN, CUSTOM }
enum class AppRuleType { ALWAYS, DAILY_LIMIT, TIMETABLE, CUSTOM }
enum class SiteCategory { CUSTOM, ADULT, SOCIAL, GAMING, SHORTS }
enum class KeywordSeverity { WARN, BLOCK_AND_LOCK, MIRROR_AND_LOCK }
enum class TimetableModeTag { SCHOOL, STUDY, SLEEP, CUSTOM }
enum class ActivityEntryType { APP_USAGE, CALL_SUMMARY, MESSAGE_SUMMARY, SENSITIVE_ALERT, BLOCK_EVENT }

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val childName: String = "Alex",
    val parentName: String = "Parent",
    val email: String = "",
    val roleMode: String = RoleMode.PARENT.name,
    val pinHash: String = "",
    val wallpaperPreset: String = WallpaperPreset.SUNRISE_PEAK.name,
    val customWallpaperUri: String? = null,
    val motivationalQuote: String = "Take a deep breath. Small daily focus builds an extraordinary future.",
    val scrollLockEnabled: Boolean = true,
    val adultFilterEnabled: Boolean = true,
    val schoolModeEnabled: Boolean = false,
    val schoolStartMinutes: Int = 480,
    val schoolEndMinutes: Int = 900,
    val remoteLockActive: Boolean = false,
    val mirroringActive: Boolean = false,
    val autoMirrorOnSensitive: Boolean = true,
    val autoRemoteLockOnSensitive: Boolean = true,
    val discreetModeEnabled: Boolean = false,
    val backgroundGuardEnabled: Boolean = true,
    val uninstallGuardEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): RoleMode = enumValues<RoleMode>().firstOrNull { it.name == roleMode } ?: RoleMode.PARENT
    fun wallpaperEnum(): WallpaperPreset = enumValues<WallpaperPreset>().firstOrNull { it.name == wallpaperPreset } ?: WallpaperPreset.SUNRISE_PEAK
}

@Keep
@IgnoreExtraProperties
data class AppBlockRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val packageName: String = "",
    val appName: String = "",
    val ruleType: String = AppRuleType.DAILY_LIMIT.name,
    val dailyLimitMinutes: Int = 30,
    val usedMinutesToday: Int = 0,
    val scheduleStartMinutes: Int = 480,
    val scheduleEndMinutes: Int = 900,
    val daysMask: Int = 127,
    val enabled: Boolean = true,
    val schoolBlocked: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun ruleTypeEnum(): AppRuleType = enumValues<AppRuleType>().firstOrNull { it.name == ruleType } ?: AppRuleType.DAILY_LIMIT
}

@Keep
@IgnoreExtraProperties
data class BlockedSiteRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val domain: String = "",
    val category: String = SiteCategory.CUSTOM.name,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): SiteCategory = enumValues<SiteCategory>().firstOrNull { it.name == category } ?: SiteCategory.CUSTOM
}

@Keep
@IgnoreExtraProperties
data class BlockedKeywordRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val keyword: String = "",
    val severity: String = KeywordSeverity.MIRROR_AND_LOCK.name,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun severityEnum(): KeywordSeverity = enumValues<KeywordSeverity>().firstOrNull { it.name == severity } ?: KeywordSeverity.MIRROR_AND_LOCK
}

@Keep
@IgnoreExtraProperties
data class TimetableBlock(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "School Hours",
    val modeTag: String = TimetableModeTag.SCHOOL.name,
    val startMinutes: Int = 480,
    val endMinutes: Int = 900,
    val daysMask: Int = 31,
    val blockAllSocial: Boolean = true,
    val blockBrowsers: Boolean = false,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun modeTagEnum(): TimetableModeTag = enumValues<TimetableModeTag>().firstOrNull { it.name == modeTag } ?: TimetableModeTag.CUSTOM
}

@Keep
@IgnoreExtraProperties
data class ActivityLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val entryType: String = ActivityEntryType.APP_USAGE.name,
    val targetName: String = "",
    val packageName: String = "",
    val durationMinutes: Int = 0,
    val countValue: Int = 0,
    val detailNote: String = "",
    val triggeredMirroring: Boolean = false,
    val triggeredRemoteLock: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun entryTypeEnum(): ActivityEntryType = enumValues<ActivityEntryType>().firstOrNull { it.name == entryType } ?: ActivityEntryType.APP_USAGE
}

@Keep
@IgnoreExtraProperties
data class BackupSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val payloadJson: String = "{}",
    val ruleCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val categoryHint: String
)

data class AppUsageStatItem(
    val packageName: String,
    val appName: String,
    val minutesUsed: Int,
    val launchCount: Int
)

data class ProtectionStatus(
    val accessibilityEnabled: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val notificationListenerEnabled: Boolean = false,
    val deviceAdminActive: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val notificationsGranted: Boolean = false,
    val backgroundServiceRunning: Boolean = false,
    val screenMirrorConsentReady: Boolean = false
)
