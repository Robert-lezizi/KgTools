package com.mchx.kgtools.util

import java.util.Calendar
import java.util.GregorianCalendar

/** 日期 */

data class Ymd(val y: Int, val m: Int, val d: Int) : Comparable<Ymd> {

    override fun compareTo(other: Ymd): Int {
        if (y != other.y) return y.compareTo(other.y)
        if (m != other.m) return m.compareTo(other.m)
        return d.compareTo(other.d)
    }

    override fun toString(): String = Dates.full(this)
}

object Dates {

    private val CN_WEEK = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun today(): Ymd {
        val cal = Calendar.getInstance()
        return Ymd(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun parse(raw: String?): Ymd? {
        val text = raw.orEmpty().trim()
        if (text.isEmpty()) return null
        val m = Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})").find(text) ?: return null
        val y = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull() ?: return null
        val d = m.groupValues[3].toIntOrNull() ?: return null
        if (mo !in 1..12 || d !in 1..31) return null
        return Ymd(y, mo, d)
    }

    private fun noon(t: Ymd): Long {
        val cal = GregorianCalendar(t.y, t.m - 1, t.d, 12, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun diff(a: Ymd, b: Ymd): Int =
        Math.round((noon(b) - noon(a)).toDouble() / 86_400_000.0).toInt()

    fun key(t: Ymd): String = "%04d-%02d-%02d".format(t.y, t.m, t.d)

    fun full(t: Ymd): String = "%04d-%02d-%02d".format(t.y, t.m, t.d)

    fun md(t: Ymd): String = "%02d-%02d".format(t.m, t.d)

    fun short(t: Ymd): String = "${t.m}月${t.d}日"

    fun apiWeekday(t: Ymd): Int {
        val w = GregorianCalendar(t.y, t.m - 1, t.d).get(Calendar.DAY_OF_WEEK)
        return if (w == Calendar.SUNDAY) 7 else w - 1
    }

    fun weekdayCn(t: Ymd): String = CN_WEEK[apiWeekday(t) - 1]

    fun plusDays(t: Ymd, days: Int): Ymd {
        val cal = GregorianCalendar(t.y, t.m - 1, t.d, 12, 0, 0)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return Ymd(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }
}
