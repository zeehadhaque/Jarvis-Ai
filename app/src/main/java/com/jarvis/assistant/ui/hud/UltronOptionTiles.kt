package com.jarvis.assistant.ui.hud

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.theme.UltronHudModule
import com.jarvis.assistant.ui.theme.UltronPalette

@Composable
fun UltronAnimatedActionOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color = UltronPalette.ElectricCyan,
    badgeText: String? = null,
    index: Int = 0,
    onClick: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "option_press_scale"
    )
    val inf = rememberInfiniteTransition(label = "option_pulse_$index")
    val aura by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(tween(1900 + index * 200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "option_aura"
    )
    val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xE60C1324), Color(0xD9060A13))))
            .border(
                BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(accentColor.copy(alpha = aura), UltronPalette.CrimsonCore.copy(alpha = aura * 0.8f)))),
                shape = shape
            )
            .clickable {
                pressed = true
                onClick()
                pressed = false
            }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CutCornerShape(8.dp))
                .background(accentColor.copy(alpha = 0.14f))
                .border(1.dp, accentColor.copy(alpha = 0.6f), CutCornerShape(8.dp))
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = UltronPalette.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            Text(
                text = subtitle,
                color = UltronPalette.TextMuted,
                fontSize = 11.sp
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CutCornerShape(6.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badgeText,
                    color = accentColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun UltronAnimatedToggleOption(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color = UltronPalette.ElectricCyan,
    index: Int = 0,
    onCheckedChange: (Boolean) -> Unit
) {
    val activeBg by animateColorAsState(
        if (checked) accentColor.copy(alpha = 0.12f) else Color(0xD9070B14),
        tween(240), label = "toggle_bg"
    )
    val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)

    UltronHudModule(index = index, accentColor = if (checked) accentColor else UltronPalette.TextMuted) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(activeBg)
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 2.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = UltronPalette.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = UltronPalette.TextMuted,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = accentColor,
                    uncheckedThumbColor = UltronPalette.TextMuted,
                    uncheckedTrackColor = Color(0xFF151E30)
                )
            )
        }
    }
}
