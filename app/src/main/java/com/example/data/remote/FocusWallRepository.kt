package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.CachedPolicySnapshot
import com.example.data.local.PolicyCacheManager
import com.example.data.model.ActivityEntryType
import com.example.data.model.ActivityLogEntry
import com.example.data.model.AppBlockRule
import com.example.data.model.AppRuleType
import com.example.data.model.BackupSnapshot
import com.example.data.model.BlockedKeywordRule
import com.example.data.model.BlockedSiteRule
import com.example.data.model.KeywordSeverity
import com.example.data.model.SiteCategory
import com.example.data.model.TimetableBlock
import com.example.data.model.TimetableModeTag
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FocusWallRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.withFirestoreErrorLogging(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withFirestoreErrorLogging(uid, OperationType.GET, path)
        )
    }

    fun observeAppRules(userId: String): Flow<List<AppBlockRule>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid/app_rules"
        emitAll(
            db.collection("users").document(uid).collection("app_rules")
                .snapshots()
                .map { it.toObjects(AppBlockRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withFirestoreErrorLogging(uid, OperationType.LIST, path)
        )
    }

    fun observeBlockedSites(userId: String): Flow<List<BlockedSiteRule>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid/blocked_sites"
        emitAll(
            db.collection("users").document(uid).collection("blocked_sites")
                .snapshots()
                .map { it.toObjects(BlockedSiteRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withFirestoreErrorLogging(uid, OperationType.LIST, path)
        )
    }

    fun observeBlockedKeywords(userId: String): Flow<List<BlockedKeywordRule>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid/blocked_keywords"
        emitAll(
            db.collection("users").document(uid).collection("blocked_keywords")
                .snapshots()
                .map { it.toObjects(BlockedKeywordRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withFirestoreErrorLogging(uid, OperationType.LIST, path)
        )
    }

    fun observeTimetables(userId: String): Flow<List<TimetableBlock>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid/timetables"
        emitAll(
            db.collection("users").document(uid).collection("timetables")
                .snapshots()
                .map { it.toObjects(TimetableBlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withFirestoreErrorLogging(uid, OperationType.LIST, path)
        )
    }

    fun observeActivityLogs(userId: String): Flow<List<ActivityLogEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid/activity_logs"
        emitAll(
            db.collection("users").document(uid).collection("activity_logs")
                .snapshots()
                .map { it.toObjects(ActivityLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withFirestoreErrorLogging(uid, OperationType.LIST, path)
        )
    }

    fun observeBackups(userId: String): Flow<List<BackupSnapshot>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid/backups"
        emitAll(
            db.collection("users").document(uid).collection("backups")
                .snapshots()
                .map { it.toObjects(BackupSnapshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .withFirestoreErrorLogging(uid, OperationType.LIST, path)
        )
    }

    suspend fun ensureProfileInitialized(email: String, displayName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val snap = userRef.get().await()
            if (!snap.exists()) {
                val safeParent = displayName.trim().ifBlank { "Parent" }.take(50)
                val safeEmail = email.trim().take(120)
                val profilePayload = mapOf(
                    "userId" to uid,
                    "childName" to "Alex",
                    "parentName" to safeParent,
                    "email" to safeEmail,
                    "roleMode" to "PARENT",
                    "pinHash" to "",
                    "wallpaperPreset" to "SUNRISE_PEAK",
                    "motivationalQuote" to "Take a deep breath. Small daily focus builds an extraordinary future.",
                    "scrollLockEnabled" to true,
                    "adultFilterEnabled" to true,
                    "schoolModeEnabled" to false,
                    "schoolStartMinutes" to 480,
                    "schoolEndMinutes" to 900,
                    "remoteLockActive" to false,
                    "mirroringActive" to false,
                    "autoMirrorOnSensitive" to true,
                    "autoRemoteLockOnSensitive" to true,
                    "discreetModeEnabled" to false,
                    "backgroundGuardEnabled" to true,
                    "uninstallGuardEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(profilePayload).await()
                seedStarterRules(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun seedStarterRules(uid: String) {
        val batch = db.batch()
        val userDoc = db.collection("users").document(uid)

        val ytRule = mapOf(
            "userId" to uid,
            "packageName" to "com.google.android.youtube",
            "appName" to "YouTube",
            "ruleType" to AppRuleType.DAILY_LIMIT.name,
            "dailyLimitMinutes" to 45,
            "usedMinutesToday" to 0,
            "scheduleStartMinutes" to 480,
            "scheduleEndMinutes" to 900,
            "daysMask" to 127,
            "enabled" to true,
            "schoolBlocked" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        batch.set(userDoc.collection("app_rules").document("starter_youtube"), ytRule)

        val igRule = mapOf(
            "userId" to uid,
            "packageName" to "com.instagram.android",
            "appName" to "Instagram",
            "ruleType" to AppRuleType.TIMETABLE.name,
            "dailyLimitMinutes" to 20,
            "usedMinutesToday" to 0,
            "scheduleStartMinutes" to 480,
            "scheduleEndMinutes" to 960,
            "daysMask" to 31,
            "enabled" to true,
            "schoolBlocked" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        batch.set(userDoc.collection("app_rules").document("starter_instagram"), igRule)

        val shortsSite = mapOf(
            "userId" to uid,
            "domain" to "youtube.com/shorts",
            "category" to SiteCategory.SHORTS.name,
            "enabled" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        batch.set(userDoc.collection("blocked_sites").document("starter_shorts"), shortsSite)

        val schoolTimetable = mapOf(
            "userId" to uid,
            "title" to "Morning School Focus",
            "modeTag" to TimetableModeTag.SCHOOL.name,
            "startMinutes" to 480,
            "endMinutes" to 900,
            "daysMask" to 31,
            "blockAllSocial" to true,
            "blockBrowsers" to false,
            "enabled" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        batch.set(userDoc.collection("timetables").document("starter_school"), schoolTimetable)

        val starterKeyword = mapOf(
            "userId" to uid,
            "keyword" to "adult 18+",
            "severity" to KeywordSeverity.MIRROR_AND_LOCK.name,
            "enabled" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        batch.set(userDoc.collection("blocked_keywords").document("starter_keyword"), starterKeyword)

        batch.commit().await()
    }

    suspend fun updateProfileFields(fields: Map<String, Any?>): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val sanitized = fields.filterValues { it != null }.toMutableMap()
            sanitized["updatedAt"] = FieldValue.serverTimestamp()
            ref.update(sanitized).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAppRule(rule: AppBlockRule): Result<Unit> {
        var path = "users/app_rules"
        return try {
            val uid = requireUserId()
            require(rule.packageName.isNotBlank() && rule.packageName.length <= 160) { "Invalid package name" }
            require(rule.appName.isNotBlank() && rule.appName.length <= 80) { "Invalid app name" }
            val col = db.collection("users").document(uid).collection("app_rules")
            val isUpdate = rule.id.isNotBlank() && rule.createdAt != null
            val docRef = if (rule.id.isNotBlank()) col.document(rule.id) else col.document()
            path = docRef.path
            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "packageName" to rule.packageName.trim().take(160),
                        "appName" to rule.appName.trim().take(80),
                        "ruleType" to rule.ruleType,
                        "dailyLimitMinutes" to rule.dailyLimitMinutes.coerceIn(0, 1440),
                        "usedMinutesToday" to rule.usedMinutesToday.coerceIn(0, 1440),
                        "scheduleStartMinutes" to rule.scheduleStartMinutes.coerceIn(0, 1439),
                        "scheduleEndMinutes" to rule.scheduleEndMinutes.coerceIn(0, 1439),
                        "daysMask" to rule.daysMask.coerceIn(1, 127),
                        "enabled" to rule.enabled,
                        "schoolBlocked" to rule.schoolBlocked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "packageName" to rule.packageName.trim().take(160),
                        "appName" to rule.appName.trim().take(80),
                        "ruleType" to rule.ruleType,
                        "dailyLimitMinutes" to rule.dailyLimitMinutes.coerceIn(0, 1440),
                        "usedMinutesToday" to rule.usedMinutesToday.coerceIn(0, 1440),
                        "scheduleStartMinutes" to rule.scheduleStartMinutes.coerceIn(0, 1439),
                        "scheduleEndMinutes" to rule.scheduleEndMinutes.coerceIn(0, 1439),
                        "daysMask" to rule.daysMask.coerceIn(1, 127),
                        "enabled" to rule.enabled,
                        "schoolBlocked" to rule.schoolBlocked,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAppRule(ruleId: String): Result<Unit> = deleteSubdoc("app_rules", ruleId)

    suspend fun addBlockedSite(domain: String, category: SiteCategory): Result<Unit> {
        var path = "users/blocked_sites"
        return try {
            val uid = requireUserId()
            val cleanDomain = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").take(200)
            require(cleanDomain.isNotBlank()) { "Domain cannot be empty" }
            val docRef = db.collection("users").document(uid).collection("blocked_sites").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "domain" to cleanDomain,
                    "category" to category.name,
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockedSite(siteId: String, enabled: Boolean): Result<Unit> =
        updateSubdocField("blocked_sites", siteId, mapOf("enabled" to enabled))

    suspend fun deleteBlockedSite(siteId: String): Result<Unit> = deleteSubdoc("blocked_sites", siteId)

    suspend fun addBlockedKeyword(keyword: String, severity: KeywordSeverity): Result<Unit> {
        var path = "users/blocked_keywords"
        return try {
            val uid = requireUserId()
            val clean = keyword.trim().lowercase().take(80)
            require(clean.isNotBlank()) { "Keyword cannot be empty" }
            val docRef = db.collection("users").document(uid).collection("blocked_keywords").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "keyword" to clean,
                    "severity" to severity.name,
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockedKeyword(keywordId: String, enabled: Boolean): Result<Unit> =
        updateSubdocField("blocked_keywords", keywordId, mapOf("enabled" to enabled))

    suspend fun deleteBlockedKeyword(keywordId: String): Result<Unit> = deleteSubdoc("blocked_keywords", keywordId)

    suspend fun saveTimetable(slot: TimetableBlock): Result<Unit> {
        var path = "users/timetables"
        return try {
            val uid = requireUserId()
            val cleanTitle = slot.title.trim().take(60)
            require(cleanTitle.isNotBlank()) { "Timetable title cannot be empty" }
            val col = db.collection("users").document(uid).collection("timetables")
            val isUpdate = slot.id.isNotBlank() && slot.createdAt != null
            val docRef = if (slot.id.isNotBlank()) col.document(slot.id) else col.document()
            path = docRef.path
            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "modeTag" to slot.modeTag,
                        "startMinutes" to slot.startMinutes.coerceIn(0, 1439),
                        "endMinutes" to slot.endMinutes.coerceIn(0, 1439),
                        "daysMask" to slot.daysMask.coerceIn(1, 127),
                        "blockAllSocial" to slot.blockAllSocial,
                        "blockBrowsers" to slot.blockBrowsers,
                        "enabled" to slot.enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "modeTag" to slot.modeTag,
                        "startMinutes" to slot.startMinutes.coerceIn(0, 1439),
                        "endMinutes" to slot.endMinutes.coerceIn(0, 1439),
                        "daysMask" to slot.daysMask.coerceIn(1, 127),
                        "blockAllSocial" to slot.blockAllSocial,
                        "blockBrowsers" to slot.blockBrowsers,
                        "enabled" to slot.enabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTimetable(slotId: String): Result<Unit> = deleteSubdoc("timetables", slotId)

    suspend fun logActivityEvent(
        entryType: ActivityEntryType,
        targetName: String,
        packageName: String = "",
        durationMinutes: Int = 0,
        countValue: Int = 1,
        detailNote: String = "",
        triggeredMirroring: Boolean = false,
        triggeredRemoteLock: Boolean = false
    ): Result<Unit> {
        var path = "users/activity_logs"
        return try {
            val uid = requireUserId()
            val cleanTarget = targetName.trim().ifBlank { "Event" }.take(120)
            val docRef = db.collection("users").document(uid).collection("activity_logs").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "dateKey" to PolicyCacheManager.todayDateKey(),
                    "entryType" to entryType.name,
                    "targetName" to cleanTarget,
                    "packageName" to packageName.take(160),
                    "durationMinutes" to durationMinutes.coerceIn(0, 1440),
                    "countValue" to countValue.coerceIn(0, 10000),
                    "detailNote" to detailNote.take(240),
                    "triggeredMirroring" to triggeredMirroring,
                    "triggeredRemoteLock" to triggeredRemoteLock,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createCloudBackup(label: String, snapshot: CachedPolicySnapshot): Result<Unit> {
        var path = "users/backups"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim().ifBlank { "Backup ${PolicyCacheManager.todayDateKey()}" }.take(80)
            val payloadJson = PolicyCacheManager.encodePolicyJson(snapshot).take(500000)
            val totalRules = (snapshot.appRules.size + snapshot.blockedSites.size +
                snapshot.blockedKeywords.size + snapshot.timetables.size).coerceIn(0, 1000)
            val docRef = db.collection("users").document(uid).collection("backups").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "label" to cleanLabel,
                    "payloadJson" to payloadJson,
                    "ruleCount" to totalRules,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreFromBackupJson(payloadJson: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val parsed = PolicyCacheManager.decodePolicyJson(payloadJson)
            path = "users/$uid"

            val p = parsed.profile
            updateProfileFields(
                mapOf(
                    "childName" to p.childName.ifBlank { "Alex" }.take(50),
                    "parentName" to p.parentName.ifBlank { "Parent" }.take(50),
                    "wallpaperPreset" to p.wallpaperPreset,
                    "customWallpaperUri" to p.customWallpaperUri?.take(500),
                    "motivationalQuote" to p.motivationalQuote.take(200),
                    "scrollLockEnabled" to p.scrollLockEnabled,
                    "adultFilterEnabled" to p.adultFilterEnabled,
                    "schoolModeEnabled" to p.schoolModeEnabled,
                    "schoolStartMinutes" to p.schoolStartMinutes.coerceIn(0, 1439),
                    "schoolEndMinutes" to p.schoolEndMinutes.coerceIn(0, 1439),
                    "autoMirrorOnSensitive" to p.autoMirrorOnSensitive,
                    "autoRemoteLockOnSensitive" to p.autoRemoteLockOnSensitive,
                    "backgroundGuardEnabled" to p.backgroundGuardEnabled,
                    "uninstallGuardEnabled" to p.uninstallGuardEnabled
                )
            ).getOrThrow()

            parsed.appRules.forEach { rule ->
                saveAppRule(rule.copy(id = "", userId = uid, createdAt = null, updatedAt = null)).getOrThrow()
            }
            parsed.blockedSites.forEach { site ->
                addBlockedSite(site.domain, site.categoryEnum()).getOrThrow()
            }
            parsed.blockedKeywords.forEach { kw ->
                addBlockedKeyword(kw.keyword, kw.severityEnum()).getOrThrow()
            }
            parsed.timetables.forEach { tt ->
                saveTimetable(tt.copy(id = "", userId = uid, createdAt = null, updatedAt = null)).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBackup(backupId: String): Result<Unit> = deleteSubdoc("backups", backupId)

    private suspend fun updateSubdocField(
        subcollection: String,
        docId: String,
        fields: Map<String, Any?>
    ): Result<Unit> {
        var path = "users/$subcollection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val ref = db.collection("users").document(uid).collection(subcollection).document(docId)
            path = ref.path
            val sanitized = fields.filterValues { it != null }.toMutableMap()
            sanitized["updatedAt"] = FieldValue.serverTimestamp()
            ref.update(sanitized).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteSubdoc(subcollection: String, docId: String): Result<Unit> {
        var path = "users/$subcollection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val ref = db.collection("users").document(uid).collection(subcollection).document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
