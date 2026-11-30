package com.jarvis.assistant.ai

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
                connectTimeout = 15000
                readTimeout = 15000
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodyStr = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                val msg = extractErrorMessage(bodyStr).ifBlank { "HTTP $code: API Key যাচাই ব্যর্থ হয়েছে" }
                return@withContext ResolvedGeminiConfig(
                    isValid = false,
                    errorMessage = msg
                )
            }

            val json = JSONObject(bodyStr)
            val modelsArray = json.optJSONArray("models")
                ?: return@withContext ResolvedGeminiConfig(
                    isValid = false,
                    errorMessage = "কোনো Gemini মডেল পাওয়া যায়নি"
                )

            val supportedModels = mutableListOf<String>()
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
                if (supportsGenerate && rawName.startsWith("gemini-") &&
                    !rawName.contains("embedding") && !rawName.contains("vision")
                ) {
                    supportedModels.add(rawName)
                }
            }

            if (supportedModels.isEmpty()) {
                return@withContext ResolvedGeminiConfig(
                    isValid = false,
                    errorMessage = "generateContent সাপোর্ট করে এমন মডেল পাওয়া যায়নি"
                )
            }

            val preferredOrder = listOf(
                "gemini-2.5-flash",
                "gemini-2.5-flash-lite",
                "gemini-2.0-flash",
                "gemini-2.0-flash-lite",
                "gemini-1.5-flash"
            )

            val bestModel = preferredOrder.firstOrNull { pref ->
                supportedModels.any { it.equals(pref, ignoreCase = true) }
            } ?: supportedModels.firstOrNull { it.contains("flash", ignoreCase = true) }
              ?: supportedModels.first()

            val orderedList = (listOf(bestModel) + supportedModels).distinct()

            ResolvedGeminiConfig(
                isValid = true,
                selectedModel = bestModel,
                availableModels = orderedList
            )
        } catch (e: Exception) {
            ResolvedGeminiConfig(
                isValid = false,
                errorMessage = "নেটওয়ার্ক ত্রুটি: ${e.localizedMessage ?: "কানেক্ট করা যায়নি"}"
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
