package com.jarvis.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.jarvis.assistant.ui.theme.JarvisAnimatedBackdrop
import com.jarvis.assistant.ai.VoiceOption
import com.jarvis.assistant.ui.theme.JarvisPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: JarvisUiState,
    onBack: () -> Unit,
    onSaveAndAutoConfigure: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onSelectVoice: (VoiceOption) -> Unit,
    onToggleTtsFallback: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    var geminiKey by remember(uiState.geminiKeyInput) { mutableStateOf(uiState.geminiKeyInput) }
    var showApiKey by remember { mutableStateOf(false) }

    val modelsToDisplay = uiState.availableGeminiModels.ifEmpty {
        listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash")
    }

    JarvisAnimatedBackdrop(isActive = uiState.isResolvingConfig) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Jarvis Settings",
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
                    SettingsSectionCard(title = "Google AI Studio (Gemini)") {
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
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JarvisPalette.CyanGlow,
                                unfocusedBorderColor = JarvisPalette.TextMuted.copy(alpha = 0.4f),
                                focusedTextColor = JarvisPalette.TextPrimary,
                                unfocusedTextColor = JarvisPalette.TextPrimary
                            )
                        )

                        if (uiState.geminiStatusText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = uiState.geminiStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.hasGeminiKeySaved) {
                                    Color(0xFF4ADE80)
                                } else {
                                    JarvisPalette.IceBlue
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Active Model: ${uiState.activeGeminiModel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisPalette.IceBlue,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            modelsToDisplay.forEach { model ->
                                val selected = model == uiState.activeGeminiModel
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectModel(model) },
                                    label = { Text(model) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = JarvisPalette.CyanGlow.copy(alpha = 0.25f),
                                        selectedLabelColor = JarvisPalette.TextPrimary,
                                        containerColor = JarvisPalette.DeepSlate,
                                        labelColor = JarvisPalette.TextMuted
                                    )
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsSectionCard(title = "Voice Engine (bn-BD / hi-IN / ur-PK / en-US)") {
                        SettingsSwitchRow(
                            title = "Multilingual Android TTS Voice",
                            subtitle = "Speaks Bangla, Hindi, Urdu, and English responses automatically",
                            checked = uiState.useAndroidTtsFallback,
                            onCheckedChange = onToggleTtsFallback
                        )

                        if (uiState.availableVoices.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.availableVoices.forEach { voice ->
                                    FilterChip(
                                        selected = voice.id == uiState.activeVoiceId,
                                        onClick = { onSelectVoice(voice) },
                                        label = { Text(voice.name) }
                                    )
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
                        onClick = { onSaveAndAutoConfigure(geminiKey) },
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
                            text = if (uiState.isResolvingConfig) "Configuring..." else "Save & Auto-Configure",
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
