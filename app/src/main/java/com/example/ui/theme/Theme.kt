package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ColorOutlineSubtle = androidx.compose.ui.graphics.Color(0xFF1A2330)

private val DevMindDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = CyberCyanDim,
    onPrimaryContainer = CyberCyan,
    secondary = ElectricIndigo,
    onSecondary = ObsidianVoid,
    secondaryContainer = ElectricIndigoDim,
    onSecondaryContainer = ElectricIndigo,
    tertiary = EmeraldPulse,
    onTertiary = ObsidianVoid,
    tertiaryContainer = EmeraldDim,
    onTertiaryContainer = EmeraldPulse,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = SlateHover,
    surfaceContainerHighest = BorderStrong,
    outline = HairlineBorder,
    outlineVariant = ColorOutlineSubtle,
    error = CrimsonAlert,
    onError = ObsidianVoid,
    errorContainer = CrimsonDim,
    onErrorContainer = CrimsonAlert
)

val DevMindShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun DevMindTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = DevMindDarkColorScheme,
        typography = DevMindTypography,
        shapes = DevMindShapes,
        content = content
    )
}
