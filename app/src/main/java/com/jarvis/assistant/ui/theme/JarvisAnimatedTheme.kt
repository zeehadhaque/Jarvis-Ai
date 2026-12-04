package com.jarvis.assistant.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.sin

@Composable
fun JarvisAnimatedBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "ultron_hud_bg")
    val scanY by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "scanline"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "reactor_glow"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF03050A), Color(0xFF080D1A), Color(0xFF05070E))
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Core Crimson-Cyan Ambient Aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF2A3C).copy(alpha = 0.14f * pulse), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.22f),
                    radius = w * 0.85f
                ),
                center = Offset(w * 0.5f, h * 0.22f),
                radius = w * 0.85f
            )
            // Tactical Micro-Grid
            val step = 72f
            var x = 0f
            while (x < w) {
                drawLine(Color(0xFF00F0FF).copy(alpha = 0.045f), Offset(x, 0f), Offset(x, h), 1f)
                x += step
            }
            var y = 0f
            while (y < h) {
                drawLine(Color(0xFFFF2A3C).copy(alpha = 0.04f), Offset(0f, y), Offset(w, y), 1f)
                y += step
            }
            // Live Laser Telemetry Sweep
            val laserPos = h * scanY
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0xFF00F0FF).copy(alpha = 0.35f), Color(0xFFFF2A3C).copy(alpha = 0.45f), Color.Transparent)
                ),
                start = Offset(0f, laserPos),
                end = Offset(w, laserPos),
                strokeWidth = 2.5f
            )
        }
        content()
    }
}
