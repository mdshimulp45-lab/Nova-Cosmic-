package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.R

object IntentHelpers {

    fun buildWhatsAppMessage(
        context: Context,
        customerName: String,
        dueAmount: Double
    ): String {
        return if (dueAmount > 0.005) {
            val formattedAmount = BanglaFormatters.formatBanglaNumber(dueAmount)
            context.getString(R.string.whatsapp_message_due, customerName, formattedAmount)
        } else {
            context.getString(R.string.whatsapp_message_paid, customerName)
        }
    }

    fun buildWhatsAppUri(phone: String, message: String): Uri {
        val normalizedPhone = BanglaFormatters.normalizeBdPhoneForWhatsApp(phone)
        val encodedText = Uri.encode(message)
        val url = if (normalizedPhone.isNotEmpty()) {
            "https://wa.me/$normalizedPhone?text=$encodedText"
        } else {
            "https://wa.me/?text=$encodedText"
        }
        return Uri.parse(url)
    }

    fun openWhatsAppReminder(
        context: Context,
        customerName: String,
        phone: String,
        dueAmount: Double
    ): Boolean {
        val message = buildWhatsAppMessage(context, customerName, dueAmount)
        val uri = buildWhatsAppUri(phone, message)

        val packagesToTry = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in packagesToTry) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try next package or fallback
            }
        }

        return try {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallbackIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun openPhoneDialer(context: Context, phone: String): Boolean {
        val normalized = BanglaFormatters.normalizePhoneForDial(phone)
        if (normalized.isEmpty()) return false
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$normalized")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
