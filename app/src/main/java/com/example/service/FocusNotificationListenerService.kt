package com.example.service

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.FocusWallApplication
import com.example.LockOverlayActivity
import com.example.data.model.KeywordSeverity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FocusNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val sbnNonNull = sbn ?: return
        val pkg = sbnNonNull.packageName ?: return
        if (pkg == packageName) return

        val app = application as? FocusWallApplication ?: return
        val cache = app.policyCache
        val notification = sbnNonNull.notification ?: return
        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val category = notification.category

        scope.launch {
            when {
                category == Notification.CATEGORY_CALL ||
                    pkg.contains("dialer") ||
                    pkg.contains("telecom") -> {
                    cache.incrementCallCount()
                }
                category == Notification.CATEGORY_MESSAGE ||
                    pkg.contains("messaging") ||
                    pkg.contains("whatsapp") ||
                    pkg.contains("telegram") ||
                    pkg.contains("mms") -> {
                    cache.incrementMessageCount()
                }
            }

            val combined = "$title $text".trim()
            val matchedKeyword = cache.evaluateSensitiveKeyword(combined)
            if (matchedKeyword != null) {
                val severity = matchedKeyword.severityEnum()
                val shouldMirror = severity == KeywordSeverity.MIRROR_AND_LOCK ||
                    cache.snapshot.value.profile.autoMirrorOnSensitive
                val shouldLock = severity != KeywordSeverity.WARN ||
                    cache.snapshot.value.profile.autoRemoteLockOnSensitive

                cache.triggerSensitiveContentLock(
                    keyword = matchedKeyword.keyword,
                    enableMirror = shouldMirror,
                    enableLock = shouldLock
                )

                if (shouldMirror && ScreenMirrorService.hasConsentToken()) {
                    ScreenMirrorService.start(applicationContext)
                }
                if (shouldLock) {
                    val lockIntent = Intent(applicationContext, LockOverlayActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        putExtra(LockOverlayActivity.EXTRA_REASON, "Sensitive keyword in message: \"${matchedKeyword.keyword}\"")
                        putExtra(LockOverlayActivity.EXTRA_TARGET_NAME, title.ifBlank { pkg })
                    }
                    startActivity(lockIntent)
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
