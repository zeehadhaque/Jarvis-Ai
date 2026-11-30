package com.jarvis.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SpeechLanguage(val tag: String, val label: String) {
    BANGLA_BD("bn-BD", "বাংলা (BD)"),
    BANGLA_IN("bn-IN", "বাংলা (IN)"),
    HINDI("hi-IN", "हिन्दी"),
    ENGLISH("en-US", "English");

    companion object {
        fun fromTag(tag: String): SpeechLanguage =
            entries.firstOrNull { it.tag == tag } ?: BANGLA_BD
    }
}

data class VoiceInputState(
    val isAvailable: Boolean = true,
    val isListening: Boolean = false,
    val partialText: String = "",
    val rmsNormalized: Float = 0f,
    val errorMessage: String? = null
)

class VoiceInputManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var hasDeliveredResult = false

    private val _state = MutableStateFlow(
        VoiceInputState(isAvailable = SpeechRecognizer.isRecognitionAvailable(appContext))
    )
    val state: StateFlow<VoiceInputState> = _state.asStateFlow()

    fun refreshAvailability() {
        val available = SpeechRecognizer.isRecognitionAvailable(appContext)
        _state.update { it.copy(isAvailable = available) }
    }

    fun buildSpeechDialogIntent(languageTag: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "JARVIS শুনছে... কথা বলুন")
        }
    }

    fun reportFallbackUnavailable() {
        _state.update {
            it.copy(
                isListening = false,
                rmsNormalized = 0f,
                errorMessage = "ফোনে Google Voice Search বন্ধ আছে; Settings > Apps > Google চালু করুন।"
            )
        }
    }

    fun startListening(
        languageTag: String,
        onFallbackToSystemDialog: () -> Unit = {},
        onFinalResult: (String) -> Unit
    ) {
        mainHandler.post {
            val available = SpeechRecognizer.isRecognitionAvailable(appContext)
            if (!available) {
                _state.update { it.copy(isListening = false, errorMessage = null) }
                onFallbackToSystemDialog()
                return@post
            }

            destroyRecognizerInternal()
            hasDeliveredResult = false

            val recognizer = try {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            } catch (_: Exception) {
                onFallbackToSystemDialog()
                return@post
            }
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.update {
                        it.copy(
                            isAvailable = true,
                            isListening = true,
                            partialText = "",
                            rmsNormalized = 0f,
                            errorMessage = null
                        )
                    }
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _state.update { it.copy(rmsNormalized = normalized) }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _state.update { it.copy(isListening = false, rmsNormalized = 0f) }
                }

                override fun onError(error: Int) {
                    if (hasDeliveredResult) return
                    // Code 5 (CLIENT), 9 (INSUFFICIENT_PERMISSIONS), 10 (TOO_MANY_REQUESTS),
                    // 11 (SERVER_DISCONNECTED), 12/13 (LANGUAGE_NOT_SUPPORTED/UNAVAILABLE):
                    // automatically fall back to native Android speech dialog
                    if (error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                        error == 10 ||
                        error == 11 ||
                        error == 12 ||
                        error == 13
                    ) {
                        _state.update {
                            it.copy(
                                isListening = false,
                                rmsNormalized = 0f,
                                errorMessage = null
                            )
                        }
                        onFallbackToSystemDialog()
                        return
                    }

                    val message = mapSpeechError(error)
                    _state.update {
                        it.copy(
                            isListening = false,
                            rmsNormalized = 0f,
                            errorMessage = message
                        )
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val bestMatch = matches?.firstOrNull()?.trim().orEmpty()
                    _state.update {
                        it.copy(
                            isListening = false,
                            partialText = "",
                            rmsNormalized = 0f,
                            errorMessage = if (bestMatch.isEmpty()) "কোনো কথা শনাক্ত করা যায়নি।" else null
                        )
                    }
                    if (bestMatch.isNotEmpty() && !hasDeliveredResult) {
                        hasDeliveredResult = true
                        onFinalResult(bestMatch)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches =
                        partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotEmpty()) {
                        _state.update { it.copy(partialText = partial) }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            _state.update {
                it.copy(
                    isAvailable = true,
                    isListening = true,
                    partialText = "",
                    errorMessage = null
                )
            }
            recognizer.startListening(intent)
        }
    }

    fun stopListening() {
        mainHandler.post {
            speechRecognizer?.stopListening()
            _state.update { it.copy(isListening = false, rmsNormalized = 0f) }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun destroy() {
        mainHandler.post {
            destroyRecognizerInternal()
        }
    }

    private fun destroyRecognizerInternal() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    private fun mapSpeechError(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "অডিও রেকর্ড করতে সমস্যা হয়েছে।"
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ভয়েস রিকগনিশনের জন্য ইন্টারনেট কানেকশন প্রয়োজন।"
        SpeechRecognizer.ERROR_NO_MATCH -> "কথা স্পষ্ট বোঝা যায়নি, আবার চেষ্টা করুন।"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "স্পিচ সার্ভিস ব্যস্ত আছে, এক মুহূর্ত পরে চেষ্টা করুন।"
        SpeechRecognizer.ERROR_SERVER -> "Google Speech সার্ভারে সাময়িক সমস্যা হয়েছে।"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা শোনা যায়নি।"
        else -> "ভয়েস ইনপুট এরর (Code: $error)।"
    }
}
