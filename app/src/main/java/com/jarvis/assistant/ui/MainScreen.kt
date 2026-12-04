package com.jarvis.assistant.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.components.AnimatedWaveformBars
import com.jarvis.assistant.ui.components.GlassAlertPill
import com.jarvis.assistant.ui.components.GlassCard
import com.jarvis.assistant.ui.components.GlassChatBubble
import com.jarvis.assistant.ui.components.ZeeAiOrb
import com.jarvis.assistant.ui.components.SpringPillChip
import com.jarvis.assistant.ui.theme.AmberWarning
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.ElevatedHud
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCyanBrush
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.CarbonPanel
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.EmeraldOk
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.TextPrimary
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.TextMuted
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette.ObsidianDeep
import com.jarvis.assistant.voice.SpeechLanguage
import com.jarvis.assistant.voice.VoiceInputState

@Composable
fun MainScreen(
    uiState: ZeeAiUiState,
    voiceState: VoiceInputState,
    isSpeaking: Boolean,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onMicClick: () -> Unit,
    onSendText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onClearChat: () -> Unit,
    onClearVoiceError: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestMicPermission: () -> Unit
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val expandOrb = uiState.messages.isEmpty() ||
        voiceState.isListening ||
        isSpeaking ||
        uiState.isProcessingCommand
    val orbSize by animateDpAsState(
        targetValue = if (expandOrb) 184.dp else 102.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "orb_size_anim"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(com.jarvis.assistant.ui.theme.UltronPalette.ObsidianDeep)
    ) {
        AmbientVoidBackdrop()

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                TopHudBar(
                    uiState = uiState,
                    isListening = voiceState.isListening,
                    isSpeaking = isSpeaking,
                    onClearChat = onClearChat,
                    onOpenSettings = onOpenSettings,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings
                )

                HudWarningSection(
                    uiState = uiState,
                    voiceState = voiceState,
                    onOpenSettings = onOpenSettings,
                    onRequestMicPermission = onRequestMicPermission,
                    onDismissVoiceError = onClearVoiceError
                )

                // Centerpiece Arc Reactor Core + Live Waveform + Transcript Overlay
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    com.jarvis.assistant.ui.hud.UltronLiveUpdateCard(state = updateState, onInstallClick = { viewModel.triggerAutoUpdate() })
                ZeeAiOrb(
                        isListening = voiceState.isListening,
                        isProcessing = uiState.isProcessingCommand,
                        isSpeaking = isSpeaking,
                        rmsNormalized = voiceState.rmsNormalized,
                        orbSize = orbSize,
                        onClick = {
                            if (isSpeaking && !voiceState.isListening) {
                                onStopSpeaking()
                            } else {
                                onMicClick()
                            }
                        }
                    )

                    val statusLabel = when {
                        voiceState.isListening -> "LISTENING • ${uiState.selectedLanguage.label}"
                        uiState.isProcessingCommand -> "PROCESSING NEURAL COMMAND..."
                        isSpeaking -> "SPEAKING • TAP CORE TO MUTE"
                        else -> "ARC CORE STANDBY • TAP TO SPEAK"
                    }
                    val statusColor by animateColorAsState(
                        targetValue = when {
                            voiceState.isListening -> com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore
                            uiState.isProcessingCommand -> com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore
                            isSpeaking -> com.jarvis.assistant.ui.theme.UltronPalette.EmeraldOk
                            else -> com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan
                        },
                        animationSpec = tween(300),
                        label = "hud_status_color"
                    )

                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )

                    AnimatedVisibility(
                        visible = voiceState.isListening || isSpeaking || uiState.isProcessingCommand,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            AnimatedWaveformBars(
                                isListening = voiceState.isListening,
                                isSpeaking = isSpeaking,
                                isProcessing = uiState.isProcessingCommand,
                                rmsNormalized = voiceState.rmsNormalized
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = voiceState.isListening,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = 12.dp
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = voiceState.partialText.ifBlank {
                                        "শুনছি (${uiState.selectedLanguage.label})... কথা বলুন"
                                    },
                                    color = com.jarvis.assistant.ui.theme.UltronPalette.TextPrimary,
                                    fontSize = 14.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Language Selector Chips + Quick Action Pills
                LanguageAndQuickActionChips(
                    selectedLanguage = uiState.selectedLanguage,
                    showQuickCommands = uiState.messages.isEmpty(),
                    onSelectLanguage = onSelectLanguage,
                    onQuickCommand = onSendText
                )

                // Chat Stream / Standby Info
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (uiState.messages.isEmpty()) {
                        StandbyWelcomeGlassCard(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 20.dp)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.messages, key = { it.id }) { msg ->
                                val modelNote = if (!msg.isUser &&
                                    !msg.usedModel.isNullOrBlank() &&
                                    msg.usedModel != uiState.activeGeminiModel
                                ) {
                                    "Fallback model: ${msg.usedModel}"
                                } else {
                                    null
                                }
                                GlassChatBubble(
                                    text = msg.text,
                                    isUser = msg.isUser,
                                    actionType = msg.actionType,
                                    actionStatus = msg.actionStatus,
                                    actionSuccess = msg.actionSuccess,
                                    requiresAccessibility = msg.requiresAccessibility,
                                    usedModelLabel = modelNote,
                                    onOpenAccessibilitySettings = onOpenAccessibilitySettings
                                )
                            }
                            if (uiState.isProcessingCommand) {
                                item(key = "thinking_pill") {
                                    ProcessingGlassPill()
                                }
                            }
                        }
                    }
                }

                FloatingGlassBottomDock(
                    inputText = inputText,
                    onInputTextChange = { inputText = it },
                    isListening = voiceState.isListening,
                    rmsNormalized = voiceState.rmsNormalized,
                    isProcessing = uiState.isProcessingCommand,
                    isSpeaking = isSpeaking,
                    onMicClick = onMicClick,
                    onStopSpeaking = onStopSpeaking,
                    onSend = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty()) {
                            inputText = ""
                            onSendText(trimmed)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AmbientVoidBackdrop() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan.copy(alpha = 0.11f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.24f),
                radius = size.maxDimension * 0.55f
            ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.5f, size.height * 0.24f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.82f),
                radius = size.maxDimension * 0.45f
            ),
            radius = size.maxDimension * 0.45f,
            center = Offset(size.width * 0.85f, size.height * 0.82f)
        )
    }
}

@Composable
private fun TopHudBar(
    uiState: ZeeAiUiState,
    isListening: Boolean,
    isSpeaking: Boolean,
    onClearChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dotColor = when {
                    isListening -> com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore
                    isSpeaking -> com.jarvis.assistant.ui.theme.UltronPalette.EmeraldOk
                    uiState.hasGeminiKeySaved -> com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan
                    else -> AmberWarning
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "J.A.R.V.I.S.",
                        color = com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "MARK VII NEURAL INTERFACE",
                        color = com.jarvis.assistant.ui.theme.UltronPalette.TextMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.messages.isNotEmpty()) {
                    GlassIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Clear Chat",
                        tint = com.jarvis.assistant.ui.theme.UltronPalette.TextMuted,
                        onClick = onClearChat
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan,
                    onClick = onOpenSettings
                )
            }
        }

        // Glowing HUD Status Pills (Gemini Model, Voice, Accessibility)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HudStatusPill(
                icon = Icons.Rounded.AutoAwesome,
                label = if (uiState.hasGeminiKeySaved) uiState.activeGeminiModel else "No API Key",
                color = if (uiState.hasGeminiKeySaved) com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan else AmberWarning,
                onClick = onOpenSettings
            )

            HudStatusPill(
                icon = Icons.Rounded.RecordVoiceOver,
                label = "Multilingual TTS",
                color = com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan,
                onClick = onOpenSettings
            )

            HudStatusPill(
                icon = Icons.Rounded.AccessibilityNew,
                label = if (uiState.isAccessibilityEnabled) "Accessibility Active" else "Enable Accessibility",
                color = if (uiState.isAccessibilityEnabled) com.jarvis.assistant.ui.theme.UltronPalette.EmeraldOk else AmberWarning,
                onClick = onOpenAccessibilitySettings
            )
        }
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(com.jarvis.assistant.ui.theme.UltronPalette.CarbonPanel)
            .border(1.dp, com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCyanBrush, CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun HudStatusPill(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = 0.11f))
            .border(1.dp, color.copy(alpha = 0.42f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun HudWarningSection(
    uiState: ZeeAiUiState,
    voiceState: VoiceInputState,
    onOpenSettings: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onDismissVoiceError: () -> Unit
) {
    val hasWarnings = !uiState.hasGeminiKeySaved ||
        !uiState.hasMicPermission ||
        !voiceState.errorMessage.isNullOrBlank()

    if (!hasWarnings) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!uiState.hasGeminiKeySaved) {
            GlassAlertPill(
                text = "Gemini API Key সেট করুন কমান্ড চালানোর জন্য।",
                actionLabel = "Setup",
                accentColor = AmberWarning,
                onAction = onOpenSettings
            )
        }
        if (!uiState.hasMicPermission) {
            GlassAlertPill(
                text = "ভয়েস কমান্ডের জন্য মাইক্রোফোন পারমিশন দিন।",
                actionLabel = "Allow",
                accentColor = com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan,
                onAction = onRequestMicPermission
            )
        }
        if (!voiceState.errorMessage.isNullOrBlank()) {
            GlassAlertPill(
                text = voiceState.errorMessage,
                actionLabel = "OK",
                accentColor = com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore,
                onAction = onDismissVoiceError
            )
        }
    }
}

@Composable
private fun LanguageAndQuickActionChips(
    selectedLanguage: SpeechLanguage,
    showQuickCommands: Boolean,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onQuickCommand: (String) -> Unit
) {
    val quickCommands = listOf(
        "Open YouTube" to "YouTube ওপেন করো",
        "Flashlight On" to "ফ্ল্যাশলাইট অন করো",
        "Scroll Down" to "নিচে স্ক্রল করো",
        "Open WhatsApp" to "WhatsApp ওপেন করো",
        "Go Home" to "হোম স্ক্রিনে যাও"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpeechLanguage.entries.forEach { lang ->
                SpringPillChip(
                    label = lang.label,
                    selected = lang == selectedLanguage,
                    accentColor = com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan,
                    onClick = { onSelectLanguage(lang) }
                )
            }
        }

        AnimatedVisibility(
            visible = showQuickCommands,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickCommands.forEach { (label, prompt) ->
                    SpringPillChip(
                        label = label,
                        selected = false,
                        accentColor = com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore,
                        onClick = { onQuickCommand(prompt) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StandbyWelcomeGlassCard(modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        contentPadding = 18.dp
    ) {
        Text(
            text = "Arc Core সক্রিয় আছে",
            color = com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "বাংলা, हिन्दी বা English-এ কথা বলুন অথবা ওপরের কুইক কমান্ড ট্যাপ করে ফোন কন্ট্রোল করুন।",
            color = com.jarvis.assistant.ui.theme.UltronPalette.TextMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ProcessingGlassPill() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(com.jarvis.assistant.ui.theme.UltronPalette.CarbonPanel)
            .border(1.dp, com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCyanBrush, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "ZEEAI প্রসেস করছে...",
            color = com.jarvis.assistant.ui.theme.UltronPalette.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun FloatingGlassBottomDock(
    inputText: String,
    onInputTextChange: (String) -> Unit,
    isListening: Boolean,
    rmsNormalized: Float,
    isProcessing: Boolean,
    isSpeaking: Boolean,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSend: () -> Unit
) {
    val micInteraction = remember { MutableInteractionSource() }
    val micPressed by micInteraction.collectIsPressedAsState()
    val micScale by animateFloatAsState(
        targetValue = when {
            micPressed -> 0.90f
            isListening -> 1.04f + (rmsNormalized.coerceIn(0f, 1f) * 0.18f)
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "dock_mic_scale"
    )

    val dockShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(dockShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(com.jarvis.assistant.ui.theme.UltronPalette.CarbonPanel, com.jarvis.assistant.ui.theme.UltronPalette.ElevatedHud.copy(alpha = 0.85f))
                    )
                )
                .border(1.dp, com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCyanBrush, dockShape)
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = "কমান্ড লিখুন বা মাইকে বলুন...",
                        color = com.jarvis.assistant.ui.theme.UltronPalette.TextMuted,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = onInputTextChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = com.jarvis.assistant.ui.theme.UltronPalette.TextPrimary,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (inputText.isNotBlank()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan.copy(alpha = 0.16f))
                        .border(1.dp, com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan.copy(alpha = 0.5f), CircleShape)
                        .clickable(enabled = !isProcessing, onClick = onSend)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send",
                        tint = com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isSpeaking) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(com.jarvis.assistant.ui.theme.UltronPalette.EmeraldOk.copy(alpha = 0.16f))
                        .border(1.dp, com.jarvis.assistant.ui.theme.UltronPalette.EmeraldOk.copy(alpha = 0.5f), CircleShape)
                        .clickable(onClick = onStopSpeaking)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop Voice",
                        tint = com.jarvis.assistant.ui.theme.UltronPalette.EmeraldOk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .scale(micScale)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (isListening) {
                                listOf(com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore, com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore)
                            } else {
                                listOf(com.jarvis.assistant.ui.theme.UltronPalette.ElectricCyan, com.jarvis.assistant.ui.theme.UltronPalette.CrimsonCore)
                            }
                        )
                    )
                    .clickable(
                        interactionSource = micInteraction,
                        indication = null,
                        onClick = onMicClick
                    )
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isListening) "Stop Listening" else "Voice Input",
                    tint = com.jarvis.assistant.ui.theme.UltronPalette.ObsidianDeep,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
