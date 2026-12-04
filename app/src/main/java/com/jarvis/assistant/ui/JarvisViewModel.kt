package com.jarvis.assistant.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.ai.AutoModelResolver
import com.jarvis.assistant.ai.JarvisBrain
import com.jarvis.assistant.ai.VoiceOption
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.data.JarvisSettings
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.service.JarvisLiveService
import com.jarvis.assistant.service.PhoneActionExecutor
import com.jarvis.assistant.update.AppUpdateManager
import com.jarvis.assistant.update.UpdateUiState
import com.jarvis.assistant.voice.SpeechLanguage
import com.jarvis.assistant.voice.SpeechOutputManager
import com.jarvis.assistant.voice.VoiceInputManager
import com.jarvis.assistant.voice.VoiceInputState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val actionType: String? = null,
    val actionStatus: String? = null,
    val actionSuccess: Boolean? = null,
    val requiresAccessibility: Boolean = false,
    val usedModel: String? = null
)

data class JarvisUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isProcessingCommand: Boolean = false,
    val selectedLanguage: SpeechLanguage = SpeechLanguage.BANGLA_BD,
    val isAccessibilityEnabled: Boolean = false,
    val hasMicPermission: Boolean = false,
    val hasCallPermission: Boolean = false,
    val geminiKeyInput: String = "",
    val hasGeminiKeySaved: Boolean = false,
    val activeGeminiModel: String = JarvisSettings.DEFAULT_GEMINI_MODEL,
    val availableGeminiModels: List<String> = emptyList(),
    val elevenLabsApiKey: String = "",
    val banglaVoiceId: String = JarvisSettings.DEFAULT_BANGLA_VOICE_ID,
    val hindiVoiceId: String = JarvisSettings.DEFAULT_HINDI_VOICE_ID,
    val urduVoiceId: String = JarvisSettings.DEFAULT_URDU_VOICE_ID,
    val englishVoiceId: String = JarvisSettings.DEFAULT_ENGLISH_VOICE_ID,
    val activeVoiceId: String = JarvisSettings.DEFAULT_BANGLA_VOICE_ID,
    val activeVoiceName: String = "Bangla / Hindi / Urdu / English ElevenLabs",
    val availableVoices: List<VoiceOption> = emptyList(),
    val useAndroidTtsFallback: Boolean = true,
    val isResolvingConfig: Boolean = false,
    val geminiStatusText: String = ""
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val preferences = JarvisPreferences(appContext)
    private val modelResolver = AutoModelResolver()
    private val voiceInputManager = VoiceInputManager(appContext)
    private val speechOutputManager = SpeechOutputManager(appContext)

    private val initialSettings = preferences.loadSettings()

    val offlineGemmaEngine = com.jarvis.assistant.offline.OfflineGemmaEngine(appContext)
    val offlineModelState = offlineGemmaEngine.state
    fun downloadOfflineGemma() { viewModelScope.launch { offlineGemmaEngine.downloadModel() } }
    fun deleteOfflineGemma() { offlineGemmaEngine.deleteModel() }

    private val jarvisBrain = JarvisBrain(
        offlineEngine = offlineGemmaEngine,
        initialApiKey = initialSettings.geminiApiKey,
        initialModel = initialSettings.geminiModel,
        initialFallbackModels = initialSettings.availableModels
    )

    private val appUpdateManager = AppUpdateManager(appContext)
    val updateState: StateFlow<UpdateUiState> = appUpdateManager.state

    private val _uiState = MutableStateFlow(
        JarvisUiState(
            selectedLanguage = SpeechLanguage.fromTag(initialSettings.speechLanguageTag),
            geminiKeyInput = initialSettings.geminiApiKey,
            hasGeminiKeySaved = initialSettings.geminiApiKey.isNotBlank(),
            activeGeminiModel = initialSettings.geminiModel,
            availableGeminiModels = initialSettings.availableModels,
            elevenLabsApiKey = initialSettings.elevenLabsApiKey,
            banglaVoiceId = initialSettings.banglaVoiceId,
            hindiVoiceId = initialSettings.hindiVoiceId,
            urduVoiceId = initialSettings.urduVoiceId,
            englishVoiceId = initialSettings.englishVoiceId,
            activeVoiceId = initialSettings.banglaVoiceId,
            activeVoiceName = "Bangla / Hindi / Urdu / English ElevenLabs",
            useAndroidTtsFallback = initialSettings.useAndroidTtsFallback,
            geminiStatusText = if (initialSettings.geminiApiKey.isNotBlank()) {
                "অটো-সিলেক্টেড লেটেস্ট মডেল: ${initialSettings.geminiModel}"
            } else {
                "Gemini API Key সেট করা হয়নি"
            }
        )
    )
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()
    val voiceInputState: StateFlow<VoiceInputState> = JarvisLiveService.voiceState
    val isSpeaking: StateFlow<Boolean> = JarvisLiveService.isSpeaking
    val isAlwaysOnActive: StateFlow<Boolean> = JarvisLiveService.isAlwaysOnActive

    init {
        speechOutputManager.updateConfig(
            apiKey = initialSettings.elevenLabsApiKey,
            banglaVoice = initialSettings.banglaVoiceId,
            hindiVoice = initialSettings.hindiVoiceId,
            urduVoice = initialSettings.urduVoiceId,
            englishVoice = initialSettings.englishVoiceId,
            newAllowFallback = initialSettings.useAndroidTtsFallback
        )
        refreshSystemPermissions()
        viewModelScope.launch {
            JarvisLiveService.messages.collect { sharedMsgs ->
                _uiState.update { it.copy(messages = sharedMsgs) }
            }
        }
        viewModelScope.launch {
            JarvisLiveService.isProcessing.collect { busy ->
                _uiState.update { it.copy(isProcessingCommand = busy) }
            }
        }
        viewModelScope.launch {
            appUpdateManager.checkForUpdates(silent = true)
        }
    }

    fun checkForAppUpdates()
        viewModelScope.launch { while (true) { kotlinx.coroutines.delay(900_000L); appUpdateManager.checkForUpdates(silent = true) } } {
        viewModelScope.launch { appUpdateManager.checkForUpdates(silent = false) }
    }

    fun triggerAutoUpdate() {
        viewModelScope.launch { appUpdateManager.downloadAndInstallUpdate() }
    }

    fun refreshSystemPermissions() {
        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val callGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val accessibilityActive = JarvisAccessibilityService.isServiceEnabled(appContext)

        _uiState.update {
            it.copy(
                hasMicPermission = micGranted,
                hasCallPermission = callGranted,
                isAccessibilityEnabled = accessibilityActive
            )
        }
    }

    fun selectLanguage(language: SpeechLanguage) {
        preferences.saveSpeechLanguage(language.tag)
        _uiState.update { it.copy(selectedLanguage = language) }
    }

    fun toggleVoiceListening(onRequestMicPermission: () -> Unit) {
        refreshSystemPermissions()
        if (!_uiState.value.hasMicPermission) {
            onRequestMicPermission()
            return
        }

        if (JarvisLiveService.isAlwaysOnActive.value) {
            JarvisLiveService.stop(appContext)
        } else {
            JarvisLiveService.start(appContext)
        }
    }

    fun clearVoiceError() {
        voiceInputManager.clearError()
    }

    fun submitCommand(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        if (com.jarvis.assistant.secretary.SecretaryCoordinator.submitClarification(prompt)) return

        if (JarvisLiveService.isAlwaysOnActive.value) {
            val intent = Intent(appContext, JarvisLiveService::class.java).apply {
                action = JarvisLiveService.ACTION_TEXT_COMMAND
                putExtra(JarvisLiveService.EXTRA_COMMAND_TEXT, prompt)
            }
            appContext.startService(intent)
            return
        }

        val userMessage = ChatMessage(isUser = true, text = prompt)
        _uiState.update {
            it.copy(messages = it.messages + userMessage, isProcessingCommand = true)
        }

        viewModelScope.launch {
            val brainResult = jarvisBrain.processCommand(prompt)
            val actionJson = brainResult.actionJson

            if (actionJson != null) {
                PhoneActionExecutor.execute(appContext, actionJson) { actionResult ->
                    val assistantMessage = ChatMessage(
                        isUser = false,
                        text = brainResult.replyText,
                        actionType = actionResult.actionType,
                        actionStatus = actionResult.message,
                        actionSuccess = actionResult.success,
                        requiresAccessibility = actionResult.requiresAccessibility,
                        usedModel = brainResult.usedModel
                    )
                    _uiState.update {
                        it.copy(messages = it.messages + assistantMessage, isProcessingCommand = false)
                    }
                }
            } else {
                val assistantMessage = ChatMessage(
                    isUser = false,
                    text = brainResult.replyText,
                    usedModel = brainResult.usedModel
                )
                _uiState.update {
                    it.copy(messages = it.messages + assistantMessage, isProcessingCommand = false)
                }
            }

            speechOutputManager.speak(brainResult.replyText)
        }
    }

    fun stopSpeaking() {
        speechOutputManager.stop()
    }

    fun clearChat() {
        jarvisBrain.clearHistory()
        JarvisLiveService.clearSharedMessages()
        _uiState.update { it.copy(messages = emptyList()) }
    }

    fun openAccessibilitySettings() {
        JarvisAccessibilityService.openAccessibilitySettings(appContext)
    }

    fun saveAndAutoConfigure(
        geminiKey: String,
        elevenKey: String = _uiState.value.elevenLabsApiKey,
        banglaVoice: String = _uiState.value.banglaVoiceId,
        hindiVoice: String = _uiState.value.hindiVoiceId,
        urduVoice: String = _uiState.value.urduVoiceId,
        englishVoice: String = _uiState.value.englishVoiceId
    ) {
        val cleanGeminiKey = geminiKey.trim()
        val cleanElevenKey = elevenKey.trim()

        preferences.saveElevenLabsConfig(
            apiKey = cleanElevenKey,
            banglaVoiceId = banglaVoice,
            hindiVoiceId = hindiVoice,
            urduVoiceId = urduVoice,
            englishVoiceId = englishVoice
        )
        speechOutputManager.updateConfig(
            apiKey = cleanElevenKey,
            banglaVoice = banglaVoice,
            hindiVoice = hindiVoice,
            urduVoice = urduVoice,
            englishVoice = englishVoice,
            newAllowFallback = _uiState.value.useAndroidTtsFallback
        )

        _uiState.update {
            it.copy(
                geminiKeyInput = cleanGeminiKey,
                elevenLabsApiKey = cleanElevenKey,
                banglaVoiceId = banglaVoice,
                hindiVoiceId = hindiVoice,
                urduVoiceId = urduVoice,
                englishVoiceId = englishVoice,
                isResolvingConfig = true,
                geminiStatusText = "API Key দিয়ে দ্রুততম লেটেস্ট Gemini মডেল খোঁজা হচ্ছে..."
            )
        }

        viewModelScope.launch {
            val geminiConfig = modelResolver.resolveGeminiModel(cleanGeminiKey)

            if (geminiConfig.isValid) {
                preferences.saveGeminiConfig(
                    apiKey = cleanGeminiKey,
                    selectedModel = geminiConfig.selectedModel,
                    availableModels = geminiConfig.availableModels
                )
                jarvisBrain.updateConfig(
                    newKey = cleanGeminiKey,
                    autoSelectedModel = geminiConfig.selectedModel,
                    discoveredModels = geminiConfig.availableModels
                )
                JarvisLiveService.reloadConfig(appContext)
            }

            _uiState.update { state ->
                state.copy(
                    isResolvingConfig = false,
                    hasGeminiKeySaved = if (geminiConfig.isValid) true else state.hasGeminiKeySaved,
                    activeGeminiModel = if (geminiConfig.isValid) geminiConfig.selectedModel else state.activeGeminiModel,
                    availableGeminiModels = if (geminiConfig.isValid) geminiConfig.availableModels else state.availableGeminiModels,
                    geminiStatusText = if (geminiConfig.isValid) {
                        "কানেক্টেড! অটো-সিলেক্টেড লেটেস্ট মডেল: ${geminiConfig.selectedModel}"
                    } else {
                        geminiConfig.errorMessage ?: "Gemini কনফিগার করা যায়নি"
                    }
                )
            }
        }
    }

    fun selectGeminiModel(model: String) {
        preferences.saveSelectedGeminiModel(model)
        jarvisBrain.updateConfig(
            newKey = _uiState.value.geminiKeyInput,
            autoSelectedModel = model,
            discoveredModels = _uiState.value.availableGeminiModels
        )
        JarvisLiveService.reloadConfig(appContext)
        _uiState.update {
            it.copy(activeGeminiModel = model, geminiStatusText = "অটো-সিলেক্টেড মডেল: $model")
        }
    }

    fun selectElevenVoice(voice: VoiceOption) {
        _uiState.update { it.copy(activeVoiceId = voice.id, activeVoiceName = voice.name) }
    }

    fun setAndroidTtsFallback(enabled: Boolean) {
        preferences.saveTtsFallback(enabled)
        speechOutputManager.updateConfig(newAllowFallback = enabled)
        _uiState.update { it.copy(useAndroidTtsFallback = enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceInputManager.destroy()
        speechOutputManager.release()
    }
}
