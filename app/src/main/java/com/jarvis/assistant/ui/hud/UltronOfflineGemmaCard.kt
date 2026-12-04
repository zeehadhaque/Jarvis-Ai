package com.jarvis.assistant.ui.hud

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.offline.OfflineModelState
import com.jarvis.assistant.ui.theme.UltronHudModule
import com.jarvis.assistant.ui.theme.UltronPalette

@Composable
fun UltronOfflineGemmaCard(
    state: OfflineModelState,
    onDownloadClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    UltronHudModule(index = 2, accentColor = UltronPalette.EmeraldOk) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Memory, contentDescription = null, tint = UltronPalette.EmeraldOk, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "OFFLINE GEMMA 3 1B (~529 MB)",
                    color = UltronPalette.EmeraldOk,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(
                    text = state.statusText,
                    color = UltronPalette.TextMuted,
                    fontSize = 11.sp
                )
            }
            if (state.isDownloaded && !state.isDownloading) {
                IconButton(onClick = onDeleteClick) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = UltronPalette.CrimsonCore)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (state.isDownloading) {
            LinearProgressIndicator(
                progress = { (state.progressPercent / 100f).coerceIn(0f, 1f) },
                color = UltronPalette.EmeraldOk,
                trackColor = Color(0xFF152236),
                modifier = Modifier.fillMaxWidth().height(6.dp)
            )
        } else if (!state.isDownloaded) {
            Button(
                onClick = onDownloadClick,
                colors = ButtonDefaults.buttonColors(containerColor = UltronPalette.EmeraldOk),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "DOWNLOAD OFFLINE GEMMA (529 MB)",
                    color = Color.Black,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }
    }
}
