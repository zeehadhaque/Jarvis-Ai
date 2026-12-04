package com.jarvis.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.BuildConfig
import com.jarvis.assistant.ai.VoiceOption
import com.jarvis.assistant.ui.theme.JarvisAnimatedBackdrop
import com.jarvis.assistant.ui.theme.JarvisPalette
import com.jarvis.assistant.update.UpdateUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: JarvisUiState,
    updateState: UpdateUiState = UpdateUiState(),
    onBack: () -> Unit,
    onSaveAndAutoConfigure: (String, String, String, String, String, String) -> Unit,
    onSelectModel: (String) -> Unit,
    onSelectVoice: (VoiceOption) -> Unit,
    onToggleTtsFallback: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onCheckUpdates: () -> Unit = {},
    onTriggerAutoUpdate: () -> Unit = {}
) {
    var geminiKey by remember(uiState.geminiKeyInput) { mutableStateOf(uiState.geminiKeyInput) }
    var elevenKey by remember(uiState.elevenLabsApiKey) { mutableStateOf(uiState.elevenLabsApiKey) }
    var bnVoice by remember(uiState.banglaVoiceId) { mutableStateOf(uiState.banglaVoiceId) }
    var hiVoice by remember(uiState.hindiVoiceId) { mutableStateOf(uiState.hindiVoiceId) }
    var urVoice by remember(uiState.urduVoiceId) { mutableStateOf(uiState.urduVoiceId) }
    var enVoice by remember(uiState.englishVoiceId) { mutableStateOf(uiState.englishVoiceId) }
    var showApiKey by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = JarvisPalette.CyanGlow,
        unfocusedBorderColor = JarvisPalette.TextMuted.copy(alpha = 0.4f),
        focusedTextColor = JarvisPalette.TextPrimary,
        unfocusedTextColor = JarvisPalette.TextPrimary
    )

    JarvisAnimatedBackdrop(isActive = uiState.isResolvingConfig || updateState.isDownloading) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "ZeeAi Neural Core",
                            color = JarvisPalette.TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = JarvisPalette.CyanGlow
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = JarvisPalette.VoidNight.copy(alpha = 0.85f)
                    )
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SettingsSectionCard(title = "Google AI Studio (Fast Auto Latest Model)") {
                        OutlinedTextField(
                            value = geminiKey,
                            onValueChange = { geminiKey = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Gemini API Key") },
                            singleLine = true,
                            visualTransformation = if (showApiKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = JarvisPalette.CyanGlow
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) {
                                            Icons.Default.VisibilityOff
                                        } else {
                                            Icons.Default.Visibility
                                        },
                                        contentDescription = "Toggle key visibility",
                                        tint = JarvisPalette.TextMuted
                                    )
                                }
                            },
                            colors = fieldColors
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = JarvisPalette.CyanGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "Auto Latest Model: ${uiState.activeGeminiModel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = JarvisPalette.IceBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (uiState.geminiStatusText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uiState.geminiStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.hasGeminiKeySaved) {
                                    Color(0xFF4ADE80)
                                } else {
                                    JarvisPalette.TextMuted
                                }
                            )
                        }
                    }
                }

                item {
                    SettingsSectionCard(title = "ElevenLabs Multilingual Voices") {
                        OutlinedTextField(
                            value = elevenKey,
                            onValueChange = { elevenKey = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("ElevenLabs API Key (Optional for Fast TTS)") },
                            singleLine = true,
                            visualTransformation = if (showApiKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            colors = fieldColors
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = bnVoice,
                            onValueChange = { bnVoice = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Bangla Voice ID") },
                            singleLine = true,
                            colors = fieldColors
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = hiVoice,
                            onValueChange = { hiVoice = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Hindi Voice ID") },
                            singleLine = true,
                            colors = fieldColors
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = urVoice,
                            onValueChange = { urVoice = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Urdu Voice ID") },
                            singleLine = true,
                            colors = fieldColors
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = enVoice,
                            onValueChange = { enVoice = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("English Voice ID") },
                            singleLine = true,
                            colors = fieldColors
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsSwitchRow(
                            title = "Instant Android TTS Fallback",
                            subtitle = "Speaks immediately if ElevenLabs key is empty or slow",
                            checked = uiState.useAndroidTtsFallback,
                            onCheckedChange = onToggleTtsFallback
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = "App Auto-Update (v${BuildConfig.VERSION_NAME})") {
                        Text(
                            text = updateState.statusMessage.ifBlank {
                                "নতুন আপডেট এলে এখান থেকেই এক ট্যাপে অটো-ডাউনলোড ও ইনস্টল হবে।"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (updateState.isUpdateAvailable) Color(0xFF4ADE80) else JarvisPalette.TextMuted
                        )

                        if (updateState.isDownloading) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { updateState.downloadProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = JarvisPalette.CyanGlow
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCheckUpdates,
                                enabled = !updateState.isChecking && !updateState.isDownloading,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (updateState.isChecking) "Checking..." else "Check Update")
                            }

                            if (updateState.isUpdateAvailable) {
                                Button(
                                    onClick = onTriggerAutoUpdate,
                                    enabled = !updateState.isDownloading,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF4ADE80),
                                        contentColor = JarvisPalette.VoidNight
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Update Now", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                item {
                    SettingsSectionCard(title = "Phone Automation & Permissions") {
                        PermissionStatusRow(
                            icon = Icons.Default.Mic,
                            label = "Microphone Permission",
                            granted = uiState.hasMicPermission
                        )
                        PermissionStatusRow(
                            icon = Icons.Default.Phone,
                            label = "SIM 1 / SIM 2 Call Permission",
                            granted = uiState.hasCallPermission
                        )
                        PermissionStatusRow(
                            icon = Icons.Default.Security,
                            label = "Accessibility Automation Service",
                            granted = uiState.isAccessibilityEnabled
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRequestPermissions,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Permissions")
                            }

                            OutlinedButton(
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Accessibility")
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            onSaveAndAutoConfigure(
                                geminiKey,
                                elevenKey,
                                bnVoice,
                                hiVoice,
                                urVoice,
                                enVoice
                            )
                        },
                        enabled = !uiState.isResolvingConfig,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JarvisPalette.CyanGlow,
                            contentColor = JarvisPalette.VoidNight
                        )
                    ) {
                        if (uiState.isResolvingConfig) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = JarvisPalette.VoidNight,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (uiState.isResolvingConfig) "Detecting Latest Model..." else "Save & Auto-Configure",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = JarvisPalette.CardGlass.copy(alpha = 0.9f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = JarvisPalette.CyanGlow,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = JarvisPalette.TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = JarvisPalette.TextMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = JarvisPalette.VoidNight,
                checkedTrackColor = JarvisPalette.CyanGlow
            )
        )
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    label: String,
    granted: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = JarvisPalette.IceBlue,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = JarvisPalette.TextPrimary
            )
        }
        Text(
            text = if (granted) "Granted" else "Required",
            style = MaterialTheme.typography.labelLarge,
            color = if (granted) Color(0xFF4ADE80) else Color(0xFFFBBF24),
            fontWeight = FontWeight.SemiBold
        )
    }
}

// release-sync: 2026-11-30T14:22:06Z
