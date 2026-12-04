package com.jarvis.assistant.secretary

import android.accessibilityservice.AccessibilityService
import android.content.Context
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

data class SecretaryUiStatus(
    val isActive: Boolean = false,
    val stepText: String = "",
    val waitingForBossReply: Boolean = false
)

class PersonalSecretaryAgent(
    private val context: Context,
    private val accessibilityServiceProvider: () -> AccessibilityService?,
    private val askGeminiPlanner: suspend (prompt: String) -> String,
    private val speakToBoss: suspend (text: String) -> Unit,
    private val listenForBossClarification: suspend () -> String?
) {
    private val callManager = DualSimCallManager(context)
    private val executor = SecretaryActionExecutor(context)

    private val _status = MutableStateFlow(SecretaryUiStatus())
    val status: StateFlow<SecretaryUiStatus> = _status

    @Volatile
    private var cancelled = false

    fun cancelTask() {
        cancelled = true
        _status.value = SecretaryUiStatus(isActive = false, stepText = "CANCELLED BY BOSS")
    }

    suspend fun executeCommand(rawVoiceCommand: String) {
        cancelled = false
        val history = mutableListOf<String>()
        var currentGoal = rawVoiceCommand
        _status.value = SecretaryUiStatus(isActive = true, stepText = "INITIALIZING SECRETARY CORE...")

        for (step in 1..15) {
            if (cancelled) return

            val service = accessibilityServiceProvider()
            val (pkgName, nodes) = UiScreenInspector.captureScreen(service)
            val screenDump = UiScreenInspector.formatForPrompt(pkgName, nodes)

            _status.value = SecretaryUiStatus(isActive = true, stepText = "STEP $step/15 • ANALYZING SCREEN...")

            val plannerPrompt = """
You are ZeeAi, an elite personal secretary on Android. Execute the Boss's goal step-by-step.
BOSS GOAL: "$currentGoal"
COMPLETED STEPS SO FAR: ${if (history.isEmpty()) "None" else history.joinToString(" -> ")}

CURRENT PHONE SCREEN:
$screenDump

AVAILABLE ACTIONS (Respond with STRICT SINGLE-LINE JSON ONLY, no markdown):
1. CALL_CONTACT: {"status":"CONTINUE","action":"CALL_CONTACT","target":"contact name or number","sim":0,"number":"","speech":""}
   (Set sim to 1 for SIM 1, 2 for SIM 2, or 0 if Boss did not specify SIM yet. Use this whenever Boss asks to call someone from contacts!)
2. OPEN_APP: {"status":"CONTINUE","action":"OPEN_APP","target":"Instagram|WhatsApp|YouTube|etc","speech":""}
3. CLICK: {"status":"CONTINUE","action":"CLICK","nodeId":5,"x":500,"y":800,"speech":""}
4. TYPE: {"status":"CONTINUE","action":"TYPE","nodeId":6,"text":"message or search query","submit":true,"speech":""}
   (Set submit=true for YouTube/contact search; set submit=false if you need to click a separate Send button next)
5. SCROLL: {"status":"CONTINUE","action":"SCROLL","target":"DOWN|UP","speech":""}
6. GLOBAL: {"status":"CONTINUE","action":"GLOBAL","target":"BACK|HOME","speech":""}
7. WAIT: {"status":"CONTINUE","action":"WAIT","speech":""}
8. ASK_USER: {"status":"ASK_USER","speech":"Short natural Bangla/English question for Boss"}
   (Use ASK_USER if anything is ambiguous, e.g. missing message text or unclear choice)
9. DONE: {"status":"DONE","speech":"Kore diyechi boss."}
   (Use DONE immediately after sending the DM/WhatsApp message, playing the exact YouTube video, or placing the call!)

JSON RESPONSE:
""".trimIndent()

            val rawReply = askGeminiPlanner(plannerPrompt)
            val json = extractJson(rawReply) ?: run {
                speakToBoss("Boss, screen bujhte ektu somossa hocche, abar bolben?")
                _status.value = SecretaryUiStatus(isActive = false)
                return
            }

            val status = json.optString("status", "DONE").uppercase()
            val action = json.optString("action", "NONE").uppercase()
            val speech = json.optString("speech", "")

            if (status == "DONE") {
                val finalMsg = speech.ifBlank { "Kore diyechi boss." }
                _status.value = SecretaryUiStatus(isActive = false, stepText = "TASK EXECUTED")
                speakToBoss(finalMsg)
                return
            }

            if (status == "ASK_USER") {
                val question = speech.ifBlank { "Boss, ektu clear kore bolben?" }
                _status.value = SecretaryUiStatus(isActive = true, stepText = "ASKING BOSS...", waitingForBossReply = true)
                speakToBoss(question)
                val bossReply = listenForBossClarification()
                if (bossReply.isNullOrBlank()) {
                    _status.value = SecretaryUiStatus(isActive = false)
                    return
                }
                history.add("Asked: '$question' -> Boss replied: '$bossReply'")
                currentGoal = "$currentGoal (Boss clarification: $bossReply)"
                continue
            }

            // Execute step action
            when (action) {
                "CALL_CONTACT" -> {
                    val target = json.optString("target", "")
                    val simInt = json.optInt("sim", 0)
                    val simSlot = if (simInt in 1..2) simInt else null
                    val exactNum = json.optString("number", "").takeIf { it.isNotBlank() }

                    _status.value = SecretaryUiStatus(isActive = true, stepText = "CALLING $target...")
                    when (val callRes = callManager.callContactOrNumber(target, simSlot, exactNum)) {
                        is CallActionResult.Placed -> {
                            _status.value = SecretaryUiStatus(isActive = false, stepText = "CALL PLACED")
                            speakToBoss("${callRes.contactName}-ke ${callRes.simUsed} diye call kore diyechi boss.")
                            return
                        }
                        is CallActionResult.NeedSimSelection -> {
                            val q = "Boss, ${callRes.contactName}-ke kon SIM diye call korbo? SIM 1 (${callRes.sim1Carrier}) naki SIM 2 (${callRes.sim2Carrier})?"
                            _status.value = SecretaryUiStatus(isActive = true, stepText = "SIM 1 OR SIM 2?", waitingForBossReply = true)
                            speakToBoss(q)
                            val reply = listenForBossClarification() ?: run {
                                _status.value = SecretaryUiStatus(isActive = false); return
                            }
                            val chosenSim = if (reply.contains("2") || reply.lowercase().contains("two") || reply.lowercase().contains("dui")) 2 else 1
                            val secondTry = callManager.callContactOrNumber(callRes.contactName, chosenSim, callRes.number)
                            if (secondTry is CallActionResult.Placed) {
                                _status.value = SecretaryUiStatus(isActive = false, stepText = "CALL PLACED")
                                speakToBoss("${secondTry.contactName}-ke ${secondTry.simUsed} diye call kore diyechi boss.")
                                return
                            }
                        }
                        is CallActionResult.AmbiguousContacts -> {
                            val names = callRes.matches.mapIndexed { idx, m -> "${idx + 1}. ${m.name} (${m.typeLabel})" }.joinToString(", ")
                            val q = "Boss, ei name koyekjon ache: $names. Konjonke call korbo?"
                            _status.value = SecretaryUiStatus(isActive = true, stepText = "SELECTING CONTACT...", waitingForBossReply = true)
                            speakToBoss(q)
                            val reply = listenForBossClarification() ?: run {
                                _status.value = SecretaryUiStatus(isActive = false); return
                            }
                            history.add("Multiple contacts found ($names), Boss said: '$reply'")
                            currentGoal = "$currentGoal (Selected contact: $reply)"
                        }
                        is CallActionResult.NotFound -> {
                            _status.value = SecretaryUiStatus(isActive = false)
                            speakToBoss("Boss, contacts-e '${callRes.query}' name kauke khuje pai ni.")
                            return
                        }
                        is CallActionResult.MissingPermission -> {
                            _status.value = SecretaryUiStatus(isActive = false)
                            speakToBoss("Boss, call ar contact permission on kore din.")
                            return
                        }
                        is CallActionResult.Error -> {
                            _status.value = SecretaryUiStatus(isActive = false)
                            speakToBoss("Boss, call dite somossa hoyeche: ${callRes.reason}")
                            return
                        }
                    }
                }
                "OPEN_APP" -> {
                    val app = json.optString("target", "")
                    _status.value = SecretaryUiStatus(isActive = true, stepText = "OPENING $app...")
                    executor.openAppByName(app)
                    history.add("Opened app $app")
                    delay(1800)
                }
                "CLICK" -> {
                    val nodeId = json.optInt("nodeId", -1)
                    val x = json.optInt("x", 0)
                    val y = json.optInt("y", 0)
                    val el = nodes.firstOrNull { it.id == nodeId }
                    _status.value = SecretaryUiStatus(isActive = true, stepText = "TAPPING #${nodeId}...")
                    executor.clickElement(service, el, x, y)
                    history.add("Clicked node #$nodeId (${el?.text ?: el?.contentDesc ?: "$x,$y"})")
                    delay(1500)
                }
                "TYPE" -> {
                    val nodeId = json.optInt("nodeId", -1)
                    val text = json.optString("text", "")
                    val submit = json.optBoolean("submit", false)
                    val el = nodes.firstOrNull { it.id == nodeId } ?: nodes.firstOrNull { it.editable }
                    _status.value = SecretaryUiStatus(isActive = true, stepText = "TYPING TEXT...")
                    executor.typeText(service, el, text, submit)
                    history.add("Typed '$text' (submit=$submit)")
                    delay(1400)
                }
                "SCROLL" -> {
                    val dir = json.optString("target", "DOWN")
                    executor.scrollScreen(service, dir)
                    history.add("Scrolled $dir")
                    delay(1100)
                }
                "GLOBAL" -> {
                    val cmd = json.optString("target", "BACK")
                    executor.performGlobal(service, cmd)
                    history.add("Global $cmd")
                    delay(1000)
                }
                else -> {
                    delay(1400)
                }
            }
        }

        _status.value = SecretaryUiStatus(isActive = false)
        speakToBoss("Boss, kajta purota sesh korte parini, ektu check korun.")
    }

    private fun extractJson(raw: String): JSONObject? {
        return try {
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            if (start >= 0 && end > start) JSONObject(raw.substring(start, end + 1)) else null
        } catch (_: Exception) {
            null
        }
    }
}
