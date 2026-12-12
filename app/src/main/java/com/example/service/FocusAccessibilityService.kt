package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.FocusWallApplication
import com.example.LockOverlayActivity
import com.example.data.local.PolicyCacheManager
import com.example.data.model.KeywordSeverity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FocusAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastTriggerTimeMs: Long = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val pkg = ev.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val app = application as? FocusWallApplication ?: return
        val cache = app.policyCache
        val state = cache.snapshot.value

        // 1. Uninstall & Settings Tamper Guard
        if (state.profile.uninstallGuardEnabled &&
            (pkg == "com.android.settings" || pkg.contains("packageinstaller"))
        ) {
            val root = rootInActiveWindow
            val screenText = collectNodeText(root, maxNodes = 40).lowercase()
            if (screenText.contains("focuswall") &&
                (screenText.contains("uninstall") ||
                    screenText.contains("force stop") ||
                    screenText.contains("deactivate") ||
                    screenText.contains("app info"))
            ) {
                if (System.currentTimeMillis() >= state.tempBypassUntilMillis) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    launchLockScreen("Parent PIN required to modify FocusWall", "Settings Protection")
                    return
                }
            }
        }

        // 2. App-level blocking (Always, Daily Limit, Timetable, School Mode, Remote Lock)
        val appBlockReason = cache.evaluateAppBlocked(pkg)
        if (appBlockReason != null) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            launchLockScreen(appBlockReason, pkg)
            return
        }

        val root = rootInActiveWindow ?: return

        // 3. Scroll Lock (Shorts & Reels detection)
        if (state.profile.scrollLockEnabled && isShortVideoFeedActive(pkg, root)) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            launchLockScreen("Scroll Lock: Shorts & Reels paused", "Healthy Feed Guard")
            return
        }

        // 4. Browser Site & Adult Content Blocking
        if (PolicyCacheManager.isKnownBrowserPackage(pkg)) {
            val urlText = extractBrowserUrlText(root)
            if (!urlText.isNullOrBlank()) {
                val siteReason = cache.evaluateBlockedDomain(urlText)
                if (siteReason != null) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    launchLockScreen(siteReason, urlText.take(60))
                    return
                }
            }
        }

        // 5. Keyword Blocking on visible text
        val visibleText = collectNodeText(root, maxNodes = 35)
        val matchedKeyword = cache.evaluateSensitiveKeyword(visibleText)
        if (matchedKeyword != null) {
            val severity = matchedKeyword.severityEnum()
            val shouldMirror = severity == KeywordSeverity.MIRROR_AND_LOCK || state.profile.autoMirrorOnSensitive
            val shouldLock = severity != KeywordSeverity.WARN || state.profile.autoRemoteLockOnSensitive

            scope.launch {
                cache.triggerSensitiveContentLock(
                    keyword = matchedKeyword.keyword,
                    enableMirror = shouldMirror,
                    enableLock = shouldLock
                )
            }
            if (shouldMirror && ScreenMirrorService.hasConsentToken()) {
                ScreenMirrorService.start(applicationContext)
            }
            if (shouldLock) {
                performGlobalAction(GLOBAL_ACTION_HOME)
                launchLockScreen(
                    "Sensitive keyword blocked: \"${matchedKeyword.keyword}\"",
                    "Content Safety Alert"
                )
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun launchLockScreen(reason: String, targetName: String) {
        val now = System.currentTimeMillis()
        if (now - lastTriggerTimeMs < 1500L) return
        lastTriggerTimeMs = now

        val intent = Intent(this, LockOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(LockOverlayActivity.EXTRA_REASON, reason)
            putExtra(LockOverlayActivity.EXTRA_TARGET_NAME, targetName)
        }
        startActivity(intent)
    }

    private fun isShortVideoFeedActive(pkg: String, root: AccessibilityNodeInfo): Boolean {
        val hints = when (pkg) {
            "com.google.android.youtube" -> listOf("reel_recycler", "reel_player", "shorts_player", "Shorts")
            "com.instagram.android" -> listOf("clips_viewer", "Reels", "reel_viewer")
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> return true
            "com.snapchat.android" -> listOf("spotlight")
            "com.facebook.katana" -> listOf("Reels")
            else -> emptyList()
        }
        if (hints.isEmpty()) return false
        return scanNodes(root, maxNodes = 40) { node ->
            val viewId = node.viewIdResourceName.orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            val text = node.text?.toString().orEmpty()
            hints.any { h ->
                viewId.contains(h, ignoreCase = true) ||
                    desc.equals(h, ignoreCase = true) ||
                    text.equals(h, ignoreCase = true)
            }
        }
    }

    private fun extractBrowserUrlText(root: AccessibilityNodeInfo): String? {
        var found: String? = null
        scanNodes(root, maxNodes = 35) { node ->
            val viewId = node.viewIdResourceName.orEmpty().lowercase()
            if (viewId.contains("url_bar") || viewId.contains("omnibox") || viewId.contains("address")) {
                val txt = node.text?.toString()
                if (!txt.isNullOrBlank()) {
                    found = txt
                    return@scanNodes true
                }
            }
            false
        }
        return found
    }

    private fun collectNodeText(root: AccessibilityNodeInfo?, maxNodes: Int): String {
        if (root == null) return ""
        val sb = StringBuilder()
        scanNodes(root, maxNodes) { node ->
            node.text?.let { sb.append(it).append(' ') }
            node.contentDescription?.let { sb.append(it).append(' ') }
            false
        }
        return sb.toString()
    }

    private fun scanNodes(
        root: AccessibilityNodeInfo,
        maxNodes: Int,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < maxNodes) {
            val current = queue.removeFirst()
            visited++
            if (predicate(current)) return true
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }
}
