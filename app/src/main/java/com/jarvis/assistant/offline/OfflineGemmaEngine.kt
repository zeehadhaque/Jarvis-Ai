package com.jarvis.assistant.offline

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class OfflineModelState(
    val isDownloaded: Boolean = false,
    val isDownloading: Boolean = false,
    val progressPercent: Int = 0,
    val downloadedMb: Int = 0,
    val totalMb: Int = 529,
    val isLoaded: Boolean = false,
    val statusText: String = "Gemma 3 1B Offline (~529 MB) Ready to Download"
)

class OfflineGemmaEngine(private val context: Context) {

    companion object {
        // Direct public LiteRT/MediaPipe Gemma-3-1B INT4 bundle (No HuggingFace token needed)
        private const val MODEL_URL =
            "https://huggingface.co/litert-community/Gemma3-1B-IT/resolve/main/Gemma3-1B-IT_multi-prefill-seq_q4_ekv2048.task"
        private const val MODEL_FILE_NAME = "gemma3_1b_int4.task"

        @Volatile
        private var sharedInstance: LlmInference? = null
    }

    private val modelFile: File
        get() = File(File(context.filesDir, "offline_models").apply { mkdirs() }, MODEL_FILE_NAME)

    private val _state = MutableStateFlow(
        OfflineModelState(
            isDownloaded = modelFile.exists() && modelFile.length() > 100_000_000L,
            statusText = if (modelFile.exists() && modelFile.length() > 100_000_000L)
                "Gemma 3 1B Offline Ready (529 MB)"
            else "Gemma 3 1B Offline (~529 MB) — Not Downloaded"
        )
    )
    val state: StateFlow<OfflineModelState> = _state

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun isReady(): Boolean = modelFile.exists() && modelFile.length() > 100_000_000L

    suspend fun downloadModel() = withContext(Dispatchers.IO) {
        if (_state.value.isDownloading) return@withContext
        val tempFile = File(modelFile.parentFile, "$MODEL_FILE_NAME.part")
        _state.value = _state.value.copy(isDownloading = true, progressPercent = 0, statusText = "Connecting to LiteRT Mirror...")

        try {
            val req = Request.Builder().url(MODEL_URL).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    _state.value = _state.value.copy(isDownloading = false, statusText = "Download failed (HTTP ${resp.code})")
                    return@withContext
                }
                val body = resp.body ?: throw IllegalStateException("Empty body")
                val totalBytes = body.contentLength().takeIf { it > 0 } ?: 555_000_000L
                val totalMb = (totalBytes / (1024 * 1024)).toInt().coerceAtLeast(1)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buf = ByteArray(64 * 1024)
                        var copied = 0L
                        var lastPct = -1
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            output.write(buf, 0, read)
                            copied += read
                            val pct = ((copied * 100) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                _state.value = _state.value.copy(
                                    isDownloading = true,
                                    progressPercent = pct,
                                    downloadedMb = (copied / (1024 * 1024)).toInt(),
                                    totalMb = totalMb,
                                    statusText = "Downloading Gemma 3 1B: $pct% (${copied / (1024 * 1024)}/$totalMb MB)"
                                )
                            }
                        }
                    }
                }
                if (modelFile.exists()) modelFile.delete()
                tempFile.renameTo(modelFile)
                _state.value = OfflineModelState(
                    isDownloaded = true,
                    isDownloading = false,
                    progressPercent = 100,
                    downloadedMb = totalMb,
                    totalMb = totalMb,
                    statusText = "Gemma 3 1B Offline Installed ($totalMb MB)"
                )
            }
        } catch (e: Exception) {
            tempFile.delete()
            _state.value = _state.value.copy(
                isDownloading = false,
                statusText = "Download error: ${e.localizedMessage ?: "Check internet"}"
            )
        }
    }

    suspend fun generateReply(userPrompt: String): String = withContext(Dispatchers.IO) {
        if (!isReady()) return@withContext ""
        try {
            val llm = sharedInstance ?: synchronized(this) {
                sharedInstance ?: LlmInference.createFromOptions(
                    context,
                    LlmInference.LlmInferenceOptions.builder()
                        .setModelPath(modelFile.absolutePath)
                        .setMaxTokens(384)
                        .build()
                ).also { sharedInstance = it }
            }
            _state.value = _state.value.copy(isLoaded = true)
            val prompt = "<start_of_turn>user\nYou are ZeeAi, a sharp, concise personal AI assistant. Reply briefly in the user's language (Bangla or English): $userPrompt<end_of_turn>\n<start_of_turn>model\n"
            llm.generateResponse(prompt).trim()
        } catch (e: Exception) {
            ""
        }
    }

    fun deleteModel() {
        try {
            sharedInstance?.close()
            sharedInstance = null
            if (modelFile.exists()) modelFile.delete()
            _state.value = OfflineModelState(isDownloaded = false, statusText = "Offline Model Removed")
        } catch (_: Exception) {}
    }
}
