package com.jarvis.assistant.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoModelResolverParserTest {

    @Test
    fun parseGeminiModels_picksHighestPriorityFlashModelAndFiltersNonText() {
        val sampleResponse = """
            {
              "models": [
                {
                  "name": "models/embedding-001",
                  "supportedGenerationMethods": ["embedContent"]
                },
                {
                  "name": "models/gemini-1.5-flash",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.5-flash-preview-tts",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-2.5-flash",
                  "supportedGenerationMethods": ["generateContent", "countTokens"]
                }
              ]
            }
        """.trimIndent()

        val result = AutoModelResolver.parseGeminiModels(sampleResponse)

        assertTrue(result.isValid)
        assertEquals("gemini-2.5-flash", result.selectedModel)
        assertEquals(listOf("gemini-1.5-flash", "gemini-2.5-flash"), result.availableModels)
    }

    @Test
    fun parseGeminiModels_returnsErrorWhenNoSupportedModels() {
        val sampleResponse = """
            {
              "models": [
                {
                  "name": "models/text-embedding-004",
                  "supportedGenerationMethods": ["embedContent"]
                }
              ]
            }
        """.trimIndent()

        val result = AutoModelResolver.parseGeminiModels(sampleResponse)

        assertFalse(result.isValid)
        assertTrue(result.availableModels.isEmpty())
    }

    @Test
    fun parseElevenLabsVoices_prefersAdamAndLocksMultilingualV2() {
        val sampleVoices = """
            {
              "voices": [
                {"voice_id": "v1", "name": "Rachel"},
                {"voice_id": "pNInz6obpgDQGcFmaJgB", "name": "Adam"}
              ]
            }
        """.trimIndent()

        val result = AutoModelResolver.parseElevenLabsVoices(sampleVoices)

        assertTrue(result.isValid)
        assertEquals("eleven_multilingual_v2", result.selectedModel)
        assertEquals("pNInz6obpgDQGcFmaJgB", result.selectedVoiceId)
        assertEquals("Adam", result.selectedVoiceName)
        assertEquals(2, result.availableVoices.size)
    }
}
