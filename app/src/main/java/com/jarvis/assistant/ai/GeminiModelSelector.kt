package com.jarvis.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object GeminiModelSelector {
    private val preferredOrder = listOf(
        "gemini-2.5-flash",
        "gemini-2.0-flash",
        "gemini-1.5-flash-latest",
        "gemini-1.5-flash"
    )

    @Volatile
    private var cachedBestModel: String? = null

    fun invalidateCache() {
        cachedBestModel = null
    }

    suspend fun selectBestFastModel(apiKey: String): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return@withContext "gemini-2.5-flash"

        cachedBestModel?.let { return@withContext it }

        val availableModels = fetchAvailableGenerateContentModels(cleanKey)
        val chosen = when {
            availableModels.isEmpty() -> "gemini-2.5-flash"
            else -> {
                preferredOrder.firstOrNull { candidate ->
                    availableModels.any { it.equals(candidate, ignoreCase = true) }
                } ?: availableModels.firstOrNull { it.contains("flash", ignoreCase = true) }
                    ?: availableModels.first()
            }
        }

        cachedBestModel = chosen
        chosen
    }

    private fun fetchAvailableGenerateContentModels(apiKey: String): List<String> {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return emptyList()
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val root = JSONObject(body)
            val arr = root.optJSONArray("models") ?: return emptyList()
            val result = mutableListOf<String>()

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val methods = obj.optJSONArray("supportedGenerationMethods")
                val supportsGenerateContent = methods?.let { m ->
                    (0 until m.length()).any { idx ->
                        m.optString(idx) == "generateContent"
                    }
                } ?: true

                if (supportsGenerateContent) {
                    val rawName = obj.optString("name").removePrefix("models/")
                    if (rawName.isNotBlank()) {
                        result.add(rawName)
                    }
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
