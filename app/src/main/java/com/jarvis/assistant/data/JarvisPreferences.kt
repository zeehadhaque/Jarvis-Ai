package com.jarvis.assistant.data

import android.content.Context
import android.content.SharedPreferences

data class JarvisSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val availableModels: List<String> = emptyList(),
    val elevenLabsApiKey: String = "",
    val elevenLabsModel: String = DEFAULT_ELEVEN_MODEL,
    val elevenLabsVoiceId: String = DEFAULT_ELEVEN_VOICE_ID,
    val elevenLabsVoiceName: String = DEFAULT_ELEVEN_VOICE_NAME,
    val speechLanguageTag: String = DEFAULT_SPEECH_LANG,
    val useAndroidTtsFallback: Boolean = true
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_ELEVEN_MODEL = "eleven_multilingual_v2"
        const val DEFAULT_ELEVEN_VOICE_ID = "pNInz6obpgDQGcFmaJgB"
        const val DEFAULT_ELEVEN_VOICE_NAME = "Adam"
        const val DEFAULT_SPEECH_LANG = "bn-BD"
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
            elevenLabsApiKey = prefs.getString(KEY_ELEVEN_KEY, "").orEmpty(),
            elevenLabsModel = prefs.getString(KEY_ELEVEN_MODEL, JarvisSettings.DEFAULT_ELEVEN_MODEL)
                .orEmpty()
                .ifBlank { JarvisSettings.DEFAULT_ELEVEN_MODEL },
            elevenLabsVoiceId = prefs.getString(
                KEY_ELEVEN_VOICE_ID,
                JarvisSettings.DEFAULT_ELEVEN_VOICE_ID
            ).orEmpty().ifBlank { JarvisSettings.DEFAULT_ELEVEN_VOICE_ID },
            elevenLabsVoiceName = prefs.getString(
                KEY_ELEVEN_VOICE_NAME,
                JarvisSettings.DEFAULT_ELEVEN_VOICE_NAME
            ).orEmpty().ifBlank { JarvisSettings.DEFAULT_ELEVEN_VOICE_NAME },
            speechLanguageTag = prefs.getString(
                KEY_SPEECH_LANG,
                JarvisSettings.DEFAULT_SPEECH_LANG
            ).orEmpty().ifBlank { JarvisSettings.DEFAULT_SPEECH_LANG },
            useAndroidTtsFallback = prefs.getBoolean(KEY_TTS_FALLBACK, true)
        )
    }

    fun saveGeminiConfig(apiKey: String, selectedModel: String, availableModels: List<String>) {
        prefs.edit()
            .putString(KEY_GEMINI_KEY, apiKey.trim())
            .putString(KEY_AUTO_MODEL, selectedModel.trim())
            .putString(KEY_AVAILABLE_MODELS, availableModels.joinToString(","))
            .apply()
    }

    fun saveSelectedGeminiModel(model: String) {
        prefs.edit().putString(KEY_AUTO_MODEL, model.trim()).apply()
    }

    fun saveElevenLabsConfig(
        apiKey: String,
        selectedModel: String,
        voiceId: String,
        voiceName: String
    ) {
        prefs.edit()
            .putString(KEY_ELEVEN_KEY, apiKey.trim())
            .putString(KEY_ELEVEN_MODEL, selectedModel.trim())
            .putString(KEY_ELEVEN_VOICE_ID, voiceId.trim())
            .putString(KEY_ELEVEN_VOICE_NAME, voiceName.trim())
            .apply()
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
        const val KEY_ELEVEN_KEY = "ELEVEN_KEY"
        const val KEY_ELEVEN_MODEL = "ELEVEN_MODEL"
        const val KEY_ELEVEN_VOICE_ID = "ELEVEN_VOICE_ID"
        const val KEY_ELEVEN_VOICE_NAME = "ELEVEN_VOICE_NAME"
        const val KEY_SPEECH_LANG = "SPEECH_LANG"
        const val KEY_TTS_FALLBACK = "TTS_FALLBACK"
    }
}
