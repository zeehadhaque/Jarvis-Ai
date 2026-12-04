package com.jarvis.assistant.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import com.jarvis.assistant.MainActivity
import com.jarvis.assistant.ai.JarvisBrain
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.ui.ChatMessage
import com.jarvis.assistant.voice.SpeechOutputManager
import com.jarvis.assistant.voice.VoiceInputState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class JarvisLiveService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var preferences: JarvisPreferences
    private lateinit var jarvisBrain: JarvisBrain
    private lateinit var speechOutputManager: SpeechOutputManager

    private var speechRecognizer: SpeechRecognizer? = null
    private var isRestartScheduled = false

    override fun onCreate() {
        super.onCreate()
        instance = this
        preferences = JarvisPreferences(this)
        val settings = preferences.loadSettings()

        jarvisBrain = JarvisBrain(
            initialApiKey = settings.geminiApiKey,
            initialModel = settings.geminiModel,
            initialFallbackModels = settings.availableModels
        )
        speechOutputManager = SpeechOutputManager(this)

        serviceScope.launch {
            speechOutputManager.isSpeaking.collectLatest { speaking ->
                _isSpeaking.value = speaking
                if (!speaking && _isAlwaysOnActive.value && !_isProcessing.value) {
                    scheduleNextListen(450L)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAlwaysOnMode()
                return START_NOT_STICKY
            }
            ACTION_RELOAD_CONFIG -> {
                val s = preferences.loadSettings()
                jarvisBrain.updateConfig(s.geminiApiKey, s.geminiModel, s.availableModels)
                return START_STICKY
            }
            ACTION_TEXT_COMMAND -> {
                val cmd = intent.getStringExtra(EXTRA_COMMAND_TEXT).orEmpty()
                if (cmd.isNotBlank()) {
                    handleCommand(cmd, resumeListeningAfter = _isAlwaysOnActive.value)
                }
                return START_STICKY
            }
        }

        createNotificationChannel()
        val notification = buildNotification("JARVIS Always-On সক্রিয় আছে — সরাসরি কথা বলুন")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        _isAlwaysOnActive.value = true
        val s = preferences.loadSettings()
        jarvisBrain.updateConfig(s.geminiApiKey, s.geminiModel, s.availableModels)
        startInlineRecognizer()
        return START_STICKY
    }

    fun stopAlwaysOnMode() {
        _isAlwaysOnActive.value = false
        isRestartScheduled = false
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        speechOutputManager.stop()
        _voiceState.update { it.copy(isListening = false, partialText = "", rmsNormalized = 0f, errorMessage = null) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun scheduleNextListen(delayMs: Long) {
        if (!_isAlwaysOnActive.value || isRestartScheduled) return
        isRestartScheduled = true
        mainHandler.postDelayed({
            isRestartScheduled = false
            if (_isAlwaysOnActive.value && !_isSpeaking.value && !_isProcessing.value) {
                startInlineRecognizer()
            }
        }, delayMs)
    }

    private fun startInlineRecognizer() {
        if (!_isAlwaysOnActive.value || _isSpeaking.value || _isProcessing.value) return
        destroyRecognizer()

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            _voiceState.update {
                it.copy(
                    isAvailable = false,
                    isListening = false,
                    errorMessage = "ডিভাইসে Speech Recognition সার্ভিস চালু নেই।"
                )
            }
            return
        }

        val recognizer = try {
            SpeechRecognizer.createSpeechRecognizer(this)
        } catch (_: Exception) {
            scheduleNextListen(1200L)
            return
        }
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _voiceState.update {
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
                _voiceState.update { it.copy(rmsNormalized = normalized) }
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _voiceState.update { it.copy(isListening = false, rmsNormalized = 0f) }
            }

            override fun onError(error: Int) {
                _voiceState.update { it.copy(isListening = false, rmsNormalized = 0f) }
                if (!_isAlwaysOnActive.value) return

                // Silently keep continuous listening loop alive without showing popup dialogs!
                val retryDelay = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 250L
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    10 -> 900L
                    else -> 1200L
                }
                scheduleNextListen(retryDelay)
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()

                _voiceState.update {
                    it.copy(isListening = false, partialText = "", rmsNormalized = 0f, errorMessage = null)
                }

                if (spoken.isNotBlank()) {
                    if (!com.jarvis.assistant.secretary.SecretaryCoordinator.submitClarification(spoken)) { handleCommand(spoken, resumeListeningAfter = true) }
                } else if (_isAlwaysOnActive.value) {
                    scheduleNextListen(250L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _voiceState.update { it.copy(partialText = partial) }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val langTag = preferences.loadSettings().speechLanguageTag
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        try {
            _voiceState.update { it.copy(isListening = true, partialText = "", errorMessage = null) }
            recognizer.startListening(intent)
        } catch (_: Exception) {
            scheduleNextListen(1000L)
        }
    }

    private fun handleCommand(prompt: String, resumeListeningAfter: Boolean) {
        if (_isProcessing.value) return
        destroyRecognizer()
        _isProcessing.value = true
        _messages.update { it + ChatMessage(isUser = true, text = prompt) }

        serviceScope.launch {
            val brainResult = jarvisBrain.processCommand(prompt)
            val actionJson = brainResult.actionJson

            if (actionJson != null) {
                PhoneActionExecutor.execute(applicationContext, actionJson) { actionResult ->
                    _messages.update {
                        it + ChatMessage(
                            isUser = false,
                            text = brainResult.replyText,
                            actionType = actionResult.actionType,
                            actionStatus = actionResult.message,
                            actionSuccess = actionResult.success,
                            requiresAccessibility = actionResult.requiresAccessibility,
                            usedModel = brainResult.usedModel
                        )
                    }
                    _isProcessing.value = false
                }
            } else {
                _messages.update {
                    it + ChatMessage(
                        isUser = false,
                        text = brainResult.replyText,
                        usedModel = brainResult.usedModel
                    )
                }
                _isProcessing.value = false
            }

            speechOutputManager.speak(brainResult.replyText)
            delay(600L)
            if (resumeListeningAfter && _isAlwaysOnActive.value && !_isSpeaking.value) {
                scheduleNextListen(400L)
            }
        }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "JARVIS Always-On Voice Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, JarvisLiveService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("J.A.R.V.I.S. Active")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_media_pause, "Stop JARVIS", stopIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        instance = null
        _isAlwaysOnActive.value = false
        destroyRecognizer()
        speechOutputManager.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.jarvis.assistant.ACTION_START_LIVE"
        const val ACTION_STOP = "com.jarvis.assistant.ACTION_STOP_LIVE"
        const val ACTION_RELOAD_CONFIG = "com.jarvis.assistant.ACTION_RELOAD_CONFIG"
        const val ACTION_TEXT_COMMAND = "com.jarvis.assistant.ACTION_TEXT_COMMAND"
        const val EXTRA_COMMAND_TEXT = "extra_command_text"

        private const val CHANNEL_ID = "jarvis_always_on_channel"
        private const val NOTIFICATION_ID = 7007

        @Volatile
        var instance: JarvisLiveService? = null
            private set

        private val _isAlwaysOnActive = MutableStateFlow(false)
        val isAlwaysOnActive: StateFlow<Boolean> = _isAlwaysOnActive.asStateFlow()

        private val _voiceState = MutableStateFlow(VoiceInputState())
        val voiceState: StateFlow<VoiceInputState> = _voiceState.asStateFlow()

        private val _isSpeaking = MutableStateFlow(false)
        val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

        private val _isProcessing = MutableStateFlow(false)
        val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

        private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
        val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

        fun clearSharedMessages() {
            _messages.value = emptyList()
        }

        fun start(context: Context) {
            val intent = Intent(context, JarvisLiveService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisLiveService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun reloadConfig(context: Context) {
            if (_isAlwaysOnActive.value) {
                context.startService(
                    Intent(context, JarvisLiveService::class.java).apply {
                        action = ACTION_RELOAD_CONFIG
                    }
                )
            }
        }
    }
}
