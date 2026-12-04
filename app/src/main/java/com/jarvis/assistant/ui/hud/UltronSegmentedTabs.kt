package com.jarvis.assistant.ui.hud

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.theme.UltronPalette

@Composable
fun UltronSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val bg by animateColorAsState(
                if (selected) UltronPalette.CrimsonCore.copy(alpha = 0.24f) else Color(0xAA0A0F1D),
                tween(220), label = "tab_bg"
            )
            val border by animateColorAsState(
                if (selected) UltronPalette.ElectricCyan else Color(0x337D92B2),
                tween(220), label = "tab_border"
            )
            val shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(bg)
                    .border(1.dp, border, shape)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = label,
                    color = if (selected) UltronPalette.ElectricCyan else UltronPalette.TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }
    }
}
