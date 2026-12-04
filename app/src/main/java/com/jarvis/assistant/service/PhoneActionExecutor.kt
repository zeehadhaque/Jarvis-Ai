package com.jarvis.assistant.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import java.net.URLEncoder
import org.json.JSONObject

data class ActionExecutionResult(
    val success: Boolean,
    val actionType: String,
    val message: String,
    val requiresAccessibility: Boolean = false
)

object PhoneActionExecutor {

    private val mainHandler = Handler(Looper.getMainLooper())

    fun execute(
        context: Context,
        action: JSONObject,
        onComplete: (ActionExecutionResult) -> Unit
    ) {
        val type = action.optString("type").trim().uppercase()
        when (type) {
            "OPEN_APP" -> {
                val target = action.optString("package_or_name").trim()
                onComplete(launchAppByName(context, target))
            }
            "CALL" -> {
                val target = action.optString("number").ifBlank { action.optString("contact") }.trim()
                val simSlot = action.optInt("sim", 0)
                onComplete(makePhoneCall(context, target, simSlot))
            }
            "YOUTUBE_PLAY" -> {
                val query = action.optString("query").trim()
                onComplete(playOnYouTube(context, query))
            }
            "WHATSAPP_SEND" -> {
                val contact = action.optString("contact").trim()
                val message = action.optString("message").trim()
                onComplete(sendWhatsAppMessage(context, contact, message))
            }
            "OPEN_SETTINGS" -> {
                val section = action.optString("section").trim().uppercase()
                onComplete(openSystemSettings(context, section))
            }
            "TORCH" -> {
                val state = action.optString("state").trim().uppercase()
                onComplete(toggleTorch(context, turnOn = state != "OFF"))
            }
            "HOME", "BACK", "RECENTS", "NOTIFICATIONS", "QUICK_SETTINGS", "LOCK_SCREEN",
            "SCROLL", "CLICK_TEXT", "TYPE_TEXT", "TAP_XY" -> {
                val service = JarvisAccessibilityService.instance
                if (service == null) {
                    onComplete(
                        ActionExecutionResult(
                            success = false,
                            actionType = type,
                            message = "এই কমান্ডটি ($type) চালাতে Settings থেকে Accessibility Service চালু করুন।",
                            requiresAccessibility = true
                        )
                    )
                } else {
                    service.executeScreenAction(action, onComplete)
                }
            }
            else -> {
                onComplete(
                    ActionExecutionResult(
                        success = false,
                        actionType = type.ifEmpty { "UNKNOWN" },
                        message = "অজানা কমান্ড: $type"
                    )
                )
            }
        }
    }

    private fun launchAppByName(context: Context, query: String): ActionExecutionResult {
        if (query.isEmpty()) {
            return ActionExecutionResult(false, "OPEN_APP", "অ্যাপের নাম পাওয়া যায়নি।")
        }

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val launchableApps: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val match = launchableApps.firstOrNull {
            it.activityInfo.packageName.equals(query, ignoreCase = true)
        } ?: launchableApps.firstOrNull {
            it.loadLabel(pm).toString().equals(query, ignoreCase = true)
        } ?: launchableApps.firstOrNull {
            it.loadLabel(pm).toString().contains(query, ignoreCase = true)
        } ?: launchableApps.firstOrNull {
            val label = it.loadLabel(pm).toString()
            label.isNotBlank() && query.contains(label, ignoreCase = true)
        }

        if (match == null) {
            return ActionExecutionResult(false, "OPEN_APP", "\"$query\" অ্যাপটি ফোনে খুঁজে পাওয়া যায়নি।")
        }

        val pkgName = match.activityInfo.packageName
        val appLabel = match.loadLabel(pm).toString()
        val launchIntent = pm.getLaunchIntentForPackage(pkgName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return ActionExecutionResult(false, "OPEN_APP", "$appLabel ওপেন করা যায়নি।")

        return try {
            context.startActivity(launchIntent)
            ActionExecutionResult(true, "OPEN_APP", "$appLabel ওপেন করা হয়েছে।")
        } catch (e: Exception) {
            ActionExecutionResult(false, "OPEN_APP", "$appLabel ওপেন করতে ব্যর্থ: ${e.localizedMessage}")
        }
    }

    private fun lookupContactNumber(context: Context, nameQuery: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return null

        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val displayName = cursor.getString(nameIdx).orEmpty()
                val phone = cursor.getString(numIdx).orEmpty()
                if (displayName.contains(nameQuery, ignoreCase = true) && phone.isNotBlank()) {
                    return phone
                }
            }
        }
        return null
    }

    private fun makePhoneCall(context: Context, target: String, simSlot: Int): ActionExecutionResult {
        val resolvedRaw = if (target.any { it.isLetter() }) {
            lookupContactNumber(context, target) ?: target
        } else {
            target
        }

        val cleanedNumber = resolvedRaw.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleanedNumber.isEmpty()) {
            return ActionExecutionResult(false, "CALL", "\"$target\" নম্বর বা কন্টাক্ট পাওয়া যায়নি।")
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intentAction = if (hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(intentAction, Uri.parse("tel:${Uri.encode(cleanedNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (simSlot == 1 || simSlot == 2) {
                val index = simSlot - 1
                putExtra("com.android.phone.force.slot", true)
                putExtra("Cdma_Supp", true)
                putExtra("simSlot", index)
                putExtra("slot", index)
                putExtra("slot_id", index)
                putExtra("com.android.phone.extra.slot", index)
                try {
                    val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                    val accounts = telecom?.callCapablePhoneAccounts.orEmpty()
                    if (index < accounts.size) {
                        putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, accounts[index])
                    }
                } catch (_: SecurityException) {
                }
            }
        }

        return try {
            context.startActivity(intent)
            val simLabel = if (simSlot in 1..2) " (SIM $simSlot)" else ""
            ActionExecutionResult(true, "CALL", "$target$simLabel-এ কল করা হচ্ছে।")
        } catch (e: Exception) {
            ActionExecutionResult(false, "CALL", "কল শুরু করা যায়নি: ${e.localizedMessage}")
        }
    }

    private fun playOnYouTube(context: Context, query: String): ActionExecutionResult {
        if (query.isEmpty()) return launchAppByName(context, "YouTube")
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
                setPackage("com.google.android.youtube")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            mainHandler.postDelayed({
                JarvisAccessibilityService.instance?.executeScreenAction(
                    JSONObject().put("type", "TAP_XY").put("x_percent", 45.0).put("y_percent", 32.0)
                ) {}
            }, 2400L)
            ActionExecutionResult(true, "YOUTUBE_PLAY", "ইউটিউবে \"$query\" চালানো হচ্ছে।")
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=${URLEncoder.encode(query, "UTF-8")}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(webIntent)
            ActionExecutionResult(true, "YOUTUBE_PLAY", "ইউটিউবে \"$query\" খোলা হয়েছে।")
        }
    }

    private fun sendWhatsAppMessage(context: Context, contact: String, message: String): ActionExecutionResult {
        val rawNumber = if (contact.any { it.isLetter() }) {
            lookupContactNumber(context, contact).orEmpty()
        } else {
            contact
        }
        var digits = rawNumber.filter { it.isDigit() }
        if (digits.startsWith("01") && digits.length == 11) {
            digits = "88$digits"
        }

        return try {
            val uri = if (digits.isNotBlank()) {
                Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=${URLEncoder.encode(message, "UTF-8")}")
            } else {
                Uri.parse("https://api.whatsapp.com/send?text=${URLEncoder.encode(message, "UTF-8")}")
            }
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)

            mainHandler.postDelayed({
                JarvisAccessibilityService.instance?.executeScreenAction(
                    JSONObject().put("type", "CLICK_TEXT").put("target", "Send")
                ) {}
            }, 2200L)

            ActionExecutionResult(true, "WHATSAPP_SEND", "$contact-কে হোয়াটসঅ্যাপ মেসেজ পাঠানো হচ্ছে।")
        } catch (e: Exception) {
            ActionExecutionResult(false, "WHATSAPP_SEND", "হোয়াটসঅ্যাপ খোলা যায়নি: ${e.localizedMessage}")
        }
    }

    private fun openSystemSettings(context: Context, section: String): ActionExecutionResult {
        val action = when (section) {
            "WIFI" -> Settings.ACTION_WIFI_SETTINGS
            "BLUETOOTH" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "DISPLAY" -> Settings.ACTION_DISPLAY_SETTINGS
            "SOUND" -> Settings.ACTION_SOUND_SETTINGS
            "BATTERY" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return try {
            context.startActivity(Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
            ActionExecutionResult(true, "OPEN_SETTINGS", "$section সেটিংস খোলা হয়েছে।")
        } catch (e: Exception) {
            ActionExecutionResult(false, "OPEN_SETTINGS", "সেটিংস খোলা যায়নি: ${e.localizedMessage}")
        }
    }

    private fun toggleTorch(context: Context, turnOn: Boolean): ActionExecutionResult {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return ActionExecutionResult(false, "TORCH", "CameraManager পাওয়া যায়নি।")

        return try {
            val cameraId = findFlashCameraId(cameraManager)
                ?: return ActionExecutionResult(false, "TORCH", "এই ডিভাইসে ফ্ল্যাশলাইট পাওয়া যায়নি।")

            cameraManager.setTorchMode(cameraId, turnOn)
            val status = if (turnOn) "অন" else "অফ"
            ActionExecutionResult(true, "TORCH", "ফ্ল্যাশলাইট $status করা হয়েছে।")
        } catch (e: Exception) {
            ActionExecutionResult(false, "TORCH", "ফ্ল্যাশলাইট পরিবর্তন করা যায়নি: ${e.localizedMessage}")
        }
    }

    private fun findFlashCameraId(cameraManager: CameraManager): String? {
        var fallbackId: String? = null
        for (id in cameraManager.cameraIdList) {
            val chars = cameraManager.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            if (!hasFlash) continue
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            if (facing == CameraCharacteristics.LENS_FACING_BACK) return id
            if (fallbackId == null) fallbackId = id
        }
        return fallbackId
    }
}
