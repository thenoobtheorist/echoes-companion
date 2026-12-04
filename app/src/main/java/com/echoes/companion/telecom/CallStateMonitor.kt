package com.echoes.companion.telecom

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

class CallStateMonitor(
    private val context: Context,
    private val onCallStateChanged: (state: String, number: String, contactName: String) -> Unit
) {
    private var isRegistered = false
    private var lastState: String? = null
    private var lastNumber: String = ""

    private val phoneStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

            val extraState = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
            val mappedState = when (extraState) {
                TelephonyManager.EXTRA_STATE_RINGING -> "ringing"
                TelephonyManager.EXTRA_STATE_OFFHOOK -> "offhook"
                TelephonyManager.EXTRA_STATE_IDLE -> "idle"
                else -> return
            }

            @Suppress("DEPRECATION")
            val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            if (!incomingNumber.isNullOrBlank()) {
                lastNumber = incomingNumber
            }

            val effectiveNumber = if (mappedState == "idle") "" else lastNumber
            if (mappedState == lastState && effectiveNumber == lastNumber) return
            lastState = mappedState

            val contactName = if (effectiveNumber.isNotBlank()) {
                resolveContactName(effectiveNumber)
            } else {
                ""
            }

            if (mappedState == "idle") {
                lastNumber = ""
            }

            onCallStateChanged(mappedState, effectiveNumber, contactName)
        }
    }

    fun start() {
        if (isRegistered) return
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState) return

        val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        ContextCompat.registerReceiver(
            context,
            phoneStateReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        runCatching { context.unregisterReceiver(phoneStateReceiver) }
        isRegistered = false
    }

    private fun resolveContactName(phoneNumber: String): String {
        val hasContacts = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasContacts) return ""

        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0).orEmpty()
                } else {
                    ""
                }
            }.orEmpty()
        }.getOrDefault("")
    }
}
