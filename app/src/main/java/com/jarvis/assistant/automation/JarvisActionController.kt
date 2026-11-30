package com.jarvis.assistant.automation

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

object JarvisActionController {
    @Volatile
    var activeService: AccessibilityService? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = "${context.packageName}/.service.JarvisAccessibilityService"
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(":").any { it.equals(expected, ignoreCase = true) }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun makePhoneCall(context: Context, phoneNumber: String, simSlot: Int? = null): Boolean {
        val cleanNumber = phoneNumber.filter { it.isDigit() || it == '+' }
        if (cleanNumber.isEmpty()) {
            Toast.makeText(context, "সঠিক ফোন নম্বর পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            return false
        }

        val uri = Uri.parse("tel:$cleanNumber")
        val callIntent = Intent(Intent.ACTION_CALL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (simSlot != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                val accounts: List<PhoneAccountHandle> = telecomManager?.callCapablePhoneAccounts.orEmpty()
                val targetIndex = simSlot - 1
                if (targetIndex in accounts.indices) {
                    callIntent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, accounts[targetIndex])
                } else if (accounts.isNotEmpty()) {
                    callIntent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, accounts.last())
                }
            } catch (_: Exception) {
                // Fallback to system default SIM selection if restricted by device OEM
            }
        }

        return try {
            context.startActivity(callIntent)
            true
        } catch (_: SecurityException) {
            val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            true
        } catch (_: Exception) {
            Toast.makeText(context, "কল শুরু করা যাচ্ছে না", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun openYouTubeAndSearch(context: Context, query: String, autoPlayHint: Boolean = true) {
        val cleanQuery = query.trim()
        val intent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", cleanQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(cleanQuery))
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(webIntent)
        }
        if (autoPlayHint) {
            mainHandler.postDelayed({
                clickFirstResultIfPresent()
            }, 3500L)
        }
    }

    fun openWhatsAppMessage(context: Context, message: String, contactOrPhone: String = "") {
        val cleanMsg = message.trim()
        val digitsOnly = contactOrPhone.filter { it.isDigit() }
        val intent = if (digitsOnly.isNotEmpty()) {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://wa.me/$digitsOnly?text=" + Uri.encode(cleanMsg))
            ).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_TEXT, cleanMsg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "WhatsApp খোলা যাচ্ছে না", Toast.LENGTH_SHORT).show()
        }
    }

    fun openInstagramApp(context: Context, queryOrMessage: String = "") {
        if (queryOrMessage.isNotBlank()) {
            typeIntoFocusedField(queryOrMessage)
        }
        val launch = context.packageManager.getLaunchIntentForPackage("com.instagram.android")
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            if (queryOrMessage.isNotBlank()) {
                mainHandler.postDelayed({ typeIntoFocusedField(queryOrMessage) }, 1800L)
            }
        } else {
            val uriIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(uriIntent)
        }
    }

    fun searchWeb(context: Context, query: String) {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra("query", query.trim())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val viewIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=" + Uri.encode(query.trim()))
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(viewIntent)
        }
    }

    fun typeIntoFocusedField(text: String, pressSendOrEnter: Boolean = false): Boolean {
        val root = activeService?.rootInActiveWindow ?: return false
        val target = findEditableNode(root) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val typed = target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (typed && pressSendOrEnter) {
            mainHandler.postDelayed({
                clickSendOrSearchButton(root)
            }, 400L)
        }
        return typed
    }

    fun clickSendOrSearchButton(root: AccessibilityNodeInfo? = activeService?.rootInActiveWindow): Boolean {
        if (root == null) return false
        val candidates = listOf("send", "search", "পাঠান", "সার্চ", "भेजें", "खोजें", "بھیجیں", "تلاش")
        return findAndClickByDescOrText(root, candidates)
    }

    private fun clickFirstResultIfPresent() {
        val root = activeService?.rootInActiveWindow ?: return
        val clickable = findFirstClickableVideoLikeNode(root)
        clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun findEditableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable && (node.isFocused || node.isEnabled)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findEditableNode(child)
            if (found != null) return found
        }
        return null
    }

    private fun findAndClickByDescOrText(node: AccessibilityNodeInfo, keywords: List<String>): Boolean {
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        val txt = node.text?.toString()?.lowercase().orEmpty()
        if (node.isClickable && keywords.any { desc.contains(it.lowercase()) || txt.contains(it.lowercase()) }) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findAndClickByDescOrText(child, keywords)) return true
        }
        return false
    }

    private fun findFirstClickableVideoLikeNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val desc = node.contentDescription?.toString().orEmpty()
        if (node.isClickable && desc.length > 12) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFirstClickableVideoLikeNode(child)
            if (found != null) return found
        }
        return null
    }
}
