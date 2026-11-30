package com.jarvis.assistant.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.theme.AmberWarning
import com.jarvis.assistant.ui.theme.ArcCyan
import com.jarvis.assistant.ui.theme.CrimsonPulse
import com.jarvis.assistant.ui.theme.DeepSpaceNavy
import com.jarvis.assistant.ui.theme.GlassBorderBrush
import com.jarvis.assistant.ui.theme.GlassSurface
import com.jarvis.assistant.ui.theme.HoloViolet
import com.jarvis.assistant.ui.theme.NeonEmerald
import com.jarvis.assistant.ui.theme.TextPrimary
import com.jarvis.assistant.ui.theme.TextSecondary
import kotlin.math.sin

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(GlassSurface, DeepSpaceNavy.copy(alpha = 0.78f))
                )
            )
            .border(1.dp, GlassBorderBrush, shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun SpringPillChip(
    label: String,
    selected: Boolean = false,
    accentColor: Color = ArcCyan,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chip_spring_scale"
    )

    val chipShape = RoundedCornerShape(50)
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            listOf(accentColor.copy(alpha = 0.28f), HoloViolet.copy(alpha = 0.24f))
        )
    } else {
        Brush.horizontalGradient(
            listOf(GlassSurface, DeepSpaceNavy.copy(alpha = 0.7f))
        )
    }
    val borderBrush = if (selected) {
        Brush.horizontalGradient(listOf(accentColor.copy(alpha = 0.85f), HoloViolet.copy(alpha = 0.65f)))
    } else {
        GlassBorderBrush
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(pressScale)
            .clip(chipShape)
            .background(bgBrush)
            .border(1.dp, borderBrush, chipShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) accentColor else TextPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun AnimatedWaveformBars(
    isListening: Boolean,
    isSpeaking: Boolean,
    isProcessing: Boolean,
    rmsNormalized: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 14
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform_transition")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val barColor = when {
        isListening -> CrimsonPulse
        isSpeaking -> NeonEmerald
        isProcessing -> HoloViolet
        else -> ArcCyan
    }

    val activeEnergy = when {
        isListening -> (0.25f + rmsNormalized.coerceIn(0f, 1f) * 0.75f)
        isSpeaking -> 0.65f
        isProcessing -> 0.45f
        else -> 0.14f
    }

    Row(
        modifier = modifier.height(26.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until barCount) {
            val waveOffset = sin(phase + i * 0.55f)
            val centerBias = 1f - (kotlin.math.abs(i - (barCount - 1) / 2f) / (barCount / 1.6f))
            val fraction = (0.18f + activeEnergy * (0.45f + 0.55f * ((waveOffset + 1f) / 2f)) * centerBias)
                .coerceIn(0.16f, 1f)

            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((24f * fraction).dp)
                    .clip(CircleShape)
                    .background(barColor.copy(alpha = 0.45f + 0.5f * fraction))
            )
        }
    }
}

@Composable
fun GlassChatBubble(
    text: String,
    isUser: Boolean,
    actionType: String? = null,
    actionStatus: String? = null,
    actionSuccess: Boolean? = null,
    requiresAccessibility: Boolean = false,
    usedModelLabel: String? = null,
    onOpenAccessibilitySettings: () -> Unit = {}
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val bubbleShape = if (isUser) {
        RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp)
    } else {
        RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)
    }

    val bgBrush = if (isUser) {
        Brush.horizontalGradient(
            listOf(ArcCyan.copy(alpha = 0.22f), HoloViolet.copy(alpha = 0.26f))
        )
    } else {
        Brush.verticalGradient(
            listOf(GlassSurface, DeepSpaceNavy.copy(alpha = 0.86f))
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) + slideInVertically(
            animationSpec = tween(280, easing = FastOutSlowInEasing),
            initialOffsetY = { it / 3 }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 315.dp)
                    .clip(bubbleShape)
                    .background(bgBrush)
                    .border(1.dp, GlassBorderBrush, bubbleShape)
                    .padding(horizontal = 15.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = text,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        lineHeight = 21.sp
                    )

                    if (!actionType.isNullOrBlank()) {
                        val isOk = actionSuccess == true
                        val badgeColor = if (isOk) NeonEmerald else AmberWarning
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(badgeColor.copy(alpha = 0.12f))
                                .border(
                                    1.dp,
                                    badgeColor.copy(alpha = 0.42f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isOk) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.Bolt
                                    },
                                    contentDescription = null,
                                    tint = badgeColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ACTION • $actionType",
                                    color = badgeColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!actionStatus.isNullOrBlank()) {
                                Text(
                                    text = actionStatus,
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }
                            if (requiresAccessibility) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ArcCyan.copy(alpha = 0.16f))
                                        .border(
                                            1.dp,
                                            ArcCyan.copy(alpha = 0.45f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable(onClick = onOpenAccessibilitySettings)
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccessibilityNew,
                                        contentDescription = null,
                                        tint = ArcCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Enable Accessibility",
                                        color = ArcCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (!usedModelLabel.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = HoloViolet,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = usedModelLabel,
                                color = TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlassAlertPill(
    text: String,
    actionLabel: String,
    accentColor: Color,
    onAction: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accentColor.copy(alpha = 0.10f))
            .border(1.dp, accentColor.copy(alpha = 0.42f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Warning,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            color = TextPrimary,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = actionLabel,
            color = accentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
