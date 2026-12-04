package com.jarvis.assistant.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.hud.UltronAnimatedActionOption
import com.jarvis.assistant.ui.hud.UltronAnimatedToggleOption
import com.jarvis.assistant.ui.hud.UltronOfflineGemmaCard
import com.jarvis.assistant.ui.theme.JarvisAnimatedBackdrop
import com.jarvis.assistant.ui.theme.UltronHudModule
import com.jarvis.assistant.ui.theme.UltronPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: JarvisViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val offlineState by viewModel.offlineModelState.collectAsState()

    var apiKey by remember(uiState.geminiKeyInput) { mutableStateOf(uiState.geminiKeyInput) }
    var elevenKey by remember(uiState.elevenLabsApiKey) { mutableStateOf(uiState.elevenLabsApiKey) }
    var banglaVoice by remember(uiState.banglaVoiceId) { mutableStateOf(uiState.banglaVoiceId) }

    JarvisAnimatedBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "ZEEAI • NEURAL & HUD OPTIONS",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = UltronPalette.ElectricCyan
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = UltronPalette.CrimsonCore)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xAA050811))
                )
            }
        ) { innerPadding ->
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                // Option Block 1: Gemini Turbo Neural Link
                UltronHudModule(index = 0, accentColor = UltronPalette.ElectricCyan) {
                    Text(
                        text = "01 // GEMINI TURBO NEURAL LINK",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = UltronPalette.ElectricCyan
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = uiState.geminiStatusText,
                        fontSize = 11.sp,
                        color = UltronPalette.TextMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("Gemini API Key", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    UltronAnimatedActionOption(
                        title = "SAVE & AUTO-SYNC FAST MODEL",
                        subtitle = "Instant low-latency neural routing",
                        icon = Icons.Rounded.Bolt,
                        accentColor = UltronPalette.ElectricCyan,
                        badgeText = uiState.activeGeminiModel.take(14),
                        index = 1,
                        onClick = { viewModel.saveAndAutoConfigure(apiKey, elevenKey, banglaVoice, uiState.hindiVoiceId, uiState.urduVoiceId, uiState.englishVoiceId) }
                    )
                }

                // Option Block 2: ElevenLabs & Instant Voice Synthesis
                UltronHudModule(index = 2, accentColor = UltronPalette.CrimsonCore) {
                    Text(
                        text = "02 // VOICE SYNTHESIS & ELEVENLABS",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = UltronPalette.CrimsonCore
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = elevenKey,
                        onValueChange = { elevenKey = it },
                        label = { Text("ElevenLabs API Key (Optional)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = banglaVoice,
                        onValueChange = { banglaVoice = it },
                        label = { Text("Bangla Voice ID", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Option Block 3: Separate Animated Toggle for Instant Android TTS Fallback
                UltronAnimatedToggleOption(
                    title = "03 // INSTANT OFFLINE TTS BOOST",
                    subtitle = "Zero-delay speech when network or ElevenLabs is slow",
                    checked = uiState.useAndroidTtsFallback,
                    accentColor = UltronPalette.PlasmaAmber,
                    index = 3,
                    onCheckedChange = { viewModel.setAndroidTtsFallback(it) }
                )

                // Option Block 4: Dedicated Offline Gemma 3 1B (529MB) Module
                UltronOfflineGemmaCard(
                    state = offlineState,
                    onDownloadClick = { viewModel.downloadOfflineGemma() },
                    onDeleteClick = { viewModel.deleteOfflineGemma() }
                )

                // Option Block 5: Dedicated GitHub In-App Auto-Update Trigger
                UltronAnimatedActionOption(
                    title = "05 // GITHUB LIVE OTA UPDATE ENGINE",
                    subtitle = if (updateState.isUpdateAvailable) "Update ready: ${updateState.latestReleaseTitle}" else "Auto-checks releases/latest in app",
                    icon = Icons.Rounded.SystemUpdate,
                    accentColor = UltronPalette.EmeraldOk,
                    badgeText = if (updateState.isUpdateAvailable) "INSTALL" else "CHECK",
                    index = 4,
                    onClick = {
                        if (updateState.isUpdateAvailable) viewModel.triggerAutoUpdate()
                        else viewModel.checkForAppUpdates()
                    }
                )

                // Option Block 6: Separate System Automation & Accessibility Shortcut
                UltronAnimatedActionOption(
                    title = "06 // ACCESSIBILITY & SECRETARY PERMISSIONS",
                    subtitle = "Enable screen control, dual-SIM calls & auto DM/YouTube",
                    icon = Icons.Rounded.AccessibilityNew,
                    accentColor = UltronPalette.CrimsonCore,
                    badgeText = "OPEN",
                    index = 5,
                    onClick = { viewModel.openAccessibilitySettings() }
                )

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
