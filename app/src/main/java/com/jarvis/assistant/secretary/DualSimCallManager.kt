package com.jarvis.assistant.secretary

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

data class ContactMatch(
    val name: String,
    val number: String,
    val typeLabel: String
)

sealed class CallActionResult {
    data class Placed(val contactName: String, val number: String, val simUsed: String) : CallActionResult()
    data class NeedSimSelection(val contactName: String, val number: String, val sim1Carrier: String, val sim2Carrier: String) : CallActionResult()
    data class AmbiguousContacts(val query: String, val matches: List<ContactMatch>) : CallActionResult()
    data class NotFound(val query: String) : CallActionResult()
    data class MissingPermission(val permission: String) : CallActionResult()
    data class Error(val reason: String) : CallActionResult()
}

class DualSimCallManager(private val context: Context) {

    fun findContacts(query: String): List<ContactMatch> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val cleanQuery = query.trim().lowercase()
        if (cleanQuery.isEmpty()) return emptyList()

        // Direct phone number spoken
        val digitsOnly = cleanQuery.replace(Regex("[^0-9+]"), "")
        if (digitsOnly.length >= 6 && digitsOnly.count { it.isDigit() } >= 6) {
            return listOf(ContactMatch(digitsOnly, digitsOnly, "Direct Number"))
        }

        val results = LinkedHashMap<String, ContactMatch>()
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE
        )

        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)

            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)?.trim() ?: continue
                val rawNum = cursor.getString(numIdx)?.trim() ?: continue
                val normNum = rawNum.replace(Regex("[\s\-()]"), "")
                val nameLower = name.lowercase()

                if (nameLower.contains(cleanQuery) || cleanQuery.contains(nameLower)) {
                    val typeCode = if (typeIdx >= 0) cursor.getInt(typeIdx) else 0
                    val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                        context.resources, typeCode, "Mobile"
                    ).toString()
                    val key = "${nameLower}_$normNum"
                    if (!results.containsKey(key)) {
                        results[key] = ContactMatch(name, normNum, label)
                    }
                }
            }
        }
        return results.values.toList()
    }

    @SuppressLint("MissingPermission")
    fun getSimHandles(): Map<Int, Pair<PhoneAccountHandle, String>> {
        val map = mutableMapOf<Int, Pair<PhoneAccountHandle, String>>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return map
        }
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return map
        val subMgr = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
        val accounts = telecom.callCapablePhoneAccounts
        val subs = subMgr?.activeSubscriptionInfoList ?: emptyList()

        accounts.forEachIndexed { idx, handle ->
            val matchedSub = subs.firstOrNull { sub ->
                handle.id.contains(sub.subscriptionId.toString()) ||
                    (sub.iccId != null && handle.id.contains(sub.iccId))
            } ?: subs.getOrNull(idx)

            val slotNumber = (matchedSub?.simSlotIndex ?: idx) + 1
            val carrier = matchedSub?.carrierName?.toString()?.takeIf { it.isNotBlank() } ?: "SIM $slotNumber"
            map[slotNumber] = Pair(handle, carrier)
        }
        return map
    }

    @SuppressLint("MissingPermission")
    fun callContactOrNumber(
        targetQuery: String,
        preferredSimSlot: Int? = null,
        selectedExactNumber: String? = null
    ): CallActionResult {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            return CallActionResult.MissingPermission(Manifest.permission.CALL_PHONE)
        }

        val chosenMatch: ContactMatch = if (!selectedExactNumber.isNullOrBlank()) {
            ContactMatch(targetQuery, selectedExactNumber, "Selected")
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                return CallActionResult.MissingPermission(Manifest.permission.READ_CONTACTS)
            }
            val matches = findContacts(targetQuery)
            when {
                matches.isEmpty() -> return CallActionResult.NotFound(targetQuery)
                matches.size > 1 -> {
                    val exact = matches.filter { it.name.equals(targetQuery.trim(), ignoreCase = true) }
                    if (exact.size == 1) exact.first()
                    else return CallActionResult.AmbiguousContacts(targetQuery, matches.take(5))
                }
                else -> matches.first()
            }
        }

        val simHandles = getSimHandles()
        if (preferredSimSlot == null && simHandles.size >= 2) {
            val sim1Name = simHandles[1]?.second ?: "SIM 1"
            val sim2Name = simHandles[2]?.second ?: "SIM 2"
            return CallActionResult.NeedSimSelection(chosenMatch.name, chosenMatch.number, sim1Name, sim2Name)
        }

        val targetSlot = preferredSimSlot ?: 1
        val selectedSimPair = simHandles[targetSlot]
        val callUri = Uri.fromParts("tel", chosenMatch.number, null)

        return try {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            if (telecom != null && selectedSimPair != null) {
                val extras = Bundle().apply {
                    putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, selectedSimPair.first)
                    putInt("com.android.phone.extra.slot", targetSlot - 1)
                    putInt("simSlot", targetSlot - 1)
                }
                telecom.placeCall(callUri, extras)
                CallActionResult.Placed(chosenMatch.name, chosenMatch.number, "SIM $targetSlot (${selectedSimPair.second})")
            } else {
                val intent = Intent(Intent.ACTION_CALL, callUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra("com.android.phone.extra.slot", targetSlot - 1)
                    putExtra("simSlot", targetSlot - 1)
                    if (selectedSimPair != null) {
                        putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, selectedSimPair.first)
                    }
                }
                context.startActivity(intent)
                CallActionResult.Placed(chosenMatch.name, chosenMatch.number, "SIM $targetSlot")
            }
        } catch (e: Exception) {
            CallActionResult.Error(e.message ?: "Failed to place call")
        }
    }
}
