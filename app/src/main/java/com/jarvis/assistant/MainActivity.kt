package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.os.Bundle
import android.speech.RecognizerIntent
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
import com.jarvis.assistant.ui.JarvisViewModel
import com.jarvis.assistant.ui.MainScreen
import com.jarvis.assistant.ui.SettingsScreen
import com.jarvis.assistant.ui.theme.JarvisAssistantTheme
import com.jarvis.assistant.ui.theme.JarvisPalette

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
                val updateState by viewModel.updateState.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.refreshSystemPermissions()
                }

                val speechDialogLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                        val spokenText = matches?.firstOrNull()?.trim().orEmpty()
                        if (spokenText.isNotEmpty()) {
                            viewModel.submitCommand(spokenText)
                        }
                    }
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
                        updateState = updateState,
                        onBack = { showSettings = false },
                        onSaveAndAutoConfigure = viewModel::saveAndAutoConfigure,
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
                            voiceState = voiceState,
                            isSpeaking = isSpeaking,
                            onSelectLanguage = viewModel::selectLanguage,
                            onMicClick = {
                                viewModel.toggleVoiceListening(
                                    onRequestMicPermission = requestPermissions,
                                    onFallbackToSystemDialog = {
                                        try {
                                            speechDialogLauncher.launch(viewModel.buildSpeechDialogIntent())
                                        } catch (_: Exception) {
                                            viewModel.reportSpeechFallbackUnavailable()
                                        }
                                    }
                                )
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
                                        color = JarvisPalette.TextPrimary,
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
