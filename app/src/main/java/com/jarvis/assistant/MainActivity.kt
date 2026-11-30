package com.jarvis.assistant

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.ui.JarvisViewModel
import com.jarvis.assistant.ui.MainScreen
import com.jarvis.assistant.ui.SettingsScreen
import com.jarvis.assistant.ui.theme.JarvisAssistantTheme

class MainActivity : ComponentActivity() {
    private val viewModel: JarvisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            JarvisAssistantTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val voiceState by viewModel.voiceInputState.collectAsStateWithLifecycle()
                val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.refreshSystemPermissions()
                }

                val requestPermissions = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.RECORD_AUDIO,
                            Manifest.permission.CALL_PHONE
                        )
                    )
                }

                LaunchedEffect(Unit) {
                    viewModel.refreshSystemPermissions()
                }

                if (showSettings) {
                    SettingsScreen(
                        uiState = uiState,
                        onBack = { showSettings = false },
                        onSaveAndAutoConfigure = viewModel::saveAndAutoConfigure,
                        onSelectModel = viewModel::selectGeminiModel,
                        onSelectVoice = viewModel::selectElevenVoice,
                        onToggleTtsFallback = viewModel::setAndroidTtsFallback,
                        onRequestPermissions = requestPermissions,
                        onOpenAccessibilitySettings = viewModel::openAccessibilitySettings
                    )
                } else {
                    MainScreen(
                        uiState = uiState,
                        voiceState = voiceState,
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
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemPermissions()
    }
}
