package com.jarvis.assistant.ui

import com.jarvis.assistant.ai.AutoModelResolver
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.data.JarvisSettings
import com.jarvis.assistant.voice.SpeechLanguage

data class ChatMessage(
    val isUser: Boolean,
    val text: String,
    val actionType: String? = null,
    val actionStatus: String? = null,
    val actionSuccess: Boolean? = null,
    val requiresAccessibility: Boolean = false,
    val usedModel: String? = null
)

data class JarvisUiState(
    val selectedLanguage: SpeechLanguage = SpeechLanguage.BANGLA_BD,
    val messages: List<ChatMessage> = emptyList(),
    val isProcessingCommand: Boolean = false,
    val hasMicPermission: Boolean = false,
    val hasCallPermission: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val geminiKeyInput: String = "",
    val hasGeminiKeySaved: Boolean = false,
    val activeGeminiModel: String = JarvisSettings.DEFAULT_GEMINI_MODEL,
    val availableGeminiModels: List<String> = AutoModelResolver.DEFAULT_FALLBACK_MODELS,
    val isResolvingConfig: Boolean = false,
    val geminiStatusText: String = "",
    val elevenLabsApiKey: String = "",
    val banglaVoiceId: String = JarvisSettings.DEFAULT_BANGLA_VOICE_ID,
    val hindiVoiceId: String = JarvisSettings.DEFAULT_HINDI_VOICE_ID,
    val urduVoiceId: String = JarvisSettings.DEFAULT_URDU_VOICE_ID,
    val englishVoiceId: String = JarvisSettings.DEFAULT_ENGLISH_VOICE_ID,
    val activeVoiceId: String = JarvisSettings.DEFAULT_BANGLA_VOICE_ID,
    val activeVoiceName: String = "Multilingual ElevenLabs",
    val useAndroidTtsFallback: Boolean = true
)
