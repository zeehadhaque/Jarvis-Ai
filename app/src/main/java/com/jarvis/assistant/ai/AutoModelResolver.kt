package com.jarvis.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ResolvedConfig(
    val isValid: Boolean,
    val selectedModel: String = "",
    val availableModels: List<String> = emptyList(),
    val errorMessage: String? = null
)

data class VoiceOption(
    val id: String,
    val name: String
)

data class ResolvedVoiceConfig(
    val isValid: Boolean,
    val selectedVoiceId: String = "",
    val selectedVoiceName: String = "",
    val availableVoices: List<VoiceOption> = emptyList(),
    val errorMessage: String? = null
)

class AutoModelResolver(
    private val client: OkHttpClient = defaultClient()
) {
    /**
     * Validates a Google AI Studio API key and selects the fastest compatible Gemini model.
     */
    suspend fun resolveGeminiModel(apiKey: String): ResolvedConfig = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ResolvedConfig(
                isValid = false,
                errorMessage = "Gemini API Key খালি রাখা যাবে না"
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$cleanKey"
        val request = Request.Builder().url(url).get().build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverMsg = extractErrorMessage(bodyStr)
                    val msg = if (serverMsg.isNotBlank()) {
                        "ভুল Gemini API Key (${response.code}): $serverMsg"
                    } else {
                        "ভুল Gemini API Key (Error: ${response.code})"
                    }
                    return@withContext ResolvedConfig(isValid = false, errorMessage = msg)
                }
                parseGeminiModels(bodyStr)
            }
        } catch (e: IOException) {
            ResolvedConfig(
                isValid = false,
                errorMessage = "ইন্টারনেট কানেকশন চেক করুন: ${e.localizedMessage ?: "Network error"}"
            )
        }
    }

    /**
     */
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext ResolvedVoiceConfig(
                    isValid = false,
                )
            }

            val request = Request.Builder()
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext ResolvedVoiceConfig(
                            isValid = false,
                        )
                    }
                }
            } catch (e: IOException) {
                ResolvedVoiceConfig(
                    isValid = false,
                )
            }
        }

    companion object {
        private val MODEL_PRIORITY = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.0-flash",
            "gemini-1.5-flash"
        )

        private val EXCLUDED_MODEL_TOKENS = listOf(
            "vision",
            "embedding",
            "-tts",
            "-image",
            "robotics",
            "computer-use"
        )

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        internal fun parseGeminiModels(bodyStr: String): ResolvedConfig {
            return try {
                val json = JSONObject(bodyStr)
                val modelsArray = json.optJSONArray("models")
                    ?: return ResolvedConfig(
                        isValid = false,
                        errorMessage = "মডেল তালিকা পাওয়া যায়নি"
                    )

                val validModels = mutableListOf<String>()
                for (i in 0 until modelsArray.length()) {
                    val modelObj = modelsArray.getJSONObject(i)
                    val methods = modelObj.optJSONArray("supportedGenerationMethods")
                    var supportsGenerate = false
                    if (methods != null) {
                        for (j in 0 until methods.length()) {
                            if (methods.optString(j) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                    }

                    if (supportsGenerate) {
                        val rawName = modelObj.optString("name").removePrefix("models/")
                        val isGemini = rawName.contains("gemini", ignoreCase = true)
                        val isExcluded = EXCLUDED_MODEL_TOKENS.any {
                            rawName.contains(it, ignoreCase = true)
                        }
                        if (isGemini && !isExcluded) {
                            validModels.add(rawName)
                        }
                    }
                }

                val bestModel = MODEL_PRIORITY.firstOrNull { validModels.contains(it) }
                    ?: validModels.firstOrNull { it.contains("flash", ignoreCase = true) }
                    ?: validModels.firstOrNull()

                if (bestModel != null) {
                    ResolvedConfig(
                        isValid = true,
                        selectedModel = bestModel,
                        availableModels = validModels
                    )
                } else {
                    ResolvedConfig(
                        isValid = false,
                        errorMessage = "এই কী-তে কোনো সাপোর্টেড Gemini মডেল পাওয়া যায়নি"
                    )
                }
            } catch (_: Exception) {
                ResolvedConfig(
                    isValid = false,
                    errorMessage = "মডেল তালিকা পার্স করতে সমস্যা হয়েছে"
                )
            }
        }

            return try {
                val json = JSONObject(bodyStr)
                val voicesArray = json.optJSONArray("voices")
                    ?: return ResolvedVoiceConfig(
                        isValid = false,
                        errorMessage = "ভয়েস লিস্ট পাওয়া যায়নি"
                    )

                val voices = mutableListOf<VoiceOption>()
                for (i in 0 until voicesArray.length()) {
                    val v = voicesArray.getJSONObject(i)
                    val id = v.optString("voice_id")
                    val name = v.optString("name")
                    if (id.isNotBlank() && name.isNotBlank()) {
                        voices.add(VoiceOption(id = id, name = name))
                    }
                }

                if (voices.isEmpty()) {
                    return ResolvedVoiceConfig(
                        isValid = false,
                    )
                }

                val preferred = voices.firstOrNull {
                    it.name.equals("Adam", ignoreCase = true) ||
                        it.name.equals("Brian", ignoreCase = true)
                } ?: voices.first()

                ResolvedVoiceConfig(
                    isValid = true,
                    selectedVoiceId = preferred.id,
                    selectedVoiceName = preferred.name,
                    availableVoices = voices
                )
            } catch (_: Exception) {
                ResolvedVoiceConfig(
                    isValid = false,
                    errorMessage = "ভয়েস লিস্ট লোড করা যায়নি"
                )
            }
        }

        private fun extractErrorMessage(bodyStr: String): String {
            return try {
                JSONObject(bodyStr).optJSONObject("error")?.optString("message").orEmpty()
            } catch (_: Exception) {
                ""
            }
        }
    }
}
