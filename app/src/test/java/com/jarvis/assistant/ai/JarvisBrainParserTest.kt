package com.jarvis.assistant.ai

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class JarvisBrainParserTest {

    @Test
    fun parseGeminiResponse_extractsReplyAndAction() {
        val apiResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"reply\": \"WhatsApp ওপেন করছি।\", \"action\": {\"type\": \"OPEN_APP\", \"package_or_name\": \"WhatsApp\"}}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val result = JarvisBrain.parseGeminiResponse(apiResponse)

        assertFalse(result.isError)
        assertEquals("WhatsApp ওপেন করছি।", result.replyText)
        assertNotNull(result.actionJson)
        assertEquals("OPEN_APP", result.actionJson?.optString("type"))
        assertEquals("WhatsApp", result.actionJson?.optString("package_or_name"))
    }

    @Test
    fun parseGeminiResponse_handlesMarkdownFencedJsonAndNullAction() {
        val fencedJson = "```json\n{\"reply\": \"হ্যালো! আমি প্রস্তুত।\", \"action\": null}\n```"
        val escaped = fencedJson
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
        val apiResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "$escaped"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val result = JarvisBrain.parseGeminiResponse(apiResponse)

        assertFalse(result.isError)
        assertEquals("হ্যালো! আমি প্রস্তুত।", result.replyText)
        assertNull(result.actionJson)
    }

    @Test
    fun parseGeminiResponse_handlesBlockedPromptGracefully() {
        val blockedResponse = """
            {
              "promptFeedback": {
                "blockReason": "SAFETY"
              }
            }
        """.trimIndent()

        val result = JarvisBrain.parseGeminiResponse(blockedResponse)

        assertTrue(result.isError)
        assertTrue(result.replyText.contains("SAFETY"))
    }

    @Test
    fun processCommand_fallsBackAcross503And429ToWorkingModel() = runBlocking {
        val triedUrls = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                triedUrls.add(url)
                when {
                    url.contains("gemini-2.5-flash:") -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(503)
                        .message("Overloaded")
                        .body("{}".toResponseBody("application/json".toMediaType()))
                        .build()
                    url.contains("gemini-2.5-flash-lite:") -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(429)
                        .message("Quota exceeded")
                        .body("{}".toResponseBody("application/json".toMediaType()))
                        .build()
                    else -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(
                            """
                            {"candidates":[{"content":{"parts":[{"text":"{\"reply\":\"প্রস্তুত আছি!\",\"action\":null}"}]}}]}
                            """.trimIndent().toResponseBody("application/json".toMediaType())
                        )
                        .build()
                }
            }
            .build()

        val brain = JarvisBrain(
            initialApiKey = "test-key",
            initialModel = "gemini-2.5-flash",
            client = client
        )

        val result = brain.processCommand("হ্যালো")

        assertFalse(result.isError)
        assertEquals("প্রস্তুত আছি!", result.replyText)
        assertEquals("gemini-2.0-flash", result.usedModel)
        assertEquals(3, triedUrls.size)
    }

    @Test
    fun processCommand_returnsBusyMessageWhenAllFallbackModelsFail() = runBlocking {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                throw IOException("Simulated network timeout for ${chain.request().url}")
            }
            .build()

        val brain = JarvisBrain(
            initialApiKey = "test-key",
            initialModel = "gemini-2.5-flash",
            client = client
        )

        val result = brain.processCommand("WhatsApp ওপেন করো")

        assertTrue(result.isError)
        assertEquals("সবগুলো সার্ভার এখন ব্যস্ত আছে, একটু পর আবার চেষ্টা করুন।", result.replyText)
    }
}
