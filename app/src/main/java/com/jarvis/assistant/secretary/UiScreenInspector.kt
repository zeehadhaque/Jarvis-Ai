package com.jarvis.assistant.secretary

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

data class ScreenElement(
    val id: Int,
    val role: String,
    val text: String,
    val contentDesc: String,
    val clickable: Boolean,
    val editable: Boolean,
    val centerX: Int,
    val centerY: Int,
    val node: AccessibilityNodeInfo
)

object UiScreenInspector {

    fun captureScreen(service: AccessibilityService?): Pair<String, List<ScreenElement>> {
        if (service == null) return Pair("NO_ACCESSIBILITY_SERVICE", emptyList())
        val root = service.rootInActiveWindow ?: return Pair("EMPTY_WINDOW", emptyList())
        val pkgName = root.packageName?.toString() ?: "unknown"
        val elements = mutableListOf<ScreenElement>()
        val bounds = Rect()
        var counter = 1

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 28 || counter > 110) return
            if (node.isVisibleToUser) {
                node.getBoundsInScreen(bounds)
                if (bounds.width() > 4 && bounds.height() > 4) {
                    val text = node.text?.toString()?.trim()?.replace("\n", " ") ?: ""
                    val desc = node.contentDescription?.toString()?.trim()?.replace("\n", " ") ?: ""
                    val isClickable = node.isClickable
                    val isEditable = node.isEditable

                    if (text.isNotEmpty() || desc.isNotEmpty() || isClickable || isEditable) {
                        val simpleClass = node.className?.toString()?.substringAfterLast('.') ?: "View"
                        elements.add(
                            ScreenElement(
                                id = counter++,
                                role = simpleClass,
                                text = text.take(80),
                                contentDesc = desc.take(80),
                                clickable = isClickable,
                                editable = isEditable,
                                centerX = bounds.centerX(),
                                centerY = bounds.centerY(),
                                node = node
                            )
                        )
                    }
                }
            }
            for (i in 0 until node.childCount) {
                traverse(node.getChild(i), depth + 1)
            }
        }

        traverse(root, 0)
        return Pair(pkgName, elements)
    }

    fun formatForPrompt(pkgName: String, elements: List<ScreenElement>): String {
        if (elements.isEmpty()) return "FOREGROUND_APP: $pkgName\nVISIBLE_NODES: none"
        val sb = StringBuilder("FOREGROUND_APP: $pkgName\nVISIBLE_NODES:\n")
        for (el in elements) {
            sb.append("[id=${el.id}] ${el.role}")
            if (el.text.isNotEmpty()) sb.append(" text=\"${el.text}\"")
            if (el.contentDesc.isNotEmpty()) sb.append(" desc=\"${el.contentDesc}\"")
            if (el.clickable) sb.append(" [CLICKABLE]")
            if (el.editable) sb.append(" [EDITABLE]")
            sb.append(" @(${el.centerX},${el.centerY})\n")
        }
        return sb.toString()
    }
}
