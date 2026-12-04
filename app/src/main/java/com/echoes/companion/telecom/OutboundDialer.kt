package com.echoes.companion.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

class OutboundDialer(private val context: Context) {

    @SuppressLint("MissingPermission")
    fun placeCall(rawNumber: String): Boolean {
        val hasCallPhone = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasCallPhone || rawNumber.isBlank()) return false

        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            ?: return false

        val uri = Uri.fromParts("tel", rawNumber.trim(), null)
        return runCatching {
            telecomManager.placeCall(uri, Bundle())
            true
        }.getOrDefault(false)
    }
}
