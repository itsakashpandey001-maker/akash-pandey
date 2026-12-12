package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.MotivationalWallpaperBackground
import com.example.ui.components.PinDialog
import com.example.ui.theme.FocusWallTheme
import kotlinx.coroutines.launch

class LockOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FocusWallApplication
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "Focus Break Active"
        val targetName = intent.getStringExtra(EXTRA_TARGET_NAME) ?: "Protected App"

        setContent {
            FocusWallTheme {
                val snapshot by app.policyCache.snapshot.collectAsState()
                val scope = rememberCoroutineScope()
                var showPinDialog by remember { mutableStateOf(false) }

                MotivationalLockScreen(
                    childName = snapshot.profile.childName,
                    reason = reason,
                    targetName = targetName,
                    quote = snapshot.profile.motivationalQuote,
                    wallpaperPreset = snapshot.profile.wallpaperEnum(),
                    customWallpaperUri = snapshot.profile.customWallpaperUri,
                    onGoHome = {
                        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(homeIntent)
                        finish()
                    },
                    onUnlockWithPin = { showPinDialog = true }
                )

                if (showPinDialog) {
                    PinDialog(
                        title = "Parent PIN Unlock",
                        subtitle = "Enter Parent PIN to allow a 5-minute break.",
                        isSettingNewPin = false,
                        onDismiss = { showPinDialog = false },
                        onPinSubmitted = { pin ->
                            if (app.policyCache.verifyPin(pin)) {
                                scope.launch {
                                    app.policyCache.grantTemporaryBypass(5)
                                    showPinDialog = false
                                    finish()
                                }
                                true
                            } else {
                                false
                            }
                        }
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_TARGET_NAME = "extra_target_name"
    }
}

@Composable
fun MotivationalLockScreen(
    childName: String,
    reason: String,
    targetName: String,
    quote: String,
    wallpaperPreset: com.example.data.model.WallpaperPreset,
    customWallpaperUri: String?,
    onGoHome: () -> Unit,
    onUnlockWithPin: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "breathing")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathScale"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        MotivationalWallpaperBackground(
            preset = wallpaperPreset,
            customUri = customWallpaperUri,
            scrimAlpha = 0.42f,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Text(
                    text = "$reason • $targetName",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(132.dp)
                        .scale(breathScale)
                        .background(Color.White.copy(alpha = 0.16f), CircleShape)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(92.dp)
                            .background(Color.White.copy(alpha = 0.26f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SelfImprovement,
                            contentDescription = "Calm focus pause",
                            tint = Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "Take a calm moment, $childName",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = Color.Black.copy(alpha = 0.36f),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "\"$quote\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onGoHome,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0F4C5C)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("lock_go_home_button")
                ) {
                    Icon(imageVector = Icons.Filled.Home, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Back to Home", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onUnlockWithPin,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("lock_pin_unlock_button")
                ) {
                    Icon(imageVector = Icons.Filled.LockOpen, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Parent PIN Unlock")
                }
            }
        }
    }
}
