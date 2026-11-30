package com.jarvis.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class JarvisBrainResult(
    val replyText: String,
    val actionJson: JSONObject? = null,
    val rawModelText: String? = null,
    val usedModel: String? = null,
    val isError: Boolean = false
)

class JarvisBrain(
    initialApiKey: String = "",
    initialModel: String = DEFAULT_FALLBACK_MODELS.first(),
    initialFallbackModels: List<String> = emptyList(),
    private val client: OkHttpClient = defaultClient()
) {
    @Volatile
    private var geminiApiKey: String = initialApiKey.trim()

    @Volatile
    private var fallbackModels: List<String> = buildFallbackList(initialModel, initialFallbackModels)

    private val historyLock = Any()
    private val conversationHistory = ArrayDeque<Pair<String, String>>()

    private val systemInstruction = """
        You are JARVIS, an advanced AI assistant controlling the user's Android phone.
        You must understand and reply naturally in the exact language the user speaks (Bangla, Hindi, Urdu, or English).
        Always respond ONLY in valid JSON format with two keys:
        1. "reply": What you will speak back to the user (natural, concise, human-like).
        2. "action": A JSON object specifying phone control, or null if just chatting.

        Supported actions:
        - {"type": "OPEN_APP", "package_or_name": "WhatsApp"}
        - {"type": "CALL", "number": "017XXXXXXXX", "sim": 1}
        - {"type": "YOUTUBE_PLAY", "query": "song name"}
        - {"type": "WHATSAPP_SEND", "contact": "Name", "message": "Hello"}
        - {"type": "CLICK_TEXT", "target": "Send"}
        - {"type": "SCROLL", "direction": "DOWN"}
        - {"type": "HOME"}
        - {"type": "BACK"}
        - {"type": "TORCH", "state": "ON"}
    """.trimIndent()

    fun updateConfig(
        newKey: String,
        autoSelectedModel: String,
        discoveredModels: List<String> = emptyList()
    ) {
        geminiApiKey = newKey.trim()
        fallbackModels = buildFallbackList(autoSelectedModel, discoveredModels)
    }

    fun clearHistory() {
        synchronized(historyLock) {
            conversationHistory.clear()
        }
    }

    suspend fun processCommand(userPrompt: String): JarvisBrainResult = withContext(Dispatchers.IO) {
        val cleanPrompt = userPrompt.trim()
        if (cleanPrompt.isEmpty()) {
            return@withContext JarvisBrainResult("কিছু একটা বলুন বা লিখুন।", isError = true)
        }

        val currentKey = geminiApiKey
        if (currentKey.isEmpty()) {
            return@withContext JarvisBrainResult(
                replyText = "প্রথমে Settings থেকে আপনার Gemini API Key সেট করুন।",
                isError = true
            )
        }

        val modelsToTry = fallbackModels
        val requestJson = buildRequestJson(cleanPrompt)
        val bodyBytes = requestJson.toString().toByteArray(Charsets.UTF_8)
        val mediaType = "application/json; charset=utf-8".toMediaType()

        for (currentModel in modelsToTry) {
            val url =
                "https://generativelanguage.googleapis.com/v1beta/models/$currentModel:generateContent?key=$currentKey"
            val request = Request.Builder()
                .url(url)
                .post(bodyBytes.toRequestBody(mediaType))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    // 503 (Overloaded), 429 (Quota), 404 (Unavailable), or 400 (Unsupported modality/preview): try next model
                    if (response.code == 503 || response.code == 429 || response.code == 404 || response.code == 400) {
                        return@use
                    }

                    val resBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val apiError = extractGeminiError(resBody)
                        val msg = if (apiError.isNotBlank()) {
                            "Gemini এরর (${response.code}): $apiError"
                        } else {
                            "Gemini সার্ভার এরর (${response.code})"
                        }
                        return@withContext JarvisBrainResult(
                            replyText = msg,
                            usedModel = currentModel,
                            isError = true
                        )
                    }

                    val parsedResult = parseGeminiResponse(resBody).copy(usedModel = currentModel)
                    if (!parsedResult.isError && !parsedResult.rawModelText.isNullOrBlank()) {
                        appendHistory(cleanPrompt, parsedResult.rawModelText)
                    }
                    return@withContext parsedResult
                }
            } catch (_: IOException) {
                // Try next fallback model on network hiccup
            }
        }

        JarvisBrainResult(
            replyText = "মডেল থেকে উত্তর পাওয়া যায়নি। Settings-এ গিয়ে Save & Auto-Configure আবার চাপুন।",
            isError = true
        )
    }

    private fun buildRequestJson(cleanPrompt: String): JSONObject {
        val contentsArray = synchronized(historyLock) {
            JSONArray().apply {
                for ((role, text) in conversationHistory) {
                    put(
                        JSONObject().apply {
                            put("role", role)
                            put("parts", JSONArray().put(JSONObject().put("text", text)))
                        }
                    )
                }
                put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", cleanPrompt)))
                    }
                )
            }
        }

        return JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                }
            )
            put("contents", contentsArray)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("response_mime_type", "application/json")
                }
            )
        }
    }

    private fun appendHistory(userPrompt: String, modelText: String) {
        synchronized(historyLock) {
            conversationHistory.addLast("user" to userPrompt)
            conversationHistory.addLast("model" to modelText)
            while (conversationHistory.size > MAX_HISTORY_ENTRIES) {
                conversationHistory.removeFirst()
            }
        }
    }

    companion object {
        private const val MAX_HISTORY_ENTRIES = 12

        val DEFAULT_FALLBACK_MODELS = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.0-flash"
        )

        internal fun buildFallbackList(
            primaryModel: String,
            discoveredModels: List<String>
        ): List<String> {
            val ordered = LinkedHashSet<String>()
            val cleanPrimary = primaryModel.trim()
            if (cleanPrimary.isNotBlank() && AutoModelResolver.isValidTextChatModel(cleanPrimary)) {
                ordered.add(cleanPrimary)
            }
            discoveredModels
                .map { it.trim() }
                .filter { it.isNotBlank() && AutoModelResolver.isValidTextChatModel(it) }
                .forEach { ordered.add(it) }
            DEFAULT_FALLBACK_MODELS.forEach { ordered.add(it) }
            return ordered.toList()
        }

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        internal fun parseGeminiResponse(resBody: String): JarvisBrainResult {
            return try {
                val json = JSONObject(resBody)
                val candidates = json.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    val blockReason = json.optJSONObject("promptFeedback")
                        ?.optString("blockReason")
                        .orEmpty()
                    val msg = if (blockReason.isNotBlank()) {
                        "অনুরোধটি ব্লক করা হয়েছে ($blockReason)।"
                    } else {
                        "মডেল থেকে কোনো উত্তর পাওয়া যায়নি।"
                    }
                    return JarvisBrainResult(replyText = msg, isError = true)
                }

                val textResponse = candidates
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                val cleaned = stripMarkdownCodeFences(textResponse)
                val parsed = try {
                    JSONObject(cleaned)
                } catch (_: Exception) {
                    return JarvisBrainResult(
                        replyText = cleaned.ifBlank { "কমান্ডটি বুঝতে পারিনি।" },
                        actionJson = null,
                        rawModelText = cleaned
                    )
                }

                val reply = parsed.optString("reply").ifBlank { "হয়ে গেছে।" }
                val action = if (parsed.isNull("action")) null else parsed.optJSONObject("action")
                JarvisBrainResult(
                    replyText = reply,
                    actionJson = action,
                    rawModelText = cleaned
                )
            } catch (_: Exception) {
                JarvisBrainResult(
                    replyText = "কমান্ডটি বুঝতে পারিনি।",
                    isError = true
                )
            }
        }

        internal fun stripMarkdownCodeFences(raw: String): String {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("```")) return trimmed
            val firstNewline = trimmed.indexOf('\n')
            val withoutHeader = if (firstNewline != -1) {
                trimmed.substring(firstNewline + 1)
            } else {
                trimmed.removePrefix("```json").removePrefix("```")
            }
            return withoutHeader.removeSuffix("```").trim()
        }

        private fun extractGeminiError(resBody: String): String {
            return try {
                JSONObject(resBody).optJSONObject("error")?.optString("message").orEmpty()
            } catch (_: Exception) {
                ""
            }
        }
    }
}
