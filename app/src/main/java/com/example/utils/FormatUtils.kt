package com.example.utils

import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object MoneyUtils {
    /**
     * Converts integer paise to formatted Indian currency string (e.g., 50000 -> "₹500", 125050 -> "₹1,250.50").
     */
    fun formatPaise(paise: Long, currencySymbol: String = "₹", showDecimalsIfZero: Boolean = false): String {
        val negative = paise < 0
        val absPaise = abs(paise)
        val rupees = absPaise / 100
        val remPaise = absPaise % 100
        val formattedRupees = formatIndianNumber(rupees)
        val sign = if (negative) "-" else ""
        return if (remPaise == 0L && !showDecimalsIfZero) {
            "$sign$currencySymbol$formattedRupees"
        } else {
            val dec = remPaise.toString().padStart(2, '0')
            "$sign$currencySymbol$formattedRupees.$dec"
        }
    }

    /**
     * Compact Indian currency formatter for tight chart labels (e.g., ₹500, ₹1.5k, ₹1.2L).
     */
    fun formatPaiseCompact(paise: Long, currencySymbol: String = "₹"): String {
        val rupees = abs(paise) / 100.0
        val sign = if (paise < 0) "-" else ""
        return when {
            rupees >= 100_000.0 -> {
                val lakhs = rupees / 100_000.0
                val s = if (lakhs % 1.0 == 0.0) lakhs.toInt().toString() else String.format(Locale.US, "%.1f", lakhs)
                "$sign$currencySymbol${s}L"
            }
            rupees >= 1_000.0 -> {
                val k = rupees / 1_000.0
                val s = if (k % 1.0 == 0.0) k.toInt().toString() else String.format(Locale.US, "%.1f", k)
                "$sign$currencySymbol${s}k"
            }
            else -> "$sign$currencySymbol${rupees.toLong()}"
        }
    }

    /**
     * Converts integer paise to plain decimal string for form inputs (e.g., 50000 -> "500", -50 -> "-0.50").
     */
    fun paiseToInputString(paise: Long): String {
        if (paise == 0L) return ""
        val sign = if (paise < 0L) "-" else ""
        val absPaise = abs(paise)
        val rupees = absPaise / 100
        val rem = absPaise % 100
        return if (rem == 0L) "$sign$rupees" else "$sign$rupees.${rem.toString().padStart(2, '0')}"
    }

    /**
     * Parses a user-entered currency string (e.g., "500", "500.50", "1,200", "₹500", "$50") into integer paise.
     * Returns null if invalid.
     */
    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim()
            .replace(",", "")
            .replace("₹", "")
            .replace("$", "")
            .replace("£", "")
            .replace("€", "")
            .replace("Rs.", "", ignoreCase = true)
            .trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null
        return (value * 100.0).roundToLong()
    }

    fun formatIndianNumber(number: Long): String {
        val str = number.toString()
        if (str.length <= 3) return str
        val lastThree = str.substring(str.length - 3)
        var rest = str.substring(0, str.length - 3)
        val parts = mutableListOf<String>()
        while (rest.length > 2) {
            parts.add(0, rest.substring(rest.length - 2))
            rest = rest.substring(0, rest.length - 2)
        }
        if (rest.isNotEmpty()) parts.add(0, rest)
        return parts.joinToString(",") + "," + lastThree
    }
}

object DateUtils {
    val MONTH_NAMES = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    val MONTH_SHORT_NAMES = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    val WEEK_DAYS = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private val isoDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    private val isoDateTimeFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
    }

    fun todayIso(): String = isoDateFormatter.get()!!.format(Date())

    fun nowIso(): String = isoDateTimeFormatter.get()!!.format(Date())

    fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    fun currentMonth(): Int = Calendar.getInstance().get(Calendar.MONTH) + 1

    fun currentDayOfWeekCode(): String {
        return when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "MON"
            Calendar.TUESDAY -> "TUE"
            Calendar.WEDNESDAY -> "WED"
            Calendar.THURSDAY -> "THU"
            Calendar.FRIDAY -> "FRI"
            Calendar.SATURDAY -> "SAT"
            Calendar.SUNDAY -> "SUN"
            else -> "MON"
        }
    }

    fun monthYearLabel(month: Int, year: Int): String {
        val name = MONTH_NAMES.getOrElse(month - 1) { "Month $month" }
        return "$name $year"
    }

    fun monthShortLabel(month: Int, year: Int): String {
        val name = MONTH_SHORT_NAMES.getOrElse(month - 1) { "M$month" }
        return "$name ${year % 100}"
    }

    fun buildIsoDate(year: Int, month: Int, day: Int): String {
        val clampedDay = day.coerceIn(1, daysInMonth(year, month))
        return String.format(Locale.US, "%04d-%02d-%02d", year, month.coerceIn(1, 12), clampedDay)
    }

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun formatDisplayDate(isoDate: String, pattern: String = "DD MMM YYYY"): String {
        if (isoDate.length < 10) return isoDate
        val y = isoDate.substring(0, 4)
        val mStr = isoDate.substring(5, 7)
        val d = isoDate.substring(8, 10)
        val m = mStr.toIntOrNull() ?: return isoDate
        val shortM = MONTH_SHORT_NAMES.getOrElse(m - 1) { mStr }
        return when (pattern) {
            "YYYY-MM-DD" -> "$y-$mStr-$d"
            "DD/MM/YYYY" -> "$d/$mStr/$y"
            else -> "$d $shortM $y"
        }
    }

    fun isValidIsoDate(date: String): Boolean {
        if (!ISO_DATE_REGEX.matches(date)) return false
        val y = date.substring(0, 4).toIntOrNull() ?: return false
        val m = date.substring(5, 7).toIntOrNull() ?: return false
        val d = date.substring(8, 10).toIntOrNull() ?: return false
        if (y < 1990 || y > 2100 || m !in 1..12) return false
        return d in 1..daysInMonth(y, m)
    }

    fun lastNMonths(count: Int, endYear: Int = currentYear(), endMonth: Int = currentMonth()): List<Pair<Int, Int>> {
        val result = mutableListOf<Pair<Int, Int>>()
        var y = endYear
        var m = endMonth
        repeat(count) {
            result.add(0, m to y)
            m -= 1
            if (m < 1) {
                m = 12
                y -= 1
            }
        }
        return result
    }

    fun shiftIsoDate(iso: String, deltaDays: Int): String {
        return try {
            val sdf = isoDateFormatter.get()!!
            val date = sdf.parse(iso) ?: return todayIso()
            val cal = Calendar.getInstance().apply {
                time = date
                add(Calendar.DAY_OF_YEAR, deltaDays)
            }
            sdf.format(cal.time)
        } catch (_: Exception) {
            todayIso()
        }
    }
}

object SecurityUtils {
    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin:TuitionDeskV1".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, salt: String, expectedHash: String): Boolean {
        if (salt.isBlank() || expectedHash.isBlank()) return false
        return hashPin(pin, salt) == expectedHash
    }
}
