package com.jarvis.assistant.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONObject

class JarvisAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    fun getScreenSummary(): String {
        val root = rootInActiveWindow ?: return "No active screen"
        val items = LinkedHashSet<String>()
        collectScreenLabels(root, items, 0)
        return items.take(35).joinToString(" | ").ifBlank { "Empty screen" }
    }

    private fun collectScreenLabels(
        node: AccessibilityNodeInfo,
        out: LinkedHashSet<String>,
        depth: Int
    ) {
        if (depth > 14 || out.size >= 35) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (text.isNotBlank() && text.length <= 45) out.add(text)
        else if (desc.isNotBlank() && desc.length <= 45) out.add(desc)
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectScreenLabels(child, out, depth + 1)
        }
    }

    fun executeScreenAction(action: JSONObject, onComplete: (ActionExecutionResult) -> Unit) {
        val runOnMain = Runnable {
            val type = action.optString("type").trim().uppercase()
            val result = when (type) {
                "HOME" -> {
                    val ok = performGlobalAction(GLOBAL_ACTION_HOME)
                    ActionExecutionResult(ok, "HOME", if (ok) "হোম স্ক্রিনে যাওয়া হয়েছে।" else "হোম অ্যাকশন ব্যর্থ হয়েছে।")
                }
                "BACK" -> {
                    val ok = performGlobalAction(GLOBAL_ACTION_BACK)
                    ActionExecutionResult(ok, "BACK", if (ok) "পেছনে ফেরা হয়েছে।" else "ব্যাক অ্যাকশন ব্যর্থ হয়েছে।")
                }
                "RECENTS" -> {
                    val ok = performGlobalAction(GLOBAL_ACTION_RECENTS)
                    ActionExecutionResult(ok, "RECENTS", if (ok) "রিসেন্ট অ্যাপস খোলা হয়েছে।" else "রিসেন্টস খোলা যায়নি।")
                }
                "NOTIFICATIONS" -> {
                    val ok = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                    ActionExecutionResult(ok, "NOTIFICATIONS", if (ok) "নোটিফিকেশন প্যানেল নামানো হয়েছে।" else "নোটিফিকেশন নামানো যায়নি।")
                }
                "QUICK_SETTINGS" -> {
                    val ok = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
                    ActionExecutionResult(ok, "QUICK_SETTINGS", if (ok) "কুইক সেটিংস খোলা হয়েছে।" else "কুইক সেটিংস খোলা যায়নি।")
                }
                "LOCK_SCREEN" -> {
                    val ok = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                    } else false
                    ActionExecutionResult(ok, "LOCK_SCREEN", if (ok) "স্ক্রিন লক করা হয়েছে।" else "স্ক্রিন লক করা যায়নি।")
                }
                "SCROLL" -> {
                    val dir = action.optString("direction", "DOWN").trim().uppercase()
                    val ok = when (dir) {
                        "LEFT" -> dispatchHorizontalSwipe(swipeLeft = true)
                        "RIGHT" -> dispatchHorizontalSwipe(swipeLeft = false)
                        "UP" -> performScroll(scrollUp = true)
                        else -> performScroll(scrollUp = false)
                    }
                    ActionExecutionResult(ok, "SCROLL", if (ok) "$dir দিকে স্ক্রল করা হয়েছে।" else "স্ক্রল করা যায়নি।")
                }
                "CLICK_TEXT" -> {
                    val target = action.optString("target").trim()
                    val ok = clickNodeByText(rootInActiveWindow, target)
                    ActionExecutionResult(
                        ok,
                        "CLICK_TEXT",
                        if (ok) "\"$target\"-এ ক্লিক করা হয়েছে।" else "\"$target\" স্ক্রিনে খুঁজে পাওয়া যায়নি।"
                    )
                }
                "TYPE_TEXT" -> {
                    val text = action.optString("text").trim()
                    val submit = action.optBoolean("submit", true)
                    val ok = typeTextIntoActiveField(rootInActiveWindow, text, submit)
                    ActionExecutionResult(
                        ok,
                        "TYPE_TEXT",
                        if (ok) "\"$text\" লেখা হয়েছে।" else "টেক্সট লেখার বক্স খুঁজে পাওয়া যায়নি।"
                    )
                }
                "TAP_XY" -> {
                    val xPercent = action.optDouble("x_percent", 50.0).toFloat().coerceIn(1f, 99f)
                    val yPercent = action.optDouble("y_percent", 50.0).toFloat().coerceIn(1f, 99f)
                    val ok = dispatchTapPercent(xPercent, yPercent)
                    ActionExecutionResult(ok, "TAP_XY", if (ok) "স্ক্রিনে ট্যাপ করা হয়েছে।" else "ট্যাপ করা যায়নি।")
                }
                else -> ActionExecutionResult(false, type, "অসমর্থিত স্ক্রিন অ্যাকশন: $type")
            }
            onComplete(result)
        }

        if (Looper.myLooper() == Looper.getMainLooper()) {
            runOnMain.run()
        } else {
            mainHandler.post(runOnMain)
        }
    }

    private fun typeTextIntoActiveField(
        root: AccessibilityNodeInfo?,
        text: String,
        submit: Boolean
    ): Boolean {
        if (root == null || text.isEmpty()) return false
        val targetField = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findEditableNode(root)
            ?: return false

        targetField.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        targetField.performAction(AccessibilityNodeInfo.ACTION_FOCUS)

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val typed = targetField.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

        if (typed && submit) {
            mainHandler.postDelayed({
                val currentRoot = rootInActiveWindow
                clickNodeByText(currentRoot, "Send") ||
                    clickNodeByText(currentRoot, "Search") ||
                    clickNodeByText(currentRoot, "পাঠান") ||
                    clickNodeByText(currentRoot, "খুঁজুন")
            }, 450L)
        }
        return typed
    }

    private fun findEditableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable && node.isEnabled) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findEditableNode(child)
            if (found != null) return found
        }
        return null
    }

    private fun performScroll(scrollUp: Boolean): Boolean {
        val root = rootInActiveWindow
        val scrollAction = if (scrollUp) {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        }

        val scrollableNode = root?.let { findScrollableNode(it, scrollAction) }
        if (scrollableNode != null && scrollableNode.performAction(scrollAction)) {
            return true
        }
        return dispatchSwipeGesture(scrollUp)
    }

    private fun findScrollableNode(
        node: AccessibilityNodeInfo,
        targetAction: Int
    ): AccessibilityNodeInfo? {
        if (node.isScrollable && node.actionList.any { it.id == targetAction }) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findScrollableNode(child, targetAction)
            if (found != null) return found
        }
        return null
    }

    private fun dispatchSwipeGesture(scrollUp: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val startY = if (scrollUp) metrics.heightPixels * 0.30f else metrics.heightPixels * 0.72f
        val endY = if (scrollUp) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.30f

        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 300L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun dispatchHorizontalSwipe(swipeLeft: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val centerY = metrics.heightPixels / 2f
        val startX = if (swipeLeft) metrics.widthPixels * 0.80f else metrics.widthPixels * 0.20f
        val endX = if (swipeLeft) metrics.widthPixels * 0.20f else metrics.widthPixels * 0.80f

        val path = Path().apply {
            moveTo(startX, centerY)
            lineTo(endX, centerY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun dispatchTapPercent(xPercent: Float, yPercent: Float): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * (xPercent / 100f)
        val y = metrics.heightPixels * (yPercent / 100f)
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun clickNodeByText(root: AccessibilityNodeInfo?, target: String): Boolean {
        if (root == null || target.isEmpty()) return false

        val directMatches = root.findAccessibilityNodeInfosByText(target).orEmpty()
        for (item in directMatches) {
            if (clickSelfOrAncestor(item)) return true
        }

        val fallbackNode = findNodeByTextOrDescription(root, target)
        return fallbackNode != null && clickSelfOrAncestor(fallbackNode)
    }

    private fun findNodeByTextOrDescription(
        node: AccessibilityNodeInfo,
        target: String
    ): AccessibilityNodeInfo? {
        val text = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        if (text.contains(target, ignoreCase = true) || desc.contains(target, ignoreCase = true)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findNodeByTextOrDescription(child, target)
            if (match != null) return match
        }
        return null
    }

    private fun clickSelfOrAncestor(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 7) {
            if (current.isClickable && current.isEnabled) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
            depth++
        }
        return false
    }

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
            private set

        fun isServiceEnabled(context: Context): Boolean {
            if (instance != null) return true
            val expectedComponent = ComponentName(context, JarvisAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            return enabledServices.split(':')
                .mapNotNull { ComponentName.unflattenFromString(it) }
                .any { it == expectedComponent }
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
