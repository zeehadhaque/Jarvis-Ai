package com.jarvis.assistant.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale

class ElevenLabsTTS(context: Context) : TextToSpeech.OnInitListener {
    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingText: String? = null

    init {
        try {
            tts = TextToSpeech(appContext, this)
        } catch (_: Exception) {
            isReady = false
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("bn", "BD")
            tts?.setSpeechRate(1.05f)
            tts?.setPitch(1.0f)
            isReady = true
            pendingText?.let { text ->
                pendingText = null
                speak(text)
            }
        } else {
            isReady = false
        }
    }

    private fun resolveLocale(text: String): Locale {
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

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            onDone?.invoke()
            return
        }
        mainHandler.post {
            if (!isReady || tts == null) {
                pendingText = clean
                return@post
            }
            tts?.language = resolveLocale(clean)
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "jarvis_eleven_compat_tts")
            onDone?.invoke()
        }
    }

    fun stop() {
        mainHandler.post {
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
            pendingText = null
        }
    }

    fun release() {
        mainHandler.post {
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Exception) {
            }
            tts = null
            isReady = false
            pendingText = null
        }
    }
}
