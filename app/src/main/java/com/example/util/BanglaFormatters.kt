package com.example.util

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object BanglaFormatters {

    private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val banglaMonths = arrayOf(
        "জানুয়ারি",
        "ফেব্রুয়ারি",
        "মার্চ",
        "এপ্রিল",
        "মে",
        "জুন",
        "জুলাই",
        "আগস্ট",
        "সেপ্টেম্বর",
        "অক্টোবর",
        "নভেম্বর",
        "ডিসেম্বর"
    )

    fun toBanglaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(banglaDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = banglaDigits.indexOf(ch)
            if (idx >= 0) {
                sb.append(('0'.code + idx).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatBanglaNumber(amount: Double): String {
        val isNegative = amount < -0.005
        val absVal = abs(amount)
        val rounded = absVal.roundToLong()
        val isWhole = abs(absVal - rounded.toDouble()) < 0.005

        val formattedEnglish = if (isWhole) {
            groupSouthAsianDigits(rounded.toString())
        } else {
            val raw = String.format(Locale.US, "%.2f", absVal)
            val parts = raw.split(".")
            val intGrouped = groupSouthAsianDigits(parts[0])
            val decPart = parts[1].trimEnd('0')
            if (decPart.isEmpty()) intGrouped else "$intGrouped.$decPart"
        }

        val bangla = toBanglaDigits(formattedEnglish)
        return if (isNegative) "-$bangla" else bangla
    }

    fun formatBanglaTaka(amount: Double): String {
        val sign = if (amount < -0.005) "-" else ""
        return "${sign}৳ ${formatBanglaNumber(abs(amount))}"
    }

    private fun groupSouthAsianDigits(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val sb = StringBuilder()
        var i = remaining.length
        while (i > 0) {
            val start = (i - 2).coerceAtLeast(0)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, remaining.substring(start, i))
            i -= 2
        }
        return "$sb,$lastThree"
    }

    fun parseAmount(raw: String): Double? {
        val cleaned = toEnglishDigits(raw)
            .replace(",", "")
            .replace("৳", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return if (value > 0.0 && value.isFinite()) value else null
    }

    fun isSameDay(ts1: Long, ts2: Long): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = ts1 }
        val c2 = Calendar.getInstance().apply { timeInMillis = ts2 }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    fun formatShortBanglaDate(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val day = toBanglaDigits(cal.get(Calendar.DAY_OF_MONTH).toString())
        val month = banglaMonths[cal.get(Calendar.MONTH)]
        val year = toBanglaDigits(cal.get(Calendar.YEAR).toString())
        return "$day $month $year"
    }

    fun formatBanglaTransactionDate(
        timestamp: Long,
        todayLabel: String,
        yesterdayLabel: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val day = toBanglaDigits(cal.get(Calendar.DAY_OF_MONTH).toString())
        val month = banglaMonths[cal.get(Calendar.MONTH)]
        val year = toBanglaDigits(cal.get(Calendar.YEAR).toString())

        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return when {
            isSameDay(timestamp, nowMillis) -> "$todayLabel, $day $month"
            isSameDay(timestamp, yesterdayCal.timeInMillis) -> "$yesterdayLabel, $day $month"
            else -> "$day $month $year"
        }
    }

    fun normalizeBdPhoneForWhatsApp(phone: String): String {
        val asciiDigits = toEnglishDigits(phone).filter { it.isDigit() }
        if (asciiDigits.isEmpty()) return ""
        return when {
            asciiDigits.startsWith("880") -> asciiDigits
            asciiDigits.startsWith("01") && asciiDigits.length == 11 -> "88$asciiDigits"
            asciiDigits.startsWith("1") && asciiDigits.length == 10 -> "880$asciiDigits"
            else -> asciiDigits
        }
    }

    fun normalizePhoneForDial(phone: String): String {
        val ascii = toEnglishDigits(phone).trim()
        val hasPlus = ascii.startsWith("+")
        val digits = ascii.filter { it.isDigit() }
        return if (hasPlus) "+$digits" else digits
    }

    fun buildDefaultBackupFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val y = cal.get(Calendar.YEAR)
        val m = String.format(Locale.US, "%02d", cal.get(Calendar.MONTH) + 1)
        val d = String.format(Locale.US, "%02d", cal.get(Calendar.DAY_OF_MONTH))
        return "bakir_khata_backup_${y}${m}${d}.json"
    }
}
