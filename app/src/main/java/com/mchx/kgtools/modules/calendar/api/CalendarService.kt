package com.mchx.kgtools.modules.calendar.api

import android.content.Context
import com.mchx.kgtools.core.school.CalendarState
import com.mchx.kgtools.core.school.SchoolCalendar
import com.mchx.kgtools.core.school.SchoolCatalog
import com.mchx.kgtools.core.school.WeekRange
import com.mchx.kgtools.util.Dates

/** 校历模块后端：解析学期阶段、教学周与整学期日历 */
class CalendarService(context: Context) : SchoolCatalog(context) {

    /** 校历页面状态 */
    fun calendar(termId: String? = null): CalendarState {
        val terms = terms()
        if (terms.isEmpty()) return CalendarState.NoTerm
        val today = Dates.today()
        val phase = phaseOf(terms, today)

        if (termId.isNullOrBlank()) {
            when (phase.kind) {
                "before" -> {
                    val term = phase.term ?: return CalendarState.NoTerm
                    return CalendarState.Before(term, Dates.diff(today, term.start))
                }
                "between" -> {
                    val prev = phase.prev ?: return CalendarState.NoTerm
                    val next = phase.next ?: return CalendarState.NoTerm
                    return CalendarState.Between(prev, next, Dates.diff(today, next.start))
                }
                "after" -> {
                    val term = phase.term ?: return CalendarState.NoTerm
                    return CalendarState.After(term, Dates.diff(term.end, today))
                }
            }
        }

        val target = if (termId.isNullOrBlank()) {
            phase.term ?: terms.last()
        } else {
            terms.firstOrNull { it.id == termId } ?: phase.term ?: terms.last()
        }
        val calendar = calendarOf(target) ?: SchoolCalendar(emptyMap(), emptyMap())
        val total = calendar.weeks.keys.maxOrNull() ?: target.weekCount
        val firstMonday = Dates.plusDays(target.start, -(Dates.apiWeekday(target.start) - 1))
        val rawWeek = if (today >= target.start && today <= target.end) {
            Dates.diff(firstMonday, today) / 7 + 1
        } else {
            0
        }
        val week = if (rawWeek in 1..total) rawWeek else null
        val range = week?.let { value ->
            calendar.range(value) ?: WeekRange(
                value,
                Dates.plusDays(firstMonday, (value - 1) * 7),
                Dates.plusDays(firstMonday, (value - 1) * 7 + 6),
                7
            )
        }
        val next = terms.firstOrNull { it.start > target.end }
        return CalendarState.In(
            term = target,
            total = total,
            week = week,
            weekly = calendar.cell(today)?.weekly,
            weekStart = range?.start,
            weekEnd = range?.end,
            daysToEnd = Dates.diff(today, target.end),
            nextStart = next?.start,
            daysToNext = next?.let { Dates.diff(today, it.start) },
            calendar = calendar
        )
    }
}
