package com.jarvis.assistant.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

class GeminiVoiceEngine(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)
    private var isReady = false
    private var pendingText: String? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("bn", "BD")
            tts?.setSpeechRate(1.05f)
            tts?.setPitch(1.0f)
            isReady = true
            pendingText?.let {
                speak(it)
                pendingText = null
            }
        } else {
            Log.e("GeminiVoiceEngine", "TTS init failed: $status")
        }
    }

    private fun detectLocale(text: String): Locale {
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

    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (!isReady || tts == null) {
            pendingText = clean
            return
        }
        tts?.language = detectLocale(clean)
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "jarvis_gemini_tts")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
