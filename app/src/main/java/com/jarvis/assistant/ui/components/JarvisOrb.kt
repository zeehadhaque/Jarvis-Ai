package com.jarvis.assistant.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.ui.theme.ArcCyan
import com.jarvis.assistant.ui.theme.CrimsonPulse
import com.jarvis.assistant.ui.theme.HoloViolet
import com.jarvis.assistant.ui.theme.NeonEmerald

@Composable
fun JarvisOrb(
    isListening: Boolean,
    isProcessing: Boolean,
    isSpeaking: Boolean,
    rmsNormalized: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 190.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_transition")

    // 3 concentric HUD rings rotating at distinct speeds and opposite directions
    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isProcessing) 2400 else 12000,
                easing = LinearEasing
            )
        ),
        label = "outer_rotation"
    )

    val middleRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isProcessing) 1600 else 8000,
                easing = LinearEasing
            )
        ),
        label = "middle_rotation"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isProcessing) 950 else 4800,
                easing = LinearEasing
            )
        ),
        label = "inner_rotation"
    )

    val idlePulse by infiniteTransition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_pulse"
    )

    val waveRipple by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_ripple"
    )

    val smoothRms by animateFloatAsState(
        targetValue = if (isListening) rmsNormalized.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "rms_anim"
    )

    val coreColor by animateColorAsState(
        targetValue = when {
            isListening -> CrimsonPulse
            isProcessing -> HoloViolet
            isSpeaking -> NeonEmerald
            else -> ArcCyan
        },
        animationSpec = tween(380),
        label = "core_color"
    )

    val dynamicScale = when {
        isListening -> 1f + (smoothRms * 0.28f)
        isSpeaking -> idlePulse * 1.07f
        isProcessing -> 0.98f + ((idlePulse - 0.93f) * 0.7f)
        else -> idlePulse
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(orbSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.size(orbSize)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (size.minDimension / 2.75f) * dynamicScale

            // 1. Radial neon glow shader behind core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = if (isListening) 0.42f else 0.32f),
                        HoloViolet.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.55f
                ),
                radius = baseRadius * 1.55f,
                center = center
            )

            // Audio-reactive expanding ripple wave when listening or speaking
            if (isListening || isSpeaking) {
                val rippleBoost = if (isListening) 0.35f * smoothRms else 0.14f
                val rippleRadius = baseRadius * (1.0f + waveRipple * (0.55f + rippleBoost))
                val rippleAlpha = (1f - waveRipple) * (if (isListening) 0.55f else 0.35f)
                drawCircle(
                    color = coreColor.copy(alpha = rippleAlpha),
                    radius = rippleRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // 2. Ring 1 (Outer): 4 segmented HUD arcs rotating clockwise
            rotate(outerRotation, pivot = center) {
                val ringRadius = baseRadius * 1.18f
                for (i in 0 until 4) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.80f),
                        startAngle = i * 90f + 12f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                        size = Size(ringRadius * 2f, ringRadius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 3. Ring 2 (Middle): 6 counter-rotating holographic violet arcs
            rotate(middleRotation, pivot = center) {
                val middleRadius = baseRadius * 0.94f
                val ringColor = if (isListening) coreColor.copy(alpha = 0.78f) else HoloViolet.copy(alpha = 0.88f)
                for (i in 0 until 6) {
                    drawArc(
                        color = ringColor,
                        startAngle = i * 60f + 8f,
                        sweepAngle = 32f,
                        useCenter = false,
                        topLeft = Offset(center.x - middleRadius, center.y - middleRadius),
                        size = Size(middleRadius * 2f, middleRadius * 2f),
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 4. Ring 3 (Inner): 8 fast harmonic micro-segments rotating clockwise
            rotate(innerRotation, pivot = center) {
                val innerRadius = baseRadius * 0.73f
                for (i in 0 until 8) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.92f),
                        startAngle = i * 45f + 6f,
                        sweepAngle = 22f,
                        useCenter = false,
                        topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
                        size = Size(innerRadius * 2f, innerRadius * 2f),
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 5. Center glass reactor core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.34f),
                        coreColor.copy(alpha = 0.12f)
                    ),
                    center = center,
                    radius = baseRadius * 0.56f
                ),
                radius = baseRadius * 0.56f,
                center = center
            )
            drawCircle(
                color = coreColor,
                radius = baseRadius * 0.56f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Icon(
            imageVector = when {
                isListening || isSpeaking -> Icons.Rounded.GraphicEq
                isProcessing -> Icons.Rounded.AutoAwesome
                else -> Icons.Rounded.Mic
            },
            contentDescription = "Jarvis Core",
            tint = Color.White,
            modifier = Modifier.size(if (orbSize >= 150.dp) 36.dp else 24.dp)
        )
    }
}
