package com.jarvis.assistant.voice

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SpeechOutputManager(context: Context) {
    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    @Volatile
    private var isAndroidTtsReady = false
    private var pendingText: String? = null
    private var androidTts: TextToSpeech? = null

    init {
        initAndroidTts()
    }

    private fun initAndroidTts() {
        try {
            androidTts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    androidTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _isSpeaking.value = false
                        }
                    })
                    selectLocaleForText(pendingText ?: "")
                    androidTts?.setSpeechRate(1.05f)
                    androidTts?.setPitch(1.0f)
                    isAndroidTtsReady = true
                    pendingText?.let { queued ->
                        pendingText = null
                        speakNow(queued)
                    }
                } else {
                    Log.e(TAG, "Android TTS init failed with status: $status")
                    isAndroidTtsReady = false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Android TTS", e)
            isAndroidTtsReady = false
        }
    }

    fun updateConfig(
        voiceId: String = "",
        allowFallback: Boolean = true
    ) {
        // Multilingual Android TTS handles bn-BD, hi-IN, ur-PK, and en-US automatically
    }

    private fun detectLocaleForText(text: String): Locale {
        val lower = text.lowercase()
        val hasBangla = text.any { it.code in 0x0980..0x09FF }
        val hasDevanagari = text.any { it.code in 0x0900..0x097F }
        val hasArabicUrdu = text.any { it.code in 0x0600..0x06FF } ||
            listOf(" ہے", " میں", " کیا", " آپ", " کا", " کی", " کے", " سلام", " گانا", " بھیجو").any { lower.contains(it) }
        return when {
            hasBangla -> Locale("bn", "BD")
            hasArabicUrdu -> Locale("ur", "PK")
            hasDevanagari -> Locale("hi", "IN")
            else -> Locale.US
        }
    }

    private fun isLanguageAvailable(locale: Locale): Boolean {
        val status = androidTts?.isLanguageAvailable(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
        return status != TextToSpeech.LANG_MISSING_DATA && status != TextToSpeech.LANG_NOT_SUPPORTED
    }

    private fun selectLocaleForText(text: String) {
        val tts = androidTts ?: return
        val preferred = detectLocaleForText(text)
        when {
            isLanguageAvailable(preferred) -> tts.language = preferred
            preferred.language == "bn" && isLanguageAvailable(Locale("bn", "IN")) -> tts.language = Locale("bn", "IN")
            preferred.language == "ur" && isLanguageAvailable(Locale("hi", "IN")) -> tts.language = Locale("hi", "IN")
            isLanguageAvailable(Locale.US) -> tts.language = Locale.US
            else -> tts.language = Locale.getDefault()
        }
    }

    fun speak(text: String) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        mainHandler.post {
            if (!isAndroidTtsReady || androidTts == null) {
                pendingText = cleanText
                _isSpeaking.value = true
                return@post
            }
            speakNow(cleanText)
        }
    }

    private fun speakNow(cleanText: String) {
        val tts = androidTts ?: return
        selectLocaleForText(cleanText)
        _isSpeaking.value = true
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "jarvis_speech_utterance")
        }
        val result = tts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, "jarvis_speech_utterance")
        if (result == TextToSpeech.ERROR) {
            _isSpeaking.value = false
        }
    }

    fun stop() {
        mainHandler.post {
            try {
                androidTts?.stop()
            } catch (_: Exception) {
            }
            pendingText = null
            _isSpeaking.value = false
        }
    }

    fun shutdown() {
        mainHandler.post {
            try {
                androidTts?.stop()
                androidTts?.shutdown()
            } catch (_: Exception) {
            }
            androidTts = null
            pendingText = null
            isAndroidTtsReady = false
            _isSpeaking.value = false
        }
    }

    fun release() {
        shutdown()
    }

    companion object {
        private const val TAG = "SpeechOutputManager"
    }
}
