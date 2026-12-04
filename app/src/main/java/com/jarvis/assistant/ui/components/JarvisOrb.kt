package com.jarvis.assistant.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

@Composable
fun JarvisOrb(
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    isProcessing: Boolean = false,
    rmsLevel: Float = 0f,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "ultron_orb")
    val rotCW by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (isProcessing) 1600 else 5200, easing = LinearEasing)),
        label = "cw"
    )
    val rotCCW by inf.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(if (isSpeaking) 1400 else 3800, easing = LinearEasing)),
        label = "ccw"
    )
    val corePulse by inf.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    val activeColor = when {
        isSpeaking -> Color(0xFFFF2A3C)
        isListening -> Color(0xFF00F0FF)
        isProcessing -> Color(0xFFFFB800)
        else -> Color(0xFFFF2A3C)
    }
    val secondaryColor = if (isListening) Color(0xFFFF2A3C) else Color(0xFF00F0FF)
    val energyScale = (corePulse + (rmsLevel * 0.25f)).coerceIn(0.85f, 1.35f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(190.dp)
            .clickable { onClick() }
    ) {
        Canvas(modifier = Modifier.size(190.dp)) {
            val c = center
            val r = size.minDimension / 2f

            // Outer Plasma Halo
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(activeColor.copy(alpha = 0.36f), secondaryColor.copy(alpha = 0.08f), Color.Transparent),
                    center = c,
                    radius = r * energyScale
                ),
                radius = r * energyScale,
                center = c
            )

            // Outer Segmented HUD Gyro Ring (Clockwise)
            rotate(rotCW, pivot = c) {
                val arcR = r * 0.84f
                for (i in 0 until 4) {
                    drawArc(
                        color = activeColor,
                        startAngle = i * 90f + 12f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = Offset(c.x - arcR, c.y - arcR),
                        size = Size(arcR * 2, arcR * 2),
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }
            }

            // Inner High-Speed Targeting Ring (Counter-Clockwise)
            rotate(rotCCW, pivot = c) {
                val innerR = r * 0.66f
                for (i in 0 until 6) {
                    drawArc(
                        color = secondaryColor.copy(alpha = 0.85f),
                        startAngle = i * 60f + 8f,
                        sweepAngle = 32f,
                        useCenter = false,
                        topLeft = Offset(c.x - innerR, c.y - innerR),
                        size = Size(innerR * 2, innerR * 2),
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    )
                }
            }

            // Ultron Singularity Core
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White, activeColor, Color(0xFF1A0408)),
                    center = c,
                    radius = r * 0.36f * energyScale
                ),
                radius = r * 0.36f * energyScale,
                center = c
            )
        }
    }
}
