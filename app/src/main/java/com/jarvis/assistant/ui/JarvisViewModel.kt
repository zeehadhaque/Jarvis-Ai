package com.jarvis.assistant.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.ai.AutoModelResolver
import com.jarvis.assistant.ai.JarvisBrain
import com.jarvis.assistant.ai.VoiceOption
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.service.PhoneActionExecutor
import com.jarvis.assistant.voice.SpeechLanguage
import com.jarvis.assistant.voice.SpeechOutputManager
import com.jarvis.assistant.voice.VoiceInputManager
import com.jarvis.assistant.voice.VoiceInputState
import kotlinx.coroutines.async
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
    val elevenKeyInput: String = "",
    val hasGeminiKeySaved: Boolean = false,
    val activeGeminiModel: String = "gemini-2.5-flash",
    val availableGeminiModels: List<String> = emptyList(),
    val activeElevenModel: String = "eleven_multilingual_v2",
    val activeVoiceId: String = "pNInz6obpgDQGcFmaJgB",
    val activeVoiceName: String = "Adam",
    val availableVoices: List<VoiceOption> = emptyList(),
    val useAndroidTtsFallback: Boolean = true,
    val isResolvingConfig: Boolean = false,
    val geminiStatusText: String = "",
    val elevenStatusText: String = ""
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val preferences = JarvisPreferences(appContext)
    private val modelResolver = AutoModelResolver()
    private val voiceInputManager = VoiceInputManager(appContext)

    private val initialSettings = preferences.loadSettings()

    private val jarvisBrain = JarvisBrain(
        initialApiKey = initialSettings.geminiApiKey,
        initialModel = initialSettings.geminiModel,
        initialFallbackModels = initialSettings.availableModels
    )

    private val speechOutputManager = SpeechOutputManager(
        context = appContext,
        initialElevenKey = initialSettings.elevenLabsApiKey,
        initialVoiceId = initialSettings.elevenLabsVoiceId,
        initialModelId = initialSettings.elevenLabsModel
    )

    private val _uiState = MutableStateFlow(
        JarvisUiState(
            selectedLanguage = SpeechLanguage.fromTag(initialSettings.speechLanguageTag),
            geminiKeyInput = initialSettings.geminiApiKey,
            elevenKeyInput = initialSettings.elevenLabsApiKey,
            hasGeminiKeySaved = initialSettings.geminiApiKey.isNotBlank(),
            activeGeminiModel = initialSettings.geminiModel,
            availableGeminiModels = initialSettings.availableModels,
            activeElevenModel = initialSettings.elevenLabsModel,
            activeVoiceId = initialSettings.elevenLabsVoiceId,
            activeVoiceName = initialSettings.elevenLabsVoiceName,
            useAndroidTtsFallback = initialSettings.useAndroidTtsFallback,
            geminiStatusText = if (initialSettings.geminiApiKey.isNotBlank()) {
                "কানেক্টেড: ${initialSettings.geminiModel}"
            } else {
                "Gemini API Key সেট করা হয়নি"
            },
            elevenStatusText = if (initialSettings.elevenLabsApiKey.isNotBlank()) {
                "ভয়েস রেডি: ${initialSettings.elevenLabsVoiceName} (${initialSettings.elevenLabsModel})"
            } else {
                "ঐচ্ছিক: না দিলে Android TTS ব্যবহার হবে"
            }
        )
    )
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()
    val voiceInputState: StateFlow<VoiceInputState> = voiceInputManager.state
    val isSpeaking: StateFlow<Boolean> = speechOutputManager.isSpeaking

    init {
        speechOutputManager.updateConfig(
            elevenKey = initialSettings.elevenLabsApiKey,
            voiceId = initialSettings.elevenLabsVoiceId,
            modelId = initialSettings.elevenLabsModel,
            allowFallback = initialSettings.useAndroidTtsFallback
        )
        refreshSystemPermissions()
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
        voiceInputManager.refreshAvailability()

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

        if (voiceInputState.value.isListening) {
            voiceInputManager.stopListening()
            return
        }

        speechOutputManager.stop()
        voiceInputManager.startListening(_uiState.value.selectedLanguage.tag) { transcript ->
            submitCommand(transcript)
        }
    }

    fun clearVoiceError() {
        voiceInputManager.clearError()
    }

    fun submitCommand(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _uiState.value.isProcessingCommand) return

        val userMessage = ChatMessage(isUser = true, text = prompt)
        _uiState.update {
            it.copy(
                messages = it.messages + userMessage,
                isProcessingCommand = true
            )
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
                        it.copy(
                            messages = it.messages + assistantMessage,
                            isProcessingCommand = false
                        )
                    }
                }
            } else {
                val assistantMessage = ChatMessage(
                    isUser = false,
                    text = brainResult.replyText,
                    usedModel = brainResult.usedModel
                )
                _uiState.update {
                    it.copy(
                        messages = it.messages + assistantMessage,
                        isProcessingCommand = false
                    )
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
        _uiState.update { it.copy(messages = emptyList()) }
    }

    fun openAccessibilitySettings() {
        JarvisAccessibilityService.openAccessibilitySettings(appContext)
    }

    fun saveAndAutoConfigure(geminiKey: String, elevenKey: String) {
        val cleanGeminiKey = geminiKey.trim()
        val cleanElevenKey = elevenKey.trim()

        _uiState.update {
            it.copy(
                geminiKeyInput = cleanGeminiKey,
                elevenKeyInput = cleanElevenKey,
                isResolvingConfig = true,
                geminiStatusText = "Gemini API Key যাচাই করা হচ্ছে...",
                elevenStatusText = if (cleanElevenKey.isNotEmpty()) {
                    "ElevenLabs ভয়েস লোড হচ্ছে..."
                } else {
                    "Android ডিফল্ট TTS চালু আছে"
                }
            )
        }

        viewModelScope.launch {
            val geminiDeferred = async { modelResolver.resolveGeminiModel(cleanGeminiKey) }
            val elevenDeferred = if (cleanElevenKey.isNotEmpty()) {
                async { modelResolver.resolveElevenLabsConfig(cleanElevenKey) }
            } else {
                null
            }

            val geminiConfig = geminiDeferred.await()
            val elevenConfig = elevenDeferred?.await()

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
            }

            if (cleanElevenKey.isEmpty()) {
                preferences.saveElevenLabsConfig(
                    apiKey = "",
                    selectedModel = "eleven_multilingual_v2",
                    voiceId = _uiState.value.activeVoiceId,
                    voiceName = _uiState.value.activeVoiceName
                )
                speechOutputManager.updateConfig(
                    elevenKey = "",
                    voiceId = _uiState.value.activeVoiceId,
                    modelId = "eleven_multilingual_v2",
                    allowFallback = _uiState.value.useAndroidTtsFallback
                )
            } else if (elevenConfig != null && elevenConfig.isValid) {
                preferences.saveElevenLabsConfig(
                    apiKey = cleanElevenKey,
                    selectedModel = elevenConfig.selectedModel,
                    voiceId = elevenConfig.selectedVoiceId,
                    voiceName = elevenConfig.selectedVoiceName
                )
                speechOutputManager.updateConfig(
                    elevenKey = cleanElevenKey,
                    voiceId = elevenConfig.selectedVoiceId,
                    modelId = elevenConfig.selectedModel,
                    allowFallback = _uiState.value.useAndroidTtsFallback
                )
            }

            _uiState.update { state ->
                state.copy(
                    isResolvingConfig = false,
                    hasGeminiKeySaved = if (geminiConfig.isValid) true else state.hasGeminiKeySaved,
                    activeGeminiModel = if (geminiConfig.isValid) geminiConfig.selectedModel else state.activeGeminiModel,
                    availableGeminiModels = if (geminiConfig.isValid) geminiConfig.availableModels else state.availableGeminiModels,
                    geminiStatusText = if (geminiConfig.isValid) {
                        "কানেক্টেড! অটো-সিলেক্টেড মডেল: ${geminiConfig.selectedModel}"
                    } else {
                        geminiConfig.errorMessage ?: "Gemini কনফিগার করা যায়নি"
                    },
                    activeElevenModel = if (elevenConfig?.isValid == true) elevenConfig.selectedModel else state.activeElevenModel,
                    activeVoiceId = if (elevenConfig?.isValid == true) elevenConfig.selectedVoiceId else state.activeVoiceId,
                    activeVoiceName = if (elevenConfig?.isValid == true) elevenConfig.selectedVoiceName else state.activeVoiceName,
                    availableVoices = if (elevenConfig?.isValid == true) elevenConfig.availableVoices else emptyList(),
                    elevenStatusText = when {
                        cleanElevenKey.isEmpty() -> "ElevenLabs কী ফাঁকা — Android TTS ফলব্যাক ব্যবহার হবে"
                        elevenConfig?.isValid == true ->
                            "ভয়েস রেডি: ${elevenConfig.selectedVoiceName} (${elevenConfig.selectedModel})"
                        else -> elevenConfig?.errorMessage ?: "ElevenLabs ভয়েস লোড করা যায়নি"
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
        _uiState.update {
            it.copy(
                activeGeminiModel = model,
                geminiStatusText = "সিলেক্টেড মডেল: $model"
            )
        }
    }

    fun selectElevenVoice(voice: VoiceOption) {
        val state = _uiState.value
        preferences.saveElevenLabsConfig(
            apiKey = state.elevenKeyInput,
            selectedModel = state.activeElevenModel,
            voiceId = voice.id,
            voiceName = voice.name
        )
        speechOutputManager.updateConfig(
            elevenKey = state.elevenKeyInput,
            voiceId = voice.id,
            modelId = state.activeElevenModel,
            allowFallback = state.useAndroidTtsFallback
        )
        _uiState.update {
            it.copy(
                activeVoiceId = voice.id,
                activeVoiceName = voice.name,
                elevenStatusText = "ভয়েস রেডি: ${voice.name} (${state.activeElevenModel})"
            )
        }
    }

    fun setAndroidTtsFallback(enabled: Boolean) {
        preferences.saveTtsFallback(enabled)
        val state = _uiState.value
        speechOutputManager.updateConfig(
            elevenKey = state.elevenKeyInput,
            voiceId = state.activeVoiceId,
            modelId = state.activeElevenModel,
            allowFallback = enabled
        )
        _uiState.update { it.copy(useAndroidTtsFallback = enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceInputManager.destroy()
        speechOutputManager.release()
    }
}
