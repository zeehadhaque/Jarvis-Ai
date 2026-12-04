package com.jarvis.assistant.ui.hud

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.theme.UltronPalette
import com.jarvis.assistant.update.UpdateUiState

@Composable
fun UltronLiveUpdateCard(
    state: UpdateUiState,
    onInstallClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showBanner = state.isUpdateAvailable || state.isDownloading
    AnimatedVisibility(
        visible = showBanner,
        enter = expandVertically(tween(300)) + fadeIn(tween(300)),
        exit = shrinkVertically(tween(220)) + fadeOut(tween(220))
    ) {
        val inf = rememberInfiniteTransition(label = "ota_pulse")
        val pulse by inf.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.03f,
            animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "btn_scale"
        )
        val borderAlpha by inf.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "border_flash"
        )
        val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)

        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF1F070D), Color(0xFF071B24))
                    )
                )
                .border(
                    BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(UltronPalette.CrimsonCore.copy(alpha = borderAlpha), UltronPalette.ElectricCyan.copy(alpha = borderAlpha)))),
                    shape = shape
                )
                .clickable(enabled = !state.isDownloading) { onInstallClick() }
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = "Update",
                    tint = UltronPalette.ElectricCyan,
                    modifier = Modifier.size(26.dp).scale(pulse)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (state.isDownloading) "DOWNLOADING ZEEAI CORE..." else "NEW ZEEAI BUILD DETECTED",
                        color = UltronPalette.ElectricCyan,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = state.latestReleaseTitle.ifBlank { "Tap to auto-install latest GitHub release" },
                        color = UltronPalette.TextPrimary,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = onInstallClick,
                    enabled = !state.isDownloading,
                    colors = ButtonDefaults.buttonColors(containerColor = UltronPalette.CrimsonCore),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.scale(pulse)
                ) {
                    Text(
                        text = if (state.isDownloading) "${state.downloadProgress}%" else "UPDATE NOW",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                }
            }
            if (state.isDownloading) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (state.downloadProgress / 100f).coerceIn(0f, 1f) },
                    color = UltronPalette.ElectricCyan,
                    trackColor = Color(0xFF182438),
                    modifier = Modifier.fillMaxWidth().height(4.dp)
                )
            }
        }
    }
}
