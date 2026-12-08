package com.awracyber.play.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppColorTheme(val label: String, val primary: Color, val secondary: Color, val background: Color) {
    CYBER_NEON("Cyber Neon", NeonCyan, NeonPurple, CyberBackground),
    CRIMSON_SPIRIT("Crimson Spirit", Color(0xFFFF2A5F), Color(0xFFFF9100), Color(0xFF0D070A)),
    EMERALD_PULSE("Emerald Pulse", Color(0xFF00E676), Color(0xFF00BFA5), Color(0xFF060E0A))
}

private val CyberDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = CyberBackground,
    primaryContainer = CyberSurfaceElevated,
    onPrimaryContainer = NeonCyan,
    secondary = NeonPurple,
    onSecondary = TextPrimary,
    secondaryContainer = CyberSurfaceElevated,
    onSecondaryContainer = NeonPurpleBright,
    tertiary = CyberPink,
    background = CyberBackground,
    onBackground = TextPrimary,
    surface = CyberSurface,
    onSurface = TextPrimary,
    surfaceVariant = CyberSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = CyberSurfaceBorder,
    error = CyberPink,
    onError = TextPrimary
)

private val CrimsonSpiritColorScheme = darkColorScheme(
    primary = Color(0xFFFF2A5F),
    onPrimary = Color(0xFF0D070A),
    primaryContainer = Color(0xFF241018),
    onPrimaryContainer = Color(0xFFFF6B8E),
    secondary = Color(0xFFFF9100),
    onSecondary = Color(0xFF0D070A),
    secondaryContainer = Color(0xFF291A0D),
    onSecondaryContainer = Color(0xFFFFB74D),
    tertiary = Color(0xFFFF2A85),
    background = Color(0xFF0D070A),
    onBackground = TextPrimary,
    surface = Color(0xFF170C11),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF24121A),
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF422230),
    error = Color(0xFFFF5252),
    onError = TextPrimary
)

private val EmeraldPulseColorScheme = darkColorScheme(
    primary = Color(0xFF00E676),
    onPrimary = Color(0xFF060E0A),
    primaryContainer = Color(0xFF0E2419),
    onPrimaryContainer = Color(0xFF69F0AE),
    secondary = Color(0xFF00BFA5),
    onSecondary = Color(0xFF060E0A),
    secondaryContainer = Color(0xFF0C211E),
    onSecondaryContainer = Color(0xFF64FFDA),
    tertiary = NeonCyan,
    background = Color(0xFF060E0A),
    onBackground = TextPrimary,
    surface = Color(0xFF0C1A13),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF13291E),
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF214232),
    error = CyberPink,
    onError = TextPrimary
)

@Composable
fun AwraCyberPlayTheme(
    themeName: String = AppColorTheme.CYBER_NEON.name,
    content: @Composable () -> Unit
) {
    val scheme = when (themeName) {
        AppColorTheme.CRIMSON_SPIRIT.name -> CrimsonSpiritColorScheme
        AppColorTheme.EMERALD_PULSE.name -> EmeraldPulseColorScheme
        else -> CyberDarkColorScheme
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = CyberTypography,
        content = content
    )
}
