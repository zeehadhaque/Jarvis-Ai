package com.jarvis.assistant

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.ui.ZeeAiViewModel
import com.jarvis.assistant.ui.MainScreen
import com.jarvis.assistant.ui.SettingsScreen
import com.jarvis.assistant.ui.theme.ZeeAiAssistantTheme
import com.jarvis.assistant.ui.theme.com.jarvis.assistant.ui.theme.UltronPalette

class MainActivity : ComponentActivity() {
    private val viewModel: ZeeAiViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ZeeAiAssistantTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val voiceState by viewModel.voiceInputState.collectAsStateWithLifecycle()
                val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
                val isAlwaysOnActive by viewModel.isAlwaysOnActive.collectAsStateWithLifecycle()
                val updateState by viewModel.updateState.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.refreshSystemPermissions()
                }

                val requestPermissions = {
                    val perms = mutableListOf(
                        Manifest.permission.RECORD_AUDIO,
                        Manifest.permission.CALL_PHONE,
                        Manifest.permission.READ_CONTACTS
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        perms.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    permissionLauncher.launch(perms.toTypedArray())
                }

                LaunchedEffect(Unit) {
                    viewModel.refreshSystemPermissions()
                }

                val effectiveVoiceState = if (isAlwaysOnActive) {
                    voiceState.copy(isListening = true)
                } else {
                    voiceState
                }

                if (showSettings) {
                    SettingsScreen(
                        uiState = uiState,
                        updateState = updateState,
                        onBack = { showSettings = false },
                        onSaveAndAutoConfigure = { gKey, eKey, bnV, hiV, urV, enV -> viewModel.saveAndAutoConfigure(gKey, eKey, bnV, hiV, urV, enV) },
                        onSelectModel = viewModel::selectGeminiModel,
                        onSelectVoice = viewModel::selectElevenVoice,
                        onToggleTtsFallback = viewModel::setAndroidTtsFallback,
                        onRequestPermissions = requestPermissions,
                        onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                        onCheckUpdates = viewModel::checkForAppUpdates,
                        onTriggerAutoUpdate = viewModel::triggerAutoUpdate
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MainScreen(
                            uiState = uiState,
                            voiceState = effectiveVoiceState,
                            isSpeaking = isSpeaking,
                            onSelectLanguage = viewModel::selectLanguage,
                            onMicClick = {
                                viewModel.toggleVoiceListening(onRequestMicPermission = requestPermissions)
                            },
                            onSendText = viewModel::submitCommand,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onClearChat = viewModel::clearChat,
                            onClearVoiceError = viewModel::clearVoiceError,
                            onOpenSettings = { showSettings = true },
                            onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                            onRequestMicPermission = requestPermissions
                        )

                        if (updateState.isUpdateAvailable || updateState.isDownloading) {
                            Card(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 62.dp)
                                    .fillMaxWidth()
                                    .clickable(enabled = !updateState.isDownloading) {
                                        viewModel.triggerAutoUpdate()
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFF0F2922)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = null,
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(
                                        text = updateState.statusMessage.ifBlank {
                                            "নতুন আপডেট পাওয়া গেছে! ট্যাপ করে ইনস্টল করুন"
                                        },
                                        color = com.jarvis.assistant.ui.theme.UltronPalette.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemPermissions()
    }
}
