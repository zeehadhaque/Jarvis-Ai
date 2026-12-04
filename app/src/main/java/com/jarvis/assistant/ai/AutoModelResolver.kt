package com.jarvis.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ModelResolutionResult(
    val success: Boolean,
    val selectedModel: String,
    val availableModels: List<String>,
    val statusMessage: String
)

class AutoModelResolver {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun resolveLatestModel(apiKey: String): ModelResolutionResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val fallbackList = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")
        if (cleanKey.isBlank()) {
            return@withContext ModelResolutionResult(false, fallbackList.first(), fallbackList, "Gemini API Key set korun")
        }
        try {
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?key=$cleanKey")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext ModelResolutionResult(false, fallbackList.first(), fallbackList, "HTTP ${resp.code} — Fallback active")
                }
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("models")
                val valid = mutableListOf<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val methods = obj.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                        if (!methods.contains("generateContent")) continue
                        val id = obj.optString("name").removePrefix("models/").trim()
                        val low = id.lowercase()
                        if (low.startsWith("gemini-") && !low.contains("argon") && !low.contains("embedding") && !low.contains("aqa") && !low.contains("imagen") && !low.contains("veo") && !low.contains("tts")) {
                            valid.add(id)
                        }
                    }
                }
                val prioritized = (fallbackList.filter { f -> valid.any { it == f } } + valid).distinct()
                val finalModels = prioritized.ifEmpty { fallbackList }
                val best = finalModels.first()
                ModelResolutionResult(true, best, finalModels, "ULTRON NEURAL LINK • $best")
            }
        } catch (e: Exception) {
            ModelResolutionResult(false, fallbackList.first(), fallbackList, "Offline/Network Fallback • ${fallbackList.first()}")
        }
    }
}
