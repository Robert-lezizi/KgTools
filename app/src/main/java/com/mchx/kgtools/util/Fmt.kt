package com.mchx.kgtools.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/** 格式化 */

object Fmt {

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())

    fun date(calendar: Calendar): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(calendar.time)

    fun nowHM(): String = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date())

    fun label(calendar: Calendar): String {
        val fmt = SimpleDateFormat("M月d日", Locale.CHINA)
        val week = SimpleDateFormat("EEE", Locale.CHINA).format(calendar.time)
        val today = Calendar.getInstance()
        val text = fmt.format(calendar.time)
        return when {
            isSameDay(calendar, today) -> "今天 · $text $week"
            isSameDay(calendar, (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }) ->
                "昨天 · $text $week"
            else -> "$text $week"
        }
    }

    fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    fun score(value: Double): String {
        val rounded = (value * 10).roundToLong() / 10.0
        return if (abs(rounded - floor(rounded)) < 0.01) rounded.toInt().toString()
        else String.format(Locale.CHINA, "%.1f", rounded)
    }

    fun hm(iso: String): String = if (iso.length >= 16) iso.substring(11, 16) else iso

    fun shortDateTime(iso: String): String {
        val text = iso.replace("T", " ")
        return if (text.length >= 16) text.substring(5, 16) else text
    }

    fun naturalComparator(): Comparator<String> = Comparator { a, b ->
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                var na = 0L
                var nb = 0L
                while (i < a.length && a[i].isDigit()) {
                    na = na * 10 + (a[i] - '0')
                    i++
                }
                while (j < b.length && b[j].isDigit()) {
                    nb = nb * 10 + (b[j] - '0')
                    j++
                }
                if (na != nb) return@Comparator if (na < nb) -1 else 1
            } else {
                if (ca != cb) return@Comparator ca.compareTo(cb)
                i++
                j++
            }
        }
        (a.length - i) - (b.length - j)
    }
}
