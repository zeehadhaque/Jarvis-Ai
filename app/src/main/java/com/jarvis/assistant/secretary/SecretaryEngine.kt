package com.jarvis.assistant.secretary

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

data class ScreenElement(
    val id: Int, val role: String, val text: String, val desc: String,
    val clickable: Boolean, val editable: Boolean, val cx: Int, val cy: Int,
    val node: AccessibilityNodeInfo
)

data class SecretaryUiStatus(val isActive: Boolean = false, val stepText: String = "", val waitingReply: Boolean = false)

object UiScreenInspector {
    fun capture(service: AccessibilityService?): Pair<String, List<ScreenElement>> {
        val root = service?.rootInActiveWindow ?: return Pair("EMPTY", emptyList())
        val out = mutableListOf<ScreenElement>()
        val rect = Rect()
        var id = 1
        fun walk(n: AccessibilityNodeInfo?, d: Int) {
            if (n == null || d > 26 || id > 100) return
            if (n.isVisibleToUser) {
                n.getBoundsInScreen(rect)
                val t = n.text?.toString()?.trim()?.replace("\n", " ") ?: ""
                val desc = n.contentDescription?.toString()?.trim()?.replace("\n", " ") ?: ""
                if (rect.width() > 4 && rect.height() > 4 && (t.isNotEmpty() || desc.isNotEmpty() || n.isClickable || n.isEditable)) {
                    out.add(ScreenElement(id++, n.className?.toString()?.substringAfterLast('.') ?: "View", t.take(70), desc.take(70), n.isClickable, n.isEditable, rect.centerX(), rect.centerY(), n))
                }
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), d + 1)
        }
        walk(root, 0)
        return Pair(root.packageName?.toString() ?: "unknown", out)
    }

    fun dump(pkg: String, list: List<ScreenElement>): String =
        "APP: $pkg\n" + list.joinToString("\n") { "[id=${it.id}] ${it.role} t=\"${it.text}\" d=\"${it.desc}\" click=${it.clickable} edit=${it.editable} @(${it.cx},${it.cy})" }
}

class SecretaryActionExecutor(private val context: Context) {
    fun openApp(name: String): Boolean {
        val q = name.trim().lowercase()
        val alias = mapOf("insta" to "instagram", "ig" to "instagram", "wa" to "whatsapp", "yt" to "youtube", "fb" to "facebook", "msg" to "messenger", "contact" to "contacts")
        val target = alias[q] ?: q
        val pm = context.packageManager
        val match = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .firstOrNull { val l = it.loadLabel(pm).toString().lowercase(); l == target || l.contains(target) } ?: return false
        context.startActivity(pm.getLaunchIntentForPackage(match.activityInfo.packageName)?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) } ?: return false)
        return true
    }

    fun click(service: AccessibilityService?, el: ScreenElement?, x: Int, y: Int): Boolean {
        var cur = el?.node
        repeat(5) { if (cur?.isClickable == true && cur!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true; cur = cur?.parent }
        val tx = el?.cx ?: x; val ty = el?.cy ?: y
        if (service == null || tx <= 0 || ty <= 0) return false
        val p = Path().apply { moveTo(tx.toFloat(), ty.toFloat()) }
        return service.dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0L, 65L)).build(), null, null)
    }

    fun type(service: AccessibilityService?, el: ScreenElement?, text: String, submit: Boolean): Boolean {
        val node = el?.node ?: service?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) })
        if (!ok) {
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("ZeeAi", text))
            node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }
        if (submit && Build.VERSION.SDK_INT >= 30) node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        return true
    }

    fun scroll(service: AccessibilityService?, dir: String) {
        if (service == null) return
        val dm = context.resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val (y1, y2) = if (dir.equals("UP", true)) dm.heightPixels * 0.3f to dm.heightPixels * 0.75f else dm.heightPixels * 0.75f to dm.heightPixels * 0.28f
        val p = Path().apply { moveTo(cx, y1); lineTo(cx, y2) }
        service.dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0L, 260L)).build(), null, null)
    }
}

class PersonalSecretaryAgent(
    private val context: Context,
    private val serviceProvider: () -> AccessibilityService?,
    private val askGemini: suspend (String) -> String,
    private val speak: suspend (String) -> Unit,
    private val listenReply: suspend () -> String?
) {
    private val callMgr = DualSimCallManager(context)
    private val exec = SecretaryActionExecutor(context)
    private val _status = MutableStateFlow(SecretaryUiStatus())
    val status: StateFlow<SecretaryUiStatus> = _status
    @Volatile private var cancelled = false

    fun cancel() { cancelled = true; _status.value = SecretaryUiStatus(false, "CANCELLED") }

    suspend fun executeCommand(goalInput: String) {
        cancelled = false
        var goal = goalInput
        val history = mutableListOf<String>()
        for (step in 1..15) {
            if (cancelled) return
            val svc = serviceProvider()
            val (pkg, nodes) = UiScreenInspector.capture(svc)
            _status.value = SecretaryUiStatus(true, "STEP $step/15 • READING SCREEN")
            val prompt = """
You are ZeeAi Personal Secretary on Android. Goal: "$goal"
History: ${history.joinToString(" -> ")}
Screen:\n${UiScreenInspector.dump(pkg, nodes)}
Reply STRICT SINGLE-LINE JSON ONLY:
- Call contact: {"status":"CONTINUE","action":"CALL","target":"name/num","sim":0,"number":"","speech":""} (sim: 1, 2, or 0 if unspecified)
- Open app: {"status":"CONTINUE","action":"OPEN_APP","target":"Instagram|WhatsApp|YouTube|etc","speech":""}
- Click: {"status":"CONTINUE","action":"CLICK","nodeId":5,"x":0,"y":0,"speech":""}
- Type: {"status":"CONTINUE","action":"TYPE","nodeId":6,"text":"...","submit":true,"speech":""}
- Scroll: {"status":"CONTINUE","action":"SCROLL","target":"DOWN|UP","speech":""}
- Ask Boss: {"status":"ASK_USER","speech":"Short Bangla/English question"}
- Done: {"status":"DONE","speech":"Kore diyechi boss."}
""".trimIndent()
            val json = try {
                val r = askGemini(prompt)
                JSONObject(r.substring(r.indexOf('{'), r.lastIndexOf('}') + 1))
            } catch (_: Exception) { _status.value = SecretaryUiStatus(false); speak("Boss, screen bujhte somossa hocche."); return }

            val st = json.optString("status", "DONE").uppercase()
            val act = json.optString("action", "").uppercase()
            val sp = json.optString("speech", "")

            if (st == "DONE") { _status.value = SecretaryUiStatus(false, "DONE"); speak(sp.ifBlank { "Kore diyechi boss." }); return }
            if (st == "ASK_USER") {
                _status.value = SecretaryUiStatus(true, "ASKING BOSS...", true)
                speak(sp.ifBlank { "Boss, ektu clear bolben?" })
                val ans = listenReply() ?: run { _status.value = SecretaryUiStatus(false); return }
                history.add("Asked '$sp' -> '$ans'"); goal = "$goal ($ans)"; continue
            }
            when (act) {
                "CALL" -> {
                    val t = json.optString("target"); val s = json.optInt("sim", 0).takeIf { it in 1..2 }
                    when (val res = callMgr.callContactOrNumber(t, s, json.optString("number").ifBlank { null })) {
                        is CallActionResult.Placed -> { _status.value = SecretaryUiStatus(false); speak("${res.contactName}-ke ${res.simUsed} diye call kore diyechi boss."); return }
                        is CallActionResult.NeedSimSelection -> {
                            _status.value = SecretaryUiStatus(true, "SIM 1 OR 2?", true)
                            speak("Boss, ${res.contactName}-ke SIM 1 (${res.sim1}) naki SIM 2 (${res.sim2}) diye call korbo?")
                            val r = listenReply() ?: run { _status.value = SecretaryUiStatus(false); return }
                            val chosen = if (r.contains("2") || r.lowercase().contains("dui")) 2 else 1
                            val p2 = callMgr.callContactOrNumber(res.contactName, chosen, res.number)
                            _status.value = SecretaryUiStatus(false)
                            if (p2 is CallActionResult.Placed) speak("${p2.contactName}-ke ${p2.simUsed} diye call kore diyechi boss.")
                            return
                        }
                        is CallActionResult.AmbiguousContacts -> {
                            val opts = res.matches.joinToString(", ") { it.name }
                            _status.value = SecretaryUiStatus(true, "WHICH CONTACT?", true)
                            speak("Boss, $opts — konjonke call korbo?")
                            val r = listenReply() ?: run { _status.value = SecretaryUiStatus(false); return }
                            goal = "$goal (Selected: $r)"
                        }
                        is CallActionResult.NotFound -> { _status.value = SecretaryUiStatus(false); speak("Boss, contacts-e $t khuje pai ni."); return }
                        is CallActionResult.Error -> { _status.value = SecretaryUiStatus(false); speak("Boss, ${res.reason}"); return }
                    }
                }
                "OPEN_APP" -> { exec.openApp(json.optString("target")); history.add("Opened ${json.optString("target")}"); delay(1800) }
                "CLICK" -> { val id = json.optInt("nodeId", -1); exec.click(svc, nodes.firstOrNull { it.id == id }, json.optInt("x"), json.optInt("y")); history.add("Click #$id"); delay(1500) }
                "TYPE" -> { val id = json.optInt("nodeId", -1); exec.type(svc, nodes.firstOrNull { it.id == id } ?: nodes.firstOrNull { it.editable }, json.optString("text"), json.optBoolean("submit")); history.add("Typed"); delay(1400) }
                "SCROLL" -> { exec.scroll(svc, json.optString("target", "DOWN")); delay(1100) }
                else -> delay(1200)
            }
        }
        _status.value = SecretaryUiStatus(false)
    }
}
