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
import androidx.core.content.ContextCompat
import org.json.JSONObject

data class ActionExecutionResult(
    val success: Boolean,
    val actionType: String,
    val message: String,
    val requiresAccessibility: Boolean = false
)

object PhoneActionExecutor {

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
                val number = action.optString("number").trim()
                onComplete(makePhoneCall(context, number))
            }
            "TORCH" -> {
                val state = action.optString("state").trim().uppercase()
                onComplete(toggleTorch(context, turnOn = state != "OFF"))
            }
            "HOME", "BACK", "SCROLL", "CLICK_TEXT" -> {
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

        // Priority: exact package -> exact label -> label contains query -> query contains label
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

    private fun makePhoneCall(context: Context, rawNumber: String): ActionExecutionResult {
        val cleanedNumber = rawNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleanedNumber.isEmpty()) {
            return ActionExecutionResult(false, "CALL", "সঠিক ফোন নম্বর পাওয়া যায়নি।")
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intentAction = if (hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(intentAction, Uri.parse("tel:$cleanedNumber")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            if (hasCallPermission) {
                ActionExecutionResult(true, "CALL", "$cleanedNumber নম্বরে কল করা হচ্ছে।")
            } else {
                ActionExecutionResult(
                    true,
                    "CALL",
                    "CALL_PHONE পারমিশন না থাকায় ডায়ালারে $cleanedNumber খোলা হয়েছে।"
                )
            }
        } catch (e: Exception) {
            ActionExecutionResult(false, "CALL", "কল শুরু করা যায়নি: ${e.localizedMessage}")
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
            if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                return id
            }
            if (fallbackId == null) {
                fallbackId = id
            }
        }
        return fallbackId
    }
}
