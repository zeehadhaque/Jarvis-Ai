package com.jarvis.assistant.data

import android.content.Context
import android.content.SharedPreferences

data class JarvisSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val availableModels: List<String> = emptyList(),
    val speechLanguageTag: String = DEFAULT_SPEECH_LANG,
    val useAndroidTtsFallback: Boolean = true,
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = DEFAULT_ELEVENLABS_VOICE_ID
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_SPEECH_LANG = "bn-BD"
        const val DEFAULT_ELEVENLABS_VOICE_ID = "M1KiKiMnzMhC9Ud1juCH"
    }
}

class JarvisPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): JarvisSettings {
        val rawModels = prefs.getString(KEY_AVAILABLE_MODELS, "").orEmpty()
        val models = rawModels.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        return JarvisSettings(
            geminiApiKey = prefs.getString(KEY_GEMINI_KEY, "").orEmpty(),
            geminiModel = prefs.getString(KEY_AUTO_MODEL, JarvisSettings.DEFAULT_GEMINI_MODEL)
                .orEmpty()
                .ifBlank { JarvisSettings.DEFAULT_GEMINI_MODEL },
            availableModels = models,
            speechLanguageTag = prefs.getString(
                KEY_SPEECH_LANG,
                JarvisSettings.DEFAULT_SPEECH_LANG
            ).orEmpty().ifBlank { JarvisSettings.DEFAULT_SPEECH_LANG },
            useAndroidTtsFallback = prefs.getBoolean(KEY_TTS_FALLBACK, true),
            elevenLabsApiKey = prefs.getString(KEY_ELEVEN_API_KEY, "").orEmpty(),
            elevenLabsVoiceId = prefs.getString(KEY_ELEVEN_VOICE_ID, JarvisSettings.DEFAULT_ELEVENLABS_VOICE_ID)
                .orEmpty()
                .ifBlank { JarvisSettings.DEFAULT_ELEVENLABS_VOICE_ID }
        )
    }

    fun saveGeminiConfig(apiKey: String, selectedModel: String, availableModels: List<String>) {
        prefs.edit()
            .putString(KEY_GEMINI_KEY, apiKey.trim())
            .putString(KEY_AUTO_MODEL, selectedModel.trim())
            .putString(KEY_AVAILABLE_MODELS, availableModels.joinToString(","))
            .apply()
    }

    fun saveElevenLabsConfig(apiKey: String, voiceId: String) {
        prefs.edit()
            .putString(KEY_ELEVEN_API_KEY, apiKey.trim())
            .putString(
                KEY_ELEVEN_VOICE_ID,
                voiceId.trim().ifBlank { JarvisSettings.DEFAULT_ELEVENLABS_VOICE_ID }
            )
            .apply()
    }

    fun saveSelectedGeminiModel(model: String) {
        prefs.edit().putString(KEY_AUTO_MODEL, model.trim()).apply()
    }

    fun saveSpeechLanguage(languageTag: String) {
        prefs.edit().putString(KEY_SPEECH_LANG, languageTag).apply()
    }

    fun saveTtsFallback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_FALLBACK, enabled).apply()
    }

    private companion object {
        const val PREFS_NAME = "jarvis_assistant_prefs"
        const val KEY_GEMINI_KEY = "GEMINI_KEY"
        const val KEY_AUTO_MODEL = "AUTO_MODEL"
        const val KEY_AVAILABLE_MODELS = "AVAILABLE_MODELS"
        const val KEY_SPEECH_LANG = "SPEECH_LANG"
        const val KEY_TTS_FALLBACK = "TTS_FALLBACK"
        const val KEY_ELEVEN_API_KEY = "ELEVEN_API_KEY"
        const val KEY_ELEVEN_VOICE_ID = "ELEVEN_VOICE_ID"
    }
}
