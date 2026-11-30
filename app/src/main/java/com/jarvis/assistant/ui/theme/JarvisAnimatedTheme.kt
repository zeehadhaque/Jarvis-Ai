package com.jarvis.assistant.ui.theme

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object JarvisPalette {
    val VoidNight = Color(0xFF060A14)
    val DeepSlate = Color(0xFF0D1628)
    val CardGlass = Color(0xFF13203A)
    val CyanGlow = Color(0xFF38BDF8)
    val IceBlue = Color(0xFF7DD3FC)
    val PulseViolet = Color(0xFF818CF8)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)
}

private val JarvisDarkColors = darkColorScheme(
    primary = JarvisPalette.CyanGlow,
    onPrimary = JarvisPalette.VoidNight,
    secondary = JarvisPalette.PulseViolet,
    onSecondary = JarvisPalette.TextPrimary,
    background = JarvisPalette.VoidNight,
    onBackground = JarvisPalette.TextPrimary,
    surface = JarvisPalette.CardGlass,
    onSurface = JarvisPalette.TextPrimary,
    surfaceVariant = JarvisPalette.DeepSlate,
    onSurfaceVariant = JarvisPalette.TextMuted
)

@Composable
fun JarvisAnimatedTheme(
    isListeningOrSpeaking: Boolean = false,
    content: @Composable () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "jarvis_theme_glow")
    val accentShift by transition.animateColor(
        initialValue = JarvisPalette.CyanGlow.copy(alpha = 0.22f),
        targetValue = if (isListeningOrSpeaking) {
            JarvisPalette.PulseViolet.copy(alpha = 0.34f)
        } else {
            JarvisPalette.IceBlue.copy(alpha = 0.18f)
        },
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jarvis_accent_shift"
    )

    val dynamicScheme = JarvisDarkColors.copy(
        primaryContainer = accentShift
    )

    MaterialTheme(
        colorScheme = dynamicScheme,
        content = content
    )
}

@Composable
fun JarvisAnimatedBackdrop(
    isActive: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "jarvis_backdrop_motion")
    val waveProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isActive) 3200 else 6500,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jarvis_wave_progress"
    )

    val topGlowCenter = Offset(
        x = 220f + (waveProgress * 520f),
        y = 180f + (waveProgress * 160f)
    )
    val bottomGlowCenter = Offset(
        x = 760f - (waveProgress * 460f),
        y = 1150f - (waveProgress * 220f)
    )

    val primaryGlow = if (isActive) {
        JarvisPalette.CyanGlow.copy(alpha = 0.28f)
    } else {
        JarvisPalette.CyanGlow.copy(alpha = 0.14f)
    }
    val secondaryGlow = if (isActive) {
        JarvisPalette.PulseViolet.copy(alpha = 0.26f)
    } else {
        JarvisPalette.PulseViolet.copy(alpha = 0.12f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        JarvisPalette.VoidNight,
                        JarvisPalette.DeepSlate,
                        JarvisPalette.VoidNight
                    )
                )
            )
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow, Color.Transparent),
                    center = topGlowCenter,
                    radius = 720f
                )
            )
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryGlow, Color.Transparent),
                    center = bottomGlowCenter,
                    radius = 780f
                )
            ),
        content = content
    )
}

@Composable
fun JarvisPulseOrb(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    innerContent: @Composable BoxScope.() -> Unit = {}
) {
    val pulseTransition = rememberInfiniteTransition(label = "jarvis_orb_pulse")
    val outerScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isActive) 1.24f else 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isActive) 850 else 1900,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jarvis_outer_scale"
    )

    val ringAlpha by pulseTransition.animateFloat(
        initialValue = if (isActive) 0.55f else 0.24f,
        targetValue = if (isActive) 0.12f else 0.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isActive) 850 else 1900,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jarvis_ring_alpha"
    )

    Box(
        modifier = modifier.size(size * 1.35f),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .scale(outerScale)
                .clip(CircleShape)
                .background(JarvisPalette.CyanGlow.copy(alpha = ringAlpha))
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            JarvisPalette.CyanGlow,
                            JarvisPalette.PulseViolet
                        )
                    )
                ),
            contentAlignment = Alignment.Center,
            content = innerContent
        )
    }
}
