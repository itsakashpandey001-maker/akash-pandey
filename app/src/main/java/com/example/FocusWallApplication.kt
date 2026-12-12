package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.local.PolicyCacheManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FocusWallApplication : Application() {
    lateinit var policyCache: PolicyCacheManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        policyCache = PolicyCacheManager(this)
        createNotificationChannels()
        appScope.launch {
            policyCache.hydrateFromDisk()
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val guardChannel = NotificationChannel(
                CHANNEL_GUARD,
                "FocusWall Active Guard",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps FocusWall background protection and daily limits active."
            }
            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "FocusWall Safety Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when sensitive words, adult sites, or remote locks trigger."
            }
            val mirrorChannel = NotificationChannel(
                CHANNEL_MIRROR,
                "FocusWall Screen Mirroring",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Indicates when live screen monitoring is active."
            }
            nm.createNotificationChannels(listOf(guardChannel, alertChannel, mirrorChannel))
        }
    }

    companion object {
        const val CHANNEL_GUARD = "focuswall_guard_channel"
        const val CHANNEL_ALERTS = "focuswall_alerts_channel"
        const val CHANNEL_MIRROR = "focuswall_mirror_channel"
    }
}
