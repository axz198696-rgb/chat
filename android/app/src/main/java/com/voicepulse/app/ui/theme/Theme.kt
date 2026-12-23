package com.voicepulse.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MidnightBg = Color(0xFF0B1020)
val SurfaceCard = Color(0xFF141C33)
val SurfaceElevated = Color(0xFF1C2645)
val AccentPurple = Color(0xFF7C5CFF)
val AccentCyan = Color(0xFF22D3EE)
val AccentGold = Color(0xFFFBBF24)
val AccentEmerald = Color(0xFF10B981)
val AccentDanger = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF1F5F9)
val TextMuted = Color(0xFF94A3B8)

private val VoicePulseColorScheme = darkColorScheme(
    primary = AccentPurple,
    onPrimary = Color.White,
    secondary = AccentCyan,
    onSecondary = MidnightBg,
    tertiary = AccentGold,
    background = MidnightBg,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextMuted,
    error = AccentDanger,
    onError = Color.White
)

@Composable
fun VoicePulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VoicePulseColorScheme,
        content = content
    )
}
