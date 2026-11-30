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
    val banglaVoiceId: String = DEFAULT_BANGLA_VOICE_ID,
    val hindiVoiceId: String = DEFAULT_HINDI_VOICE_ID,
    val urduVoiceId: String = DEFAULT_URDU_VOICE_ID,
    val englishVoiceId: String = DEFAULT_ENGLISH_VOICE_ID
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_SPEECH_LANG = "bn-BD"
        const val DEFAULT_BANGLA_VOICE_ID = "M1KiKiMnzMhC9Ud1juCH"
        const val DEFAULT_HINDI_VOICE_ID = "PGnJCOJM679NpBwi71JI"
        const val DEFAULT_URDU_VOICE_ID = "EOVWRw7W6a4APRVJCVFC"
        const val DEFAULT_ENGLISH_VOICE_ID = "Hsmirri4X6khvaZNtgT5"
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
            banglaVoiceId = prefs.getString(KEY_VOICE_BN, JarvisSettings.DEFAULT_BANGLA_VOICE_ID)
                .orEmpty().ifBlank { JarvisSettings.DEFAULT_BANGLA_VOICE_ID },
            hindiVoiceId = prefs.getString(KEY_VOICE_HI, JarvisSettings.DEFAULT_HINDI_VOICE_ID)
                .orEmpty().ifBlank { JarvisSettings.DEFAULT_HINDI_VOICE_ID },
            urduVoiceId = prefs.getString(KEY_VOICE_UR, JarvisSettings.DEFAULT_URDU_VOICE_ID)
                .orEmpty().ifBlank { JarvisSettings.DEFAULT_URDU_VOICE_ID },
            englishVoiceId = prefs.getString(KEY_VOICE_EN, JarvisSettings.DEFAULT_ENGLISH_VOICE_ID)
                .orEmpty().ifBlank { JarvisSettings.DEFAULT_ENGLISH_VOICE_ID }
        )
    }

    fun saveGeminiConfig(apiKey: String, selectedModel: String, availableModels: List<String>) {
        prefs.edit()
            .putString(KEY_GEMINI_KEY, apiKey.trim())
            .putString(KEY_AUTO_MODEL, selectedModel.trim())
            .putString(KEY_AVAILABLE_MODELS, availableModels.joinToString(","))
            .apply()
    }

    fun saveElevenLabsConfig(
        apiKey: String,
        banglaVoiceId: String,
        hindiVoiceId: String,
        urduVoiceId: String,
        englishVoiceId: String
    ) {
        prefs.edit()
            .putString(KEY_ELEVEN_API_KEY, apiKey.trim())
            .putString(KEY_VOICE_BN, banglaVoiceId.trim().ifBlank { JarvisSettings.DEFAULT_BANGLA_VOICE_ID })
            .putString(KEY_VOICE_HI, hindiVoiceId.trim().ifBlank { JarvisSettings.DEFAULT_HINDI_VOICE_ID })
            .putString(KEY_VOICE_UR, urduVoiceId.trim().ifBlank { JarvisSettings.DEFAULT_URDU_VOICE_ID })
            .putString(KEY_VOICE_EN, englishVoiceId.trim().ifBlank { JarvisSettings.DEFAULT_ENGLISH_VOICE_ID })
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
        const val KEY_VOICE_BN = "ELEVEN_VOICE_BN"
        const val KEY_VOICE_HI = "ELEVEN_VOICE_HI"
        const val KEY_VOICE_UR = "ELEVEN_VOICE_UR"
        const val KEY_VOICE_EN = "ELEVEN_VOICE_EN"
    }
}
