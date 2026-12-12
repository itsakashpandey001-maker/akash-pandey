package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppBlockRule
import com.example.data.model.AppRuleType
import com.example.data.model.BlockedKeywordRule
import com.example.data.model.BlockedSiteRule
import com.example.data.model.KeywordSeverity
import com.example.data.model.TimetableBlock
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Context.focusWallDataStore: DataStore<Preferences> by preferencesDataStore(name = "focuswall_policy_cache")

data class CachedPolicySnapshot(
    val activeUserId: String = "",
    val profile: UserProfile = UserProfile(),
    val appRules: List<AppBlockRule> = emptyList(),
    val blockedSites: List<BlockedSiteRule> = emptyList(),
    val blockedKeywords: List<BlockedKeywordRule> = emptyList(),
    val timetables: List<TimetableBlock> = emptyList(),
    val liveUsageMinutes: Map<String, Int> = emptyMap(),
    val todayCallCount: Int = 0,
    val todayMessageCount: Int = 0,
    val lastDetectedSensitiveWord: String = "",
    val tempBypassUntilMillis: Long = 0L,
    val backgroundServiceActive: Boolean = false
)

class PolicyCacheManager(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.focusWallDataStore

    private val _snapshot = MutableStateFlow(CachedPolicySnapshot())
    val snapshot: StateFlow<CachedPolicySnapshot> = _snapshot.asStateFlow()

    private object Keys {
        val POLICY_JSON = stringPreferencesKey("policy_json")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val CALL_COUNT = intPreferencesKey("call_count")
        val MESSAGE_COUNT = intPreferencesKey("message_count")
        val COUNTER_DATE = stringPreferencesKey("counter_date")
        val BYPASS_UNTIL = longPreferencesKey("bypass_until")
        val MIRROR_ACTIVE = booleanPreferencesKey("mirror_active")
        val REMOTE_LOCK = booleanPreferencesKey("remote_lock")
    }

    suspend fun hydrateFromDisk() {
        val prefs = dataStore.data.first()
        val today = todayDateKey()
        val storedDate = prefs[Keys.COUNTER_DATE] ?: today
        val calls = if (storedDate == today) prefs[Keys.CALL_COUNT] ?: 0 else 0
        val msgs = if (storedDate == today) prefs[Keys.MESSAGE_COUNT] ?: 0 else 0
        val bypassUntil = prefs[Keys.BYPASS_UNTIL] ?: 0L
        val rawJson = prefs[Keys.POLICY_JSON]
        if (!rawJson.isNullOrBlank()) {
            runCatching { decodePolicyJson(rawJson) }.getOrNull()?.let { decoded ->
                _snapshot.value = decoded.copy(
                    todayCallCount = calls,
                    todayMessageCount = msgs,
                    tempBypassUntilMillis = bypassUntil
                )
                return
            }
        }
        _snapshot.value = _snapshot.value.copy(
            todayCallCount = calls,
            todayMessageCount = msgs,
            tempBypassUntilMillis = bypassUntil
        )
    }

    suspend fun updateFromCloud(
        userId: String,
        profile: UserProfile?,
        appRules: List<AppBlockRule>,
        blockedSites: List<BlockedSiteRule>,
        blockedKeywords: List<BlockedKeywordRule>,
        timetables: List<TimetableBlock>
    ) {
        val current = _snapshot.value
        val resolvedProfile = profile ?: current.profile
        val updated = current.copy(
            activeUserId = userId,
            profile = resolvedProfile,
            appRules = appRules,
            blockedSites = blockedSites,
            blockedKeywords = blockedKeywords,
            timetables = timetables
        )
        _snapshot.value = updated
        val serialized = encodePolicyJson(updated)
        dataStore.edit { prefs ->
            prefs[Keys.POLICY_JSON] = serialized
            prefs[Keys.PIN_HASH] = resolvedProfile.pinHash
            prefs[Keys.MIRROR_ACTIVE] = resolvedProfile.mirroringActive
            prefs[Keys.REMOTE_LOCK] = resolvedProfile.remoteLockActive
        }
    }

    suspend fun updateLiveUsage(usageMinutes: Map<String, Int>) {
        _snapshot.value = _snapshot.value.copy(liveUsageMinutes = usageMinutes)
    }

    fun setBackgroundServiceActive(active: Boolean) {
        _snapshot.value = _snapshot.value.copy(backgroundServiceActive = active)
    }

    suspend fun incrementCallCount() {
        val today = todayDateKey()
        var next = 1
        dataStore.edit { prefs ->
            val prevDate = prefs[Keys.COUNTER_DATE]
            val base = if (prevDate == today) (prefs[Keys.CALL_COUNT] ?: 0) else 0
            next = base + 1
            prefs[Keys.COUNTER_DATE] = today
            prefs[Keys.CALL_COUNT] = next
        }
        _snapshot.value = _snapshot.value.copy(todayCallCount = next)
    }

    suspend fun incrementMessageCount() {
        val today = todayDateKey()
        var next = 1
        dataStore.edit { prefs ->
            val prevDate = prefs[Keys.COUNTER_DATE]
            val base = if (prevDate == today) (prefs[Keys.MESSAGE_COUNT] ?: 0) else 0
            next = base + 1
            prefs[Keys.COUNTER_DATE] = today
            prefs[Keys.MESSAGE_COUNT] = next
        }
        _snapshot.value = _snapshot.value.copy(todayMessageCount = next)
    }

    suspend fun grantTemporaryBypass(minutes: Int = 5) {
        val until = System.currentTimeMillis() + minutes * 60_000L
        dataStore.edit { prefs -> prefs[Keys.BYPASS_UNTIL] = until }
        _snapshot.value = _snapshot.value.copy(tempBypassUntilMillis = until)
    }

    suspend fun triggerSensitiveContentLock(keyword: String, enableMirror: Boolean, enableLock: Boolean) {
        val current = _snapshot.value
        val nextProfile = current.profile.copy(
            mirroringActive = current.profile.mirroringActive || enableMirror,
            remoteLockActive = current.profile.remoteLockActive || enableLock
        )
        _snapshot.value = current.copy(
            profile = nextProfile,
            lastDetectedSensitiveWord = keyword
        )
        dataStore.edit { prefs ->
            prefs[Keys.MIRROR_ACTIVE] = nextProfile.mirroringActive
            prefs[Keys.REMOTE_LOCK] = nextProfile.remoteLockActive
        }
    }

    fun observePinHash(): Flow<String> = dataStore.data.map { it[Keys.PIN_HASH] ?: "" }

    fun evaluateAppBlocked(packageName: String): String? {
        val state = _snapshot.value
        if (packageName == appContext.packageName) return null
        if (System.currentTimeMillis() < state.tempBypassUntilMillis) return null

        val profile = state.profile
        if (profile.remoteLockActive) {
            return "Parent Remote Lock Active"
        }

        val nowCal = Calendar.getInstance()
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
        val dayBit = dayOfWeekMaskBit(nowCal.get(Calendar.DAY_OF_WEEK))

        // 1. Check School Mode
        val schoolInWindow = profile.schoolModeEnabled &&
            isMinuteInWindow(nowMinutes, profile.schoolStartMinutes, profile.schoolEndMinutes)

        // 2. Check active Timetable Blocks
        val activeTimetable = state.timetables.firstOrNull { slot ->
            slot.enabled &&
                (slot.daysMask and dayBit) != 0 &&
                isMinuteInWindow(nowMinutes, slot.startMinutes, slot.endMinutes)
        }

        if (activeTimetable != null) {
            if (activeTimetable.blockAllSocial && isKnownSocialPackage(packageName)) {
                return "${activeTimetable.title} (${activeTimetable.modeTag})"
            }
            if (activeTimetable.blockBrowsers && isKnownBrowserPackage(packageName)) {
                return "${activeTimetable.title} (${activeTimetable.modeTag})"
            }
        }

        // 3. Check per-app rules
        val matchingRule = state.appRules.firstOrNull { it.packageName == packageName && it.enabled }
        if (matchingRule != null) {
            if ((schoolInWindow || activeTimetable?.modeTag == "SCHOOL") && matchingRule.schoolBlocked) {
                return "School Hours Focus Guard"
            }
            return when (matchingRule.ruleTypeEnum()) {
                AppRuleType.ALWAYS -> "App Blocked by Parent"
                AppRuleType.DAILY_LIMIT -> {
                    val used = maxOf(
                        matchingRule.usedMinutesToday,
                        state.liveUsageMinutes[packageName] ?: 0
                    )
                    if (used >= matchingRule.dailyLimitMinutes && matchingRule.dailyLimitMinutes > 0) {
                        "Daily Limit Reached (${matchingRule.dailyLimitMinutes}m)"
                    } else null
                }
                AppRuleType.TIMETABLE, AppRuleType.CUSTOM -> {
                    if ((matchingRule.daysMask and dayBit) != 0 &&
                        isMinuteInWindow(nowMinutes, matchingRule.scheduleStartMinutes, matchingRule.scheduleEndMinutes)
                    ) {
                        "Scheduled Break Time"
                    } else null
                }
            }
        } else if (schoolInWindow && isKnownSocialPackage(packageName)) {
            return "School Mode Active"
        }

        return null
    }

    fun evaluateBlockedDomain(urlOrText: String): String? {
        val state = _snapshot.value
        if (System.currentTimeMillis() < state.tempBypassUntilMillis) return null
        val normalized = urlOrText.lowercase(Locale.ROOT)
        if (state.profile.adultFilterEnabled && DEFAULT_ADULT_DOMAINS.any { normalized.contains(it) }) {
            return "Adult Content Filter"
        }
        if (state.profile.scrollLockEnabled && DEFAULT_SHORTS_DOMAINS.any { normalized.contains(it) }) {
            return "Scroll Lock (Shorts & Reels)"
        }
        val matched = state.blockedSites.firstOrNull { site ->
            site.enabled && normalized.contains(site.domain.lowercase(Locale.ROOT))
        }
        return matched?.let { "Blocked Website: ${it.domain}" }
    }

    fun evaluateSensitiveKeyword(visibleText: String): BlockedKeywordRule? {
        val state = _snapshot.value
        if (visibleText.isBlank()) return null
        val lower = visibleText.lowercase(Locale.ROOT)

        val userMatch = state.blockedKeywords.firstOrNull { rule ->
            rule.enabled && rule.keyword.isNotBlank() && lower.contains(rule.keyword.lowercase(Locale.ROOT))
        }
        if (userMatch != null) return userMatch

        if (state.profile.adultFilterEnabled) {
            val adultMatch = DEFAULT_ADULT_KEYWORDS.firstOrNull { lower.contains(it) }
            if (adultMatch != null) {
                return BlockedKeywordRule(
                    id = "builtin_adult",
                    keyword = adultMatch,
                    severity = KeywordSeverity.MIRROR_AND_LOCK.name,
                    enabled = true
                )
            }
        }
        return null
    }

    fun verifyPin(rawPin: String): Boolean {
        val storedHash = _snapshot.value.profile.pinHash
        if (storedHash.isBlank()) return true
        return sha256(rawPin) == storedHash
    }

    companion object {
        val DEFAULT_ADULT_DOMAINS = listOf(
            "pornhub", "xvideos", "xnxx", "xhamster", "redtube", "onlyfans", "nsfw"
        )
        val DEFAULT_SHORTS_DOMAINS = listOf(
            "youtube.com/shorts", "youtu.be/shorts", "instagram.com/reels", "tiktok.com"
        )
        val DEFAULT_ADULT_KEYWORDS = listOf(
            "xxx video", "adult video", "porn", "nsfw 18+"
        )

        fun sha256(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun todayDateKey(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun dayOfWeekMaskBit(calendarDay: Int): Int = when (calendarDay) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 8
            Calendar.FRIDAY -> 16
            Calendar.SATURDAY -> 32
            Calendar.SUNDAY -> 64
            else -> 1
        }

        fun isMinuteInWindow(now: Int, start: Int, end: Int): Boolean {
            return if (start <= end) {
                now in start..end
            } else {
                now >= start || now <= end
            }
        }

        fun isKnownSocialPackage(pkg: String): Boolean = pkg in setOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.snapchat.android",
            "com.facebook.katana",
            "com.twitter.android",
            "com.reddit.frontpage"
        )

        fun isKnownBrowserPackage(pkg: String): Boolean = pkg in setOf(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.sec.android.app.sbrowser",
            "com.brave.browser",
            "com.microsoft.emmx",
            "com.opera.browser",
            "com.duckduckgo.mobile.android"
        )

        fun encodePolicyJson(snapshot: CachedPolicySnapshot): String {
            val root = JSONObject()
            val p = snapshot.profile
            root.put("profile", JSONObject().apply {
                put("userId", p.userId)
                put("childName", p.childName)
                put("parentName", p.parentName)
                put("email", p.email)
                put("roleMode", p.roleMode)
                put("pinHash", p.pinHash)
                put("wallpaperPreset", p.wallpaperPreset)
                put("customWallpaperUri", p.customWallpaperUri ?: "")
                put("motivationalQuote", p.motivationalQuote)
                put("scrollLockEnabled", p.scrollLockEnabled)
                put("adultFilterEnabled", p.adultFilterEnabled)
                put("schoolModeEnabled", p.schoolModeEnabled)
                put("schoolStartMinutes", p.schoolStartMinutes)
                put("schoolEndMinutes", p.schoolEndMinutes)
                put("remoteLockActive", p.remoteLockActive)
                put("mirroringActive", p.mirroringActive)
                put("autoMirrorOnSensitive", p.autoMirrorOnSensitive)
                put("autoRemoteLockOnSensitive", p.autoRemoteLockOnSensitive)
                put("discreetModeEnabled", p.discreetModeEnabled)
                put("backgroundGuardEnabled", p.backgroundGuardEnabled)
                put("uninstallGuardEnabled", p.uninstallGuardEnabled)
            })
            root.put("appRules", JSONArray().apply {
                snapshot.appRules.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("packageName", r.packageName)
                        put("appName", r.appName)
                        put("ruleType", r.ruleType)
                        put("dailyLimitMinutes", r.dailyLimitMinutes)
                        put("usedMinutesToday", r.usedMinutesToday)
                        put("scheduleStartMinutes", r.scheduleStartMinutes)
                        put("scheduleEndMinutes", r.scheduleEndMinutes)
                        put("daysMask", r.daysMask)
                        put("enabled", r.enabled)
                        put("schoolBlocked", r.schoolBlocked)
                    })
                }
            })
            root.put("blockedSites", JSONArray().apply {
                snapshot.blockedSites.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("domain", s.domain)
                        put("category", s.category)
                        put("enabled", s.enabled)
                    })
                }
            })
            root.put("blockedKeywords", JSONArray().apply {
                snapshot.blockedKeywords.forEach { k ->
                    put(JSONObject().apply {
                        put("id", k.id)
                        put("keyword", k.keyword)
                        put("severity", k.severity)
                        put("enabled", k.enabled)
                    })
                }
            })
            root.put("timetables", JSONArray().apply {
                snapshot.timetables.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("modeTag", t.modeTag)
                        put("startMinutes", t.startMinutes)
                        put("endMinutes", t.endMinutes)
                        put("daysMask", t.daysMask)
                        put("blockAllSocial", t.blockAllSocial)
                        put("blockBrowsers", t.blockBrowsers)
                        put("enabled", t.enabled)
                    })
                }
            })
            return root.toString()
        }

        fun decodePolicyJson(json: String): CachedPolicySnapshot {
            val root = JSONObject(json)
            val pObj = root.optJSONObject("profile") ?: JSONObject()
            val profile = UserProfile(
                userId = pObj.optString("userId"),
                childName = pObj.optString("childName", "Alex"),
                parentName = pObj.optString("parentName", "Parent"),
                email = pObj.optString("email"),
                roleMode = pObj.optString("roleMode", "PARENT"),
                pinHash = pObj.optString("pinHash"),
                wallpaperPreset = pObj.optString("wallpaperPreset", WallpaperPreset.SUNRISE_PEAK.name),
                customWallpaperUri = pObj.optString("customWallpaperUri").takeIf { it.isNotBlank() },
                motivationalQuote = pObj.optString(
                    "motivationalQuote",
                    "Take a deep breath. Small daily focus builds an extraordinary future."
                ),
                scrollLockEnabled = pObj.optBoolean("scrollLockEnabled", true),
                adultFilterEnabled = pObj.optBoolean("adultFilterEnabled", true),
                schoolModeEnabled = pObj.optBoolean("schoolModeEnabled", false),
                schoolStartMinutes = pObj.optInt("schoolStartMinutes", 480),
                schoolEndMinutes = pObj.optInt("schoolEndMinutes", 900),
                remoteLockActive = pObj.optBoolean("remoteLockActive", false),
                mirroringActive = pObj.optBoolean("mirroringActive", false),
                autoMirrorOnSensitive = pObj.optBoolean("autoMirrorOnSensitive", true),
                autoRemoteLockOnSensitive = pObj.optBoolean("autoRemoteLockOnSensitive", true),
                discreetModeEnabled = pObj.optBoolean("discreetModeEnabled", false),
                backgroundGuardEnabled = pObj.optBoolean("backgroundGuardEnabled", true),
                uninstallGuardEnabled = pObj.optBoolean("uninstallGuardEnabled", true)
            )
            val appRules = mutableListOf<AppBlockRule>()
            root.optJSONArray("appRules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    appRules.add(
                        AppBlockRule(
                            id = o.optString("id"),
                            userId = profile.userId,
                            packageName = o.optString("packageName"),
                            appName = o.optString("appName"),
                            ruleType = o.optString("ruleType", AppRuleType.DAILY_LIMIT.name),
                            dailyLimitMinutes = o.optInt("dailyLimitMinutes", 30),
                            usedMinutesToday = o.optInt("usedMinutesToday", 0),
                            scheduleStartMinutes = o.optInt("scheduleStartMinutes", 480),
                            scheduleEndMinutes = o.optInt("scheduleEndMinutes", 900),
                            daysMask = o.optInt("daysMask", 127),
                            enabled = o.optBoolean("enabled", true),
                            schoolBlocked = o.optBoolean("schoolBlocked", true)
                        )
                    )
                }
            }
            val sites = mutableListOf<BlockedSiteRule>()
            root.optJSONArray("blockedSites")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    sites.add(
                        BlockedSiteRule(
                            id = o.optString("id"),
                            userId = profile.userId,
                            domain = o.optString("domain"),
                            category = o.optString("category", "CUSTOM"),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
            val keywords = mutableListOf<BlockedKeywordRule>()
            root.optJSONArray("blockedKeywords")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    keywords.add(
                        BlockedKeywordRule(
                            id = o.optString("id"),
                            userId = profile.userId,
                            keyword = o.optString("keyword"),
                            severity = o.optString("severity", KeywordSeverity.MIRROR_AND_LOCK.name),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
            val timetables = mutableListOf<TimetableBlock>()
            root.optJSONArray("timetables")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    timetables.add(
                        TimetableBlock(
                            id = o.optString("id"),
                            userId = profile.userId,
                            title = o.optString("title", "Focus Block"),
                            modeTag = o.optString("modeTag", "SCHOOL"),
                            startMinutes = o.optInt("startMinutes", 480),
                            endMinutes = o.optInt("endMinutes", 900),
                            daysMask = o.optInt("daysMask", 31),
                            blockAllSocial = o.optBoolean("blockAllSocial", true),
                            blockBrowsers = o.optBoolean("blockBrowsers", false),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
            return CachedPolicySnapshot(
                activeUserId = profile.userId,
                profile = profile,
                appRules = appRules,
                blockedSites = sites,
                blockedKeywords = keywords,
                timetables = timetables
            )
        }
    }
}
