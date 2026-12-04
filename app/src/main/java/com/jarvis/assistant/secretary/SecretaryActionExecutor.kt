package com.jarvis.assistant.secretary

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo

class SecretaryActionExecutor(private val context: Context) {

    fun openAppByName(spokenName: String): Boolean {
        val query = spokenName.trim().lowercase()
        val aliases = mapOf(
            "insta" to "instagram",
            "ig" to "instagram",
            "wa" to "whatsapp",
            "whats app" to "whatsapp",
            "yt" to "youtube",
            "you tube" to "youtube",
            "fb" to "facebook",
            "msg" to "messenger",
            "contact" to "contacts",
            "phone" to "phone",
            "dialer" to "phone"
        )
        val resolved = aliases[query] ?: query

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val matched = apps.firstOrNull {
            val label = it.loadLabel(pm).toString().lowercase()
            label == resolved || label.contains(resolved) || resolved.contains(label)
        } ?: return false

        val launchIntent = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        } ?: return false

        context.startActivity(launchIntent)
        return true
    }

    fun clickElement(service: AccessibilityService?, element: ScreenElement?, fallbackX: Int, fallbackY: Int): Boolean {
        if (element != null) {
            var current: AccessibilityNodeInfo? = element.node
            var depth = 0
            while (current != null && depth < 6) {
                if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
                current = current.parent
                depth++
            }
            return dispatchTap(service, element.centerX, element.centerY)
        }
        if (fallbackX > 0 && fallbackY > 0) {
            return dispatchTap(service, fallbackX, fallbackY)
        }
        return false
    }

    fun typeText(service: AccessibilityService?, element: ScreenElement?, textToType: String, submit: Boolean): Boolean {
        val targetNode = element?.node ?: service?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (targetNode != null) {
            targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, textToType)
            }
            var typed = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (!typed) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("ZeeAiInput", textToType))
                typed = targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            }
            if (submit) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    targetNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                }
            }
            return typed
        }
        return false
    }

    fun scrollScreen(service: AccessibilityService?, direction: String): Boolean {
        if (service == null) return false
        val dm = context.resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val startY: Float
        val endY: Float
        if (direction.equals("DOWN", ignoreCase = true) || direction.equals("UP_SWIPE", ignoreCase = true)) {
            startY = dm.heightPixels * 0.75f
            endY = dm.heightPixels * 0.28f
        } else {
            startY = dm.heightPixels * 0.30f
            endY = dm.heightPixels * 0.75f
        }
        val path = Path().apply {
            moveTo(cx, startY)
            lineTo(cx, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        return service.dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun performGlobal(service: AccessibilityService?, command: String): Boolean {
        if (service == null) return false
        return when (command.uppercase()) {
            "BACK" -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            "HOME" -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            "RECENTS" -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
            else -> false
        }
    }

    fun dispatchTap(service: AccessibilityService?, x: Int, y: Int): Boolean {
        if (service == null || x <= 0 || y <= 0) return false
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        return service.dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }
}
