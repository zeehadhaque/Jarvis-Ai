package com.jarvis.assistant.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.jarvis.assistant.data.JarvisSettings
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class SpeechOutputManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var elevenApiKey: String = ""

    @Volatile
    private var banglaVoiceId: String = JarvisSettings.DEFAULT_BANGLA_VOICE_ID

    @Volatile
    private var hindiVoiceId: String = JarvisSettings.DEFAULT_HINDI_VOICE_ID

    @Volatile
    private var urduVoiceId: String = JarvisSettings.DEFAULT_URDU_VOICE_ID

    @Volatile
    private var englishVoiceId: String = JarvisSettings.DEFAULT_ENGLISH_VOICE_ID

    @Volatile
    private var allowFallback: Boolean = true

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var exoPlayer: ExoPlayer? = null
    private var speakJob: Job? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        initTts()
        initPlayer()
    }

    private fun initTts() {
        tts = TextToSpeech(appContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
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
                })
            }
        }
    }

    private fun initPlayer() {
        mainHandler.post {
            exoPlayer = ExoPlayer.Builder(appContext).build().apply {
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                            _isSpeaking.value = false
                        }
                    }

                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    fun updateConfig(
        apiKey: String = elevenApiKey,
        banglaVoice: String = banglaVoiceId,
        hindiVoice: String = hindiVoiceId,
        urduVoice: String = urduVoiceId,
        englishVoice: String = englishVoiceId,
        newAllowFallback: Boolean = allowFallback
    ) {
        elevenApiKey = apiKey.trim()
        banglaVoiceId = banglaVoice.trim().ifBlank { JarvisSettings.DEFAULT_BANGLA_VOICE_ID }
        hindiVoiceId = hindiVoice.trim().ifBlank { JarvisSettings.DEFAULT_HINDI_VOICE_ID }
        urduVoiceId = urduVoice.trim().ifBlank { JarvisSettings.DEFAULT_URDU_VOICE_ID }
        englishVoiceId = englishVoice.trim().ifBlank { JarvisSettings.DEFAULT_ENGLISH_VOICE_ID }
        allowFallback = newAllowFallback
    }

    private fun resolveVoiceForText(text: String): String {
        return when {
            text.any { it.code in 0x0980..0x09FF } -> banglaVoiceId
            text.any { it.code in 0x0900..0x097F } -> hindiVoiceId
            text.any { it.code in 0x0600..0x06FF } -> urduVoiceId
            else -> englishVoiceId
        }
    }

    fun speak(text: String) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        speakJob?.cancel()
        speakJob = scope.launch {
            if (elevenApiKey.isNotBlank()) {
                val chosenVoice = resolveVoiceForText(cleanText)
                val audioFile = synthesizeElevenLabs(cleanText, chosenVoice, elevenApiKey)
                if (audioFile != null && audioFile.exists()) {
                    playAudioFile(audioFile)
                    return@launch
                }
            }
            if (allowFallback) {
                speakWithAndroidTts(cleanText)
            }
        }
    }

    private suspend fun synthesizeElevenLabs(
        text: String,
        targetVoice: String,
        apiKey: String
    ): File? = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.elevenlabs.io/v1/text-to-speech/$targetVoice"
            val payload = JSONObject().apply {
                put("text", text)
                put("model_id", "eleven_multilingual_v2")
                put(
                    "voice_settings",
                    JSONObject().apply {
                        put("stability", 0.45)
                        put("similarity_boost", 0.80)
                    }
                )
            }.toString().toByteArray(Charsets.UTF_8)

            val request = Request.Builder()
                .url(url)
                .header("xi-api-key", apiKey)
                .header("Accept", "audio/mpeg")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bytes = response.body?.bytes() ?: return@withContext null
                if (bytes.size < 256) return@withContext null

                val outFile = File(appContext.cacheDir, "jarvis_eleven_${UUID.randomUUID()}.mp3")
                FileOutputStream(outFile).use { it.write(bytes) }
                outFile
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun playAudioFile(file: File) {
        mainHandler.post {
            try {
                _isSpeaking.value = true
                exoPlayer?.apply {
                    stop()
                    clearMediaItems()
                    setMediaItem(MediaItem.fromUri(file.toURI().toString()))
                    prepare()
                    play()
                }
            } catch (_: Exception) {
                _isSpeaking.value = false
            }
        }
    }

    private fun speakWithAndroidTts(text: String) {
        if (text.isBlank()) return
        mainHandler.post {
            if (!ttsReady || tts == null) {
                _isSpeaking.value = false
                return@post
            }
            val locale = when {
                text.any { it.code in 0x0980..0x09FF } -> Locale("bn", "BD")
                text.any { it.code in 0x0900..0x097F } -> Locale("hi", "IN")
                text.any { it.code in 0x0600..0x06FF } -> Locale("ur", "PK")
                else -> Locale.US
            }
            tts?.language = locale
            _isSpeaking.value = true
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_tts_${System.currentTimeMillis()}")
        }
    }

    fun stop() {
        speakJob?.cancel()
        mainHandler.post {
            try {
                exoPlayer?.stop()
                tts?.stop()
            } catch (_: Exception) {
            } finally {
                _isSpeaking.value = false
            }
        }
    }

    fun release() {
        stop()
        scope.cancel()
        mainHandler.post {
            exoPlayer?.release()
            exoPlayer = null
            tts?.shutdown()
            tts = null
        }
    }
}
