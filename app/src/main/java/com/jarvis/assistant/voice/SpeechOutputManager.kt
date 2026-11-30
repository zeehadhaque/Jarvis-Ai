package com.jarvis.assistant.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class SpeechOutputManager(
    context: Context,
    initialElevenKey: String = "",
    initialVoiceId: String = "pNInz6obpgDQGcFmaJgB",
    initialModelId: String = "eleven_multilingual_v2"
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val elevenLabsTTS = ElevenLabsTTS(
        context = appContext,
        initialApiKey = initialElevenKey,
        initialVoiceId = initialVoiceId,
        initialModelId = initialModelId
    )

    private var androidTts: TextToSpeech? = null
    @Volatile
    private var isAndroidTtsReady = false

    @Volatile
    private var useAndroidFallback = true

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        initAndroidTts()
    }

    private fun initAndroidTts() {
        androidTts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isAndroidTtsReady = true
                androidTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in API 21")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    fun updateConfig(
        elevenKey: String,
        voiceId: String,
        modelId: String,
        allowFallback: Boolean
    ) {
        elevenLabsTTS.updateConfig(elevenKey, voiceId, modelId)
        useAndroidFallback = allowFallback
    }

    suspend fun speak(text: String): String? {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return null

        stop()

        if (elevenLabsTTS.hasCredentials()) {
            val result = elevenLabsTTS.speak(cleanText) { speaking ->
                _isSpeaking.value = speaking
            }
            if (result.isSuccess) {
                return null
            }
            if (!useAndroidFallback) {
                return "ElevenLabs অডিও প্লে করা যায়নি: ${result.exceptionOrNull()?.localizedMessage ?: ""}"
            }
        }

        if (useAndroidFallback) {
            speakWithAndroidTts(cleanText)
        }
        return null
    }

    private fun speakWithAndroidTts(text: String) {
        mainHandler.post {
            val tts = androidTts
            if (tts == null || !isAndroidTtsReady) {
                _isSpeaking.value = false
                return@post
            }

            val preferredLocale = detectLocaleForText(text)
            val availability = tts.isLanguageAvailable(preferredLocale)
            when {
                availability >= TextToSpeech.LANG_AVAILABLE -> tts.language = preferredLocale
                preferredLocale.language == "bn" -> {
                    val indiaBangla = Locale("bn", "IN")
                    if (tts.isLanguageAvailable(indiaBangla) >= TextToSpeech.LANG_AVAILABLE) {
                        tts.language = indiaBangla
                    } else {
                        tts.language = Locale.US
                    }
                }
                else -> tts.language = Locale.US
            }

            _isSpeaking.value = true
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        }
    }

    fun stop() {
        elevenLabsTTS.stop()
        mainHandler.post {
            try {
                androidTts?.stop()
            } catch (_: Exception) {
            }
            _isSpeaking.value = false
        }
    }

    fun release() {
        elevenLabsTTS.release()
        mainHandler.post {
            try {
                androidTts?.stop()
                androidTts?.shutdown()
            } catch (_: Exception) {
            } finally {
                androidTts = null
                isAndroidTtsReady = false
                _isSpeaking.value = false
            }
        }
    }

    companion object {
        internal fun detectLocaleForText(text: String): Locale {
            var hasBengali = false
            var hasDevanagari = false
            for (ch in text) {
                if (ch in '\u0980'..'\u09FF') {
                    hasBengali = true
                    break
                }
                if (ch in '\u0900'..'\u097F') {
                    hasDevanagari = true
                    break
                }
            }
            return when {
                hasBengali -> Locale("bn", "BD")
                hasDevanagari -> Locale("hi", "IN")
                else -> Locale.US
            }
        }
    }
}
