package com.jarvis.assistant.ai

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class VoiceOption(
    val id: String,
    val name: String
)

data class ResolvedGeminiConfig(
    val isValid: Boolean,
    val selectedModel: String = "gemini-2.5-flash",
    val availableModels: List<String> = emptyList(),
    val errorMessage: String? = null
)

class AutoModelResolver {

    suspend fun resolveGeminiModel(apiKey: String): ResolvedGeminiConfig = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext ResolvedGeminiConfig(
                isValid = false,
                errorMessage = "Gemini API Key খালি রাখা যাবে না"
            )
        }

        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models?key=$cleanKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodyStr = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                val msg = extractErrorMessage(bodyStr).ifBlank { "HTTP $code: API Key যাচাই ব্যর্থ হয়েছে" }
                return@withContext ResolvedGeminiConfig(isValid = false, errorMessage = msg)
            }

            val json = JSONObject(bodyStr)
            val modelsArray = json.optJSONArray("models")
                ?: return@withContext ResolvedGeminiConfig(isValid = false, errorMessage = "কোনো Gemini মডেল পাওয়া যায়নি")

            val validTextModels = mutableListOf<String>()
            for (i in 0 until modelsArray.length()) {
                val item = modelsArray.getJSONObject(i)
                val rawName = item.optString("name").removePrefix("models/").trim()
                val methods = item.optJSONArray("supportedGenerationMethods")
                var supportsGenerate = false
                if (methods != null) {
                    for (j in 0 until methods.length()) {
                        if (methods.optString(j) == "generateContent") {
                            supportsGenerate = true
                            break
                        }
                    }
                }
                if (supportsGenerate && isValidTextChatModel(rawName)) {
                    validTextModels.add(rawName)
                }
            }

            if (validTextModels.isEmpty()) {
                return@withContext ResolvedGeminiConfig(
                    isValid = false,
                    errorMessage = "টেক্সট চ্যাট সাপোর্ট করে এমন কোনো Gemini মডেল পাওয়া যায়নি"
                )
            }

            // Rank by version first, then speed tier (flash / flash-lite ahead of heavy pro) for fast voice reply
            val rankedModels = validTextModels
                .distinct()
                .sortedWith(
                    compareByDescending<String> { extractVersionScore(it) }
                        .thenByDescending { speedTierScore(it) }
                        .thenBy { if (it.contains("exp") || it.contains("preview")) 1 else 0 }
                )

            val fastestWorking = rankedModels.take(3).firstOrNull { candidate ->
                probeModelGeneratesText(cleanKey, candidate)
            } ?: rankedModels.first()

            val compactList = (listOf(fastestWorking) + rankedModels).distinct().take(3)

            ResolvedGeminiConfig(
                isValid = true,
                selectedModel = fastestWorking,
                availableModels = compactList
            )
        } catch (e: Exception) {
            ResolvedGeminiConfig(
                isValid = false,
                errorMessage = "নেটওয়ার্ক ত্রুটি: ${e.localizedMessage ?: "কানেক্ট করা যায়নি"}"
            )
        }
    }

    private fun probeModelGeneratesText(apiKey: String, model: String): Boolean {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                doOutput = true
                connectTimeout = 5000
                readTimeout = 5000
            }
            val payload = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "hi")))
                    )
                )
                put("generationConfig", JSONObject().put("maxOutputTokens", 4))
            }.toString().toByteArray(Charsets.UTF_8)

            conn.outputStream.use { it.write(payload) }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    private fun extractErrorMessage(bodyStr: String): String {
        return try {
            JSONObject(bodyStr).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private val EXCLUDED_KEYWORDS = listOf(
            "tts", "audio", "image", "vision", "embedding", "aqa",
            "bisect", "robotics", "computer-use", "deep-research",
            "veo", "imagen", "learnlm", "gemma"
        )

        fun isValidTextChatModel(modelName: String): Boolean {
            val lower = modelName.lowercase()
            if (!lower.startsWith("gemini-")) return false
            return EXCLUDED_KEYWORDS.none { lower.contains(it) }
        }

        private fun extractVersionScore(modelName: String): Int {
            val match = Regex("""gemini-(\d+)(?:\.(\d+))?""").find(modelName.lowercase())
                ?: return 0
            val major = match.groupValues[1].toIntOrNull() ?: 0
            val minor = match.groupValues[2].toIntOrNull() ?: 0
            return major * 100 + minor
        }

        private fun speedTierScore(modelName: String): Int {
            val lower = modelName.lowercase()
            return when {
                lower.contains("flash-lite") || lower.contains("lite") -> 30
                lower.contains("flash") -> 25
                lower.contains("pro") -> 10
                else -> 5
            }
        }
    }
}
