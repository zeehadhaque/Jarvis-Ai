package com.jarvis.assistant.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ai.VoiceOption
import com.jarvis.assistant.ui.components.GlassCard
import com.jarvis.assistant.ui.components.SpringPillChip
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
import com.jarvis.assistant.ui.theme.VoidBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: JarvisUiState,
    onBack: () -> Unit,
    onSaveAndAutoConfigure: (geminiKey: String, elevenKey: String) -> Unit,
    onSelectModel: (String) -> Unit,
    onSelectVoice: (VoiceOption) -> Unit,
    onToggleTtsFallback: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    var geminiKey by rememberSaveable(uiState.geminiKeyInput) {
        mutableStateOf(uiState.geminiKeyInput)
    }
    var elevenKey by rememberSaveable(uiState.elevenKeyInput) {
        mutableStateOf(uiState.elevenKeyInput)
    }
    var showGeminiKey by rememberSaveable { mutableStateOf(false) }
    var showElevenKey by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        SettingsAmbientBackdrop()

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
            ) {
                // Top Glass Navigation Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(GlassSurface)
                            .border(1.dp, GlassBorderBrush, CircleShape)
                            .clickable(onClick = onBack)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = ArcCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "SYSTEM CONFIGURATION",
                            color = ArcCyan,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = "API Keys, Neural Models & Voice Core",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Google AI Studio (Gemini) Glass Card
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ArcCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Google AI Studio (Gemini Brain)",
                                color = ArcCyan,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        GlassApiKeyField(
                            value = geminiKey,
                            onValueChange = { geminiKey = it },
                            label = "Gemini API Key",
                            placeholder = "AIza...",
                            visible = showGeminiKey,
                            onToggleVisible = { showGeminiKey = !showGeminiKey },
                            accentColor = ArcCyan
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        AutoDiscoveryStatusIndicator(
                            statusText = uiState.geminiStatusText,
                            isResolving = uiState.isResolvingConfig,
                            isConnected = uiState.hasGeminiKeySaved,
                            accentColor = if (uiState.hasGeminiKeySaved) NeonEmerald else AmberWarning
                        )

                        if (uiState.availableGeminiModels.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "অটো-ডিসকভার্ড মডেল (সক্রিয়: ${uiState.activeGeminiModel}):",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.availableGeminiModels.take(8).forEach { model ->
                                    SpringPillChip(
                                        label = model,
                                        selected = model == uiState.activeGeminiModel,
                                        accentColor = ArcCyan,
                                        onClick = { onSelectModel(model) }
                                    )
                                }
                            }
                        }
                    }

                    // 2. ElevenLabs Voice Engine Glass Card
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = HoloViolet,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ElevenLabs Voice Core (ঐচ্ছিক)",
                                color = HoloViolet,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        GlassApiKeyField(
                            value = elevenKey,
                            onValueChange = { elevenKey = it },
                            label = "ElevenLabs API Key",
                            placeholder = "sk_... (ফাঁকা রাখলে Android TTS চলবে)",
                            visible = showElevenKey,
                            onToggleVisible = { showElevenKey = !showElevenKey },
                            accentColor = HoloViolet
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        AutoDiscoveryStatusIndicator(
                            statusText = uiState.elevenStatusText,
                            isResolving = uiState.isResolvingConfig && elevenKey.isNotBlank(),
                            isConnected = elevenKey.isNotBlank() && uiState.elevenKeyInput.isNotBlank(),
                            accentColor = if (uiState.elevenKeyInput.isNotBlank()) NeonEmerald else HoloViolet
                        )

                        if (uiState.availableVoices.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "ভয়েস সিলেক্ট করুন:",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.availableVoices.take(10).forEach { voice ->
                                    SpringPillChip(
                                        label = voice.name,
                                        selected = voice.id == uiState.activeVoiceId,
                                        accentColor = NeonEmerald,
                                        onClick = { onSelectVoice(voice) }
                                    )
                                }
                            }
                        }
                    }

                    // 3. Glowing Gradient CTA Button
                    SaveConfigButton(
                        isResolving = uiState.isResolvingConfig,
                        onClick = { onSaveAndAutoConfigure(geminiKey, elevenKey) }
                    )

                    // 4. Voice Fallback & Phone Control Permissions Glass Card
                    GlassCard {
                        Text(
                            text = "ভয়েস ও সিস্টেম পারমিশন",
                            color = ArcCyan,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Android TTS ফলব্যাক",
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "ElevenLabs না থাকলে বা কোটা শেষ হলে ফোনের বিল্ট-ইন ভয়েস চালাবে",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = uiState.useAndroidTtsFallback,
                                onCheckedChange = onToggleTtsFallback,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = VoidBlack,
                                    checkedTrackColor = NeonEmerald
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        PermissionGlassRow(
                            icon = Icons.Rounded.Mic,
                            label = "মাইক্রোফোন (Voice Input)",
                            granted = uiState.hasMicPermission,
                            actionLabel = "Grant",
                            onAction = onRequestPermissions
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        PermissionGlassRow(
                            icon = Icons.Rounded.Phone,
                            label = "ডাইরেক্ট কল (CALL_PHONE)",
                            granted = uiState.hasCallPermission,
                            actionLabel = "Grant",
                            onAction = onRequestPermissions
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        PermissionGlassRow(
                            icon = Icons.Rounded.AccessibilityNew,
                            label = "Accessibility Phone Control",
                            granted = uiState.isAccessibilityEnabled,
                            actionLabel = "Settings",
                            onAction = onOpenAccessibilitySettings
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsAmbientBackdrop() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(HoloViolet.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.width * 0.2f, size.height * 0.15f),
                radius = size.maxDimension * 0.5f
            ),
            radius = size.maxDimension * 0.5f,
            center = Offset(size.width * 0.2f, size.height * 0.15f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ArcCyan.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.75f),
                radius = size.maxDimension * 0.48f
            ),
            radius = size.maxDimension * 0.48f,
            center = Offset(size.width * 0.85f, size.height * 0.75f)
        )
    }
}

@Composable
private fun GlassApiKeyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    accentColor: Color
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = TextSecondary.copy(alpha = 0.65f)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    imageVector = if (visible) {
                        Icons.Rounded.VisibilityOff
                    } else {
                        Icons.Rounded.Visibility
                    },
                    contentDescription = "Toggle Visibility",
                    tint = TextSecondary
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accentColor,
            unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
            focusedLabelColor = accentColor,
            unfocusedLabelColor = TextSecondary,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedContainerColor = DeepSpaceNavy.copy(alpha = 0.55f),
            unfocusedContainerColor = DeepSpaceNavy.copy(alpha = 0.35f)
        )
    )
}

@Composable
private fun AutoDiscoveryStatusIndicator(
    statusText: String,
    isResolving: Boolean,
    isConnected: Boolean,
    accentColor: Color
) {
    val infiniteTransition = rememberInfiniteTransition(label = "status_pulse")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )
    val animatedColor by animateColorAsState(
        targetValue = if (isResolving) ArcCyan else accentColor,
        animationSpec = tween(300),
        label = "status_color"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(animatedColor.copy(alpha = 0.08f))
            .border(1.dp, animatedColor.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        if (isResolving) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 2.dp,
                color = ArcCyan
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(animatedColor.copy(alpha = if (isConnected) dotAlpha else 0.75f))
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = statusText,
            color = if (statusText.contains("ভুল") || statusText.contains("সমস্যা")) {
                CrimsonPulse
            } else {
                TextPrimary
            },
            fontSize = 12.sp
        )
    }
}

@Composable
private fun SaveConfigButton(
    isResolving: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "save_btn_scale"
    )

    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .scale(scale)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(ArcCyan, HoloViolet)
                )
            )
            .clickable(
                enabled = !isResolving,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isResolving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = VoidBlack
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "অটো-কনফিগার হচ্ছে...",
                    color = VoidBlack,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            } else {
                Text(
                    text = "Save & Auto-Configure",
                    color = VoidBlack,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
private fun PermissionGlassRow(
    icon: ImageVector,
    label: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val statusColor = if (granted) NeonEmerald else AmberWarning
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DeepSpaceNavy.copy(alpha = 0.45f))
            .border(1.dp, statusColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                text = if (granted) "ACTIVE" else "REQUIRED",
                color = statusColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }
        if (!granted) {
            SpringPillChip(
                label = actionLabel,
                selected = true,
                accentColor = ArcCyan,
                onClick = onAction
            )
        }
    }
}
