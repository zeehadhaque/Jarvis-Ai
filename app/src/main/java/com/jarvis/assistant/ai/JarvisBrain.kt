package com.jarvis.assistant.ai

import com.jarvis.assistant.service.JarvisAccessibilityService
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
    private val offlineEngine: com.jarvis.assistant.offline.OfflineGemmaEngine? = null,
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
        You are JARVIS, a fast voice assistant controlling an Android phone.
        Reply briefly and naturally in the user's language (Bangla, Hindi, Urdu, or English).
        Output ONLY valid JSON: {"reply":"short spoken text","action":null_or_action_obj}.
        Actions:
        - {"type":"OPEN_APP","package_or_name":"YouTube"}
        - {"type":"CALL","number":"Name or 017XXXXXXXX","sim":1}
        - {"type":"YOUTUBE_PLAY","query":"song name"}
        - {"type":"WHATSAPP_SEND","contact":"Name","message":"text"}
        - {"type":"CLICK_TEXT","target":"text"}
        - {"type":"TYPE_TEXT","text":"text","submit":true}
        - {"type":"TAP_XY","x_percent":50,"y_percent":50}
        - {"type":"SCROLL","direction":"DOWN"}
        - {"type":"HOME"} / {"type":"BACK"} / {"type":"RECENTS"} / {"type":"NOTIFICATIONS"}
        - {"type":"OPEN_SETTINGS","section":"WIFI"}
        - {"type":"TORCH","state":"ON"}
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
            return@withContext JarvisBrainResult("কিছু একটা বলুন।", isError = true)
        }

        val currentKey = geminiApiKey
        if (currentKey.isEmpty()) {
            val off = offlineEngine?.generateReply(cleanPrompt).orEmpty()
            if (off.isNotBlank()) return@withContext JarvisBrainResult(replyText = off, usedModel = "gemma-3-1b-offline")
            return@withContext JarvisBrainResult(
                replyText = "প্রথমে Settings থেকে Gemini API Key সেট করুন।",
                isError = true
            )
        }

        val needsScreen = isScreenOrAppCommand(cleanPrompt)
        val screenContext = if (needsScreen) {
            JarvisAccessibilityService.instance?.getScreenSummary().orEmpty()
        } else ""

        val enrichedPrompt = if (screenContext.isNotBlank()) {
            "[Screen: $screenContext]\nCommand: $cleanPrompt"
        } else {
            cleanPrompt
        }

        val modelsToTry = fallbackModels.take(3)
        val requestJson = buildRequestJson(enrichedPrompt)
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
            }
        }

        JarvisBrainResult(
            replyText = "সার্ভার থেকে দ্রুত উত্তর পাওয়া যায়নি, আবার বলুন।",
            isError = true
        )
    }

    private fun isScreenOrAppCommand(prompt: String): Boolean {
        val p = prompt.lowercase()
        val keywords = listOf(
            "ক্লিক", "স্ক্রল", "খোলো", "ওপেন", "কল", "মেসেজ", "পাঠাও", "লিখো", "টাইপ",
            "ব্যাক", "হোম", "ফ্ল্যাশ", "সেটিংস", "ইউটিউব", "হোয়াটসঅ্যাপ",
            "click", "scroll", "open", "call", "send", "type", "back", "home", "torch"
        )
        return keywords.any { p.contains(it) }
    }

    private fun buildRequestJson(promptWithScreen: String): JSONObject {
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
                        put("parts", JSONArray().put(JSONObject().put("text", promptWithScreen)))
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
                    put("temperature", 0.3)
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
        private const val MAX_HISTORY_ENTRIES = 6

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
            return ordered.take(3).toList()
        }

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()

        internal fun parseGeminiResponse(resBody: String): JarvisBrainResult {
            return try {
                val json = JSONObject(resBody)
                val candidates = json.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    return JarvisBrainResult(replyText = "কোনো উত্তর পাওয়া যায়নি।", isError = true)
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
                JarvisBrainResult(replyText = "কমান্ডটি বুঝতে পারিনি।", isError = true)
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

    suspend fun askRawJson(rawPrompt: String): String = withContext(Dispatchers.IO) {
        val key = geminiApiKey
        if (key.isBlank()) return@withContext "{\"status\":\"DONE\",\"speech\":\"Boss, Settings theke Gemini API Key set korun.\"}"
        val bodyJson = JSONObject().apply {
            put("contents", org.json.JSONArray().put(
                JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", rawPrompt)))
            ))
        }
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val bodyBytes = bodyJson.toString().toByteArray(Charsets.UTF_8)
        for (model in fallbackModels.take(3)) {
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$key")
                .post(bodyBytes.toRequestBody(mediaType))
                .build()
            try {
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val text = JSONObject(resp.body?.string().orEmpty())
                            .optJSONArray("candidates")?.optJSONObject(0)
                            ?.optJSONObject("content")?.optJSONArray("parts")
                            ?.optJSONObject(0)?.optString("text").orEmpty()
                        if (text.isNotBlank()) return@withContext text
                    }
                }
            } catch (_: Exception) {}
        }
        "{\"status\":\"DONE\",\"speech\":\"Boss, network ba API quota somossa hocche.\"}"
    }
}
