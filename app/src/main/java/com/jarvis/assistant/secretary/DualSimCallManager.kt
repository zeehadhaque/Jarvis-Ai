package com.jarvis.assistant.secretary

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

data class ContactMatch(val name: String, val number: String, val typeLabel: String)

sealed class CallActionResult {
    data class Placed(val contactName: String, val number: String, val simUsed: String) : CallActionResult()
    data class NeedSimSelection(val contactName: String, val number: String, val sim1: String, val sim2: String) : CallActionResult()
    data class AmbiguousContacts(val query: String, val matches: List<ContactMatch>) : CallActionResult()
    data class NotFound(val query: String) : CallActionResult()
    data class Error(val reason: String) : CallActionResult()
}

class DualSimCallManager(private val context: Context) {
    fun findContacts(query: String): List<ContactMatch> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return emptyList()
        val q = query.trim().lowercase()
        val digits = q.replace(Regex("[^0-9+]"), "")
        if (digits.count { it.isDigit() } >= 6) return listOf(ContactMatch(digits, digits, "Direct"))
        val out = LinkedHashMap<String, ContactMatch>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0)?.trim() ?: continue
                val num = c.getString(1)?.replace(Regex("[\s\-()]"), "") ?: continue
                if (name.lowercase().contains(q) || q.contains(name.lowercase())) {
                    out.putIfAbsent("${name.lowercase()}_$num", ContactMatch(name, num, "Mobile"))
                }
            }
        }
        return out.values.toList()
    }

    @SuppressLint("MissingPermission")
    fun getSimHandles(): Map<Int, Pair<PhoneAccountHandle, String>> {
        val map = mutableMapOf<Int, Pair<PhoneAccountHandle, String>>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return map
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return map
        val subMgr = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
        val subs = subMgr?.activeSubscriptionInfoList ?: emptyList()
        telecom.callCapablePhoneAccounts.forEachIndexed { idx, handle ->
            val sub = subs.firstOrNull { handle.id.contains(it.subscriptionId.toString()) } ?: subs.getOrNull(idx)
            val slot = (sub?.simSlotIndex ?: idx) + 1
            map[slot] = Pair(handle, sub?.carrierName?.toString()?.ifBlank { "SIM $slot" } ?: "SIM $slot")
        }
        return map
    }

    @SuppressLint("MissingPermission")
    fun callContactOrNumber(target: String, simSlot: Int? = null, exactNumber: String? = null): CallActionResult {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            return CallActionResult.Error("CALL_PHONE permission missing")
        }
        val match = if (!exactNumber.isNullOrBlank()) ContactMatch(target, exactNumber, "Mobile") else {
            val list = findContacts(target)
            when {
                list.isEmpty() -> return CallActionResult.NotFound(target)
                list.size > 1 -> list.firstOrNull { it.name.equals(target.trim(), true) } ?: return CallActionResult.AmbiguousContacts(target, list.take(5))
                else -> list.first()
            }
        }
        val sims = getSimHandles()
        if (simSlot == null && sims.size >= 2) {
            return CallActionResult.NeedSimSelection(match.name, match.number, sims[1]?.second ?: "SIM 1", sims[2]?.second ?: "SIM 2")
        }
        val slot = simSlot ?: 1
        val uri = Uri.fromParts("tel", match.number, null)
        return try {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            val pair = sims[slot]
            if (telecom != null && pair != null) {
                val b = Bundle().apply {
                    putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, pair.first)
                    putInt("com.android.phone.extra.slot", slot - 1)
                }
                telecom.placeCall(uri, b)
                CallActionResult.Placed(match.name, match.number, "SIM $slot (${pair.second})")
            } else {
                context.startActivity(Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra("com.android.phone.extra.slot", slot - 1)
                })
                CallActionResult.Placed(match.name, match.number, "SIM $slot")
            }
        } catch (e: Exception) { CallActionResult.Error(e.message ?: "Call failed") }
    }
}
