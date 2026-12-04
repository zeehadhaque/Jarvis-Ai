package com.jarvis.assistant.secretary

import android.content.Context
import com.jarvis.assistant.service.JarvisAccessibilityService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

object SecretaryCoordinator {
    @Volatile
    private var pendingClarification: CompletableDeferred<String?>? = null

    fun isSecretaryTask(prompt: String): Boolean {
        val q = prompt.lowercase()
        val keywords = listOf(
            "call", "sim", "contact", "dial", "কল",
            "insta", "instagram", "whatsapp", "wa ", "messenger", "inbox", "ib", "dm", "msg", "message", "send", "patha", "পাঠা", "মেসেজ", "ইনবক্স",
            "youtube", "yt", "play", "search", "video", "vdo", "গান", "ভিডিও", "সার্চ", "চালু",
            "click", "tap", "scroll", "open", "khul", "dhuk", "type", "likh", "খোল", "ঢুক", "ক্লিক"
        )
        return keywords.any { q.contains(it) }
    }

    fun submitClarification(spoken: String): Boolean {
        val d = pendingClarification
        if (d != null && !d.isCompleted) {
            d.complete(spoken)
            return true
        }
        return false
    }

    suspend fun runTask(
        context: Context,
        goal: String,
        askGemini: suspend (String) -> String,
        speak: suspend (String) -> Unit,
        triggerVoiceListen: () -> Unit
    ) {
        val agent = PersonalSecretaryAgent(
            context = context,
            accessibilityServiceProvider = { JarvisAccessibilityService.instance },
            askGeminiPlanner = askGemini,
            speakToBoss = speak,
            listenForBossClarification = {
                val deferred = CompletableDeferred<String?>()
                pendingClarification = deferred
                triggerVoiceListen()
                try {
                    withTimeoutOrNull(18_000L) { deferred.await() }
                } finally {
                    pendingClarification = null
                }
            }
        )
        agent.executeCommand(goal)
    }
}
