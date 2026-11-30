package com.jarvis.assistant.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class ElevenLabsTTS(
    context: Context,
    initialApiKey: String = "",
    initialVoiceId: String = "pNInz6obpgDQGcFmaJgB",
    initialModelId: String = "eleven_multilingual_v2",
    private val client: OkHttpClient = defaultClient()
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var apiKey: String = initialApiKey.trim()

    @Volatile
    private var voiceId: String = initialVoiceId.trim()

    @Volatile
    private var modelId: String = initialModelId.trim().ifBlank { "eleven_multilingual_v2" }

    private var player: ExoPlayer? = null
    private var fileSlot = 0

    fun updateConfig(apiKey: String, voiceId: String, modelId: String = "eleven_multilingual_v2") {
        this.apiKey = apiKey.trim()
        if (voiceId.isNotBlank()) {
            this.voiceId = voiceId.trim()
        }
        if (modelId.isNotBlank()) {
            this.modelId = modelId.trim()
        }
    }

    fun hasCredentials(): Boolean = apiKey.isNotBlank() && voiceId.isNotBlank()

    suspend fun speak(
        text: String,
        onSpeakingStateChanged: (Boolean) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val currentKey = apiKey
        val currentVoice = voiceId
        val currentModel = modelId

        if (currentKey.isBlank() || currentVoice.isBlank()) {
            return@withContext Result.failure(IllegalStateException("ElevenLabs API key missing"))
        }

        val payload = JSONObject().apply {
            put("text", text)
            put("model_id", currentModel)
            put(
                "voice_settings",
                JSONObject().apply {
                    put("stability", 0.5)
                    put("similarity_boost", 0.8)
                }
            )
        }

        val request = Request.Builder()
            .url("https://api.elevenlabs.io/v1/text-to-speech/$currentVoice")
            .addHeader("xi-api-key", currentKey)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "audio/mpeg")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    return@withContext Result.failure(
                        IOException("ElevenLabs error ${response.code}: $err")
                    )
                }

                val audioBytes = response.body?.bytes()
                if (audioBytes == null || audioBytes.isEmpty()) {
                    return@withContext Result.failure(IOException("Empty audio response"))
                }

                // Alternate temp filenames so writing never collides with a stopping ExoPlayer instance.
                fileSlot = (fileSlot + 1) % 2
                val tempFile = File(appContext.cacheDir, "jarvis_voice_$fileSlot.mp3")
                tempFile.writeBytes(audioBytes)

                withContext(Dispatchers.Main) {
                    playAudioFile(tempFile, onSpeakingStateChanged)
                }
                Result.success(Unit)
            }
        } catch (e: IOException) {
            Result.failure(e)
        }
    }

    private fun playAudioFile(file: File, onSpeakingStateChanged: (Boolean) -> Unit) {
        releasePlayerInternal()
        onSpeakingStateChanged(true)

        val newPlayer = ExoPlayer.Builder(appContext).build().apply {
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                        onSpeakingStateChanged(false)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    onSpeakingStateChanged(false)
                }
            })
            setMediaItem(MediaItem.fromUri(file.toURI().toString()))
            prepare()
            play()
        }
        player = newPlayer
    }

    fun stop() {
        mainHandler.post {
            releasePlayerInternal()
        }
    }

    fun release() {
        stop()
    }

    private fun releasePlayerInternal() {
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {
        } finally {
            player = null
        }
    }

    private companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
