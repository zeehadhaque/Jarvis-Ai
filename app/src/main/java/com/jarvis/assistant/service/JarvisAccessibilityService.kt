package com.jarvis.assistant.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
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
                "SCROLL" -> {
                    val dir = action.optString("direction", "DOWN").trim().uppercase()
                    val ok = performScroll(scrollUp = dir == "UP")
                    val dirLabel = if (dir == "UP") "উপরে" else "নিচে"
                    ActionExecutionResult(ok, "SCROLL", if (ok) "$dirLabel স্ক্রল করা হয়েছে।" else "স্ক্রল করা যায়নি।")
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

        // Fallback to a swipe gesture if the active app uses a custom/non-standard scroll container.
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
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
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
        while (current != null && depth < 6) {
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
