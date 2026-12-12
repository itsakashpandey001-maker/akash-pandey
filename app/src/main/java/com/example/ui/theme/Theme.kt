package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SanctuaryTeal,
    onPrimary = Color.White,
    primaryContainer = SanctuaryTealContainer,
    onPrimaryContainer = OnSanctuaryTealContainer,
    secondary = SageMint,
    onSecondary = Color.White,
    secondaryContainer = SageMintContainer,
    onSecondaryContainer = OnSageMintContainer,
    tertiary = WarmAmber,
    onTertiary = Color.White,
    tertiaryContainer = WarmAmberContainer,
    onTertiaryContainer = OnWarmAmberContainer,
    error = GuardCoral,
    onError = Color.White,
    errorContainer = GuardCoralContainer,
    onErrorContainer = OnGuardCoralContainer,
    background = AlabasterBg,
    onBackground = InkCharcoal,
    surface = AlabasterSurface,
    onSurface = InkCharcoal,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = HairlineOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = OnDarkTealPrimary,
    primaryContainer = DarkTealContainer,
    onPrimaryContainer = OnDarkTealContainer,
    secondary = DarkSage,
    onSecondary = Color(0xFF003731),
    secondaryContainer = DarkSageContainer,
    onSecondaryContainer = Color(0xFFACECE2),
    tertiary = DarkAmber,
    onTertiary = Color(0xFF472000),
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = Color(0xFFFFDCC4),
    error = Color(0xFFFFB4A3),
    onError = Color(0xFF641103),
    errorContainer = Color(0xFF8C2511),
    onErrorContainer = Color(0xFFFFDAD2),
    background = ObsidianBg,
    onBackground = MistWhite,
    surface = ObsidianSurface,
    onSurface = MistWhite,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = MistMuted,
    outline = DarkOutline
)

val FocusWallShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FocusWallTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FocusWallTypography,
        shapes = FocusWallShapes,
        content = content
    )
}
