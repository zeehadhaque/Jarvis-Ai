package com.jarvis.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val VoidBlack = Color(0xFF050811)
val DeepSpaceNavy = Color(0xFF0A1020)
val GlassSurface = Color(0xA60D1426) // #0D1426 at 0.65f alpha
val ArcCyan = Color(0xFF00F0FF)
val ArcCyanGlow = Color(0x4D00F0FF)
val HoloViolet = Color(0xFF7B61FF)
val NeonEmerald = Color(0xFF00E676)
val CrimsonPulse = Color(0xFFFF2A5F)
val AmberWarning = Color(0xFFFFB300)
val TextPrimary = Color(0xFFF1F6FF)
val TextSecondary = Color(0xFF8FA3C4)

val GlassBorderBrush = Brush.linearGradient(
    colors = listOf(
        ArcCyan.copy(alpha = 0.50f),
        HoloViolet.copy(alpha = 0.30f),
        Color.White.copy(alpha = 0.08f)
    )
)

private val JarvisColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = VoidBlack,
    primaryContainer = Color(0xFF0A2E3F),
    onPrimaryContainer = ArcCyan,
    secondary = HoloViolet,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF211B45),
    onSecondaryContainer = Color(0xFFD7CEFF),
    tertiary = NeonEmerald,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = DeepSpaceNavy,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF141E36),
    onSurfaceVariant = TextSecondary,
    error = CrimsonPulse,
    onError = TextPrimary
)

private val JarvisTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun JarvisAssistantTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        content = content
    )
}
