package com.jarvis.assistant.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.theme.UltronPalette

@Composable
fun AnimatedWaveformBars(
    active: Boolean,
    rmsLevel: Float = 0f,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "wave_bars")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier.height(24.dp)
    ) {
        for (i in 0 until 5) {
            val phase by inf.animateFloat(
                initialValue = 0.25f,
                targetValue = if (active) (0.7f + (rmsLevel * 0.3f)).coerceAtMost(1f) else 0.35f,
                animationSpec = infiniteRepeatable(
                    tween(320 + i * 70, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse
                ),
                label = "bar_$i"
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(phase)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (active) UltronPalette.ElectricCyan else UltronPalette.TextMuted)
            )
        }
    }
}

@Composable
fun GlassAlertPill(
    text: String,
    accentColor: Color = UltronPalette.PlasmaAmber,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = 0.65f), shape)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = accentColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun GlassChatBubble(
    isUser: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(
        topStart = 14.dp,
        topEnd = 14.dp,
        bottomStart = if (isUser) 14.dp else 3.dp,
        bottomEnd = if (isUser) 3.dp else 14.dp
    )
    val borderColor = if (isUser) UltronPalette.ElectricCyan.copy(alpha = 0.55f) else UltronPalette.CrimsonCore.copy(alpha = 0.55f)
    val bgColor = if (isUser) Color(0xCC0D1B2E) else Color(0xCC160B14)

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .padding(12.dp),
        content = content
    )
}

@Composable
fun SpringPillChip(
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(if (selected) UltronPalette.CrimsonCore.copy(alpha = 0.25f) else Color(0xAA0A0F1D))
            .border(1.dp, if (selected) UltronPalette.ElectricCyan else UltronPalette.TextMuted.copy(alpha = 0.4f), shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) UltronPalette.ElectricCyan else UltronPalette.TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
