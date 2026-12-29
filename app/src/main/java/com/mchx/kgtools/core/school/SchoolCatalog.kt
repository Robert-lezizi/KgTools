package com.mchx.kgtools.core.school

import android.content.Context
import com.mchx.kgtools.core.BaseService
import com.mchx.kgtools.util.Dates
import com.mchx.kgtools.util.Ymd

/** 学期阶段：当前时间与学期列表的关系 */
data class TermPhase(
    val kind: String,
    val term: Term? = null,
    val prev: Term? = null,
    val next: Term? = null,
    val days: Int = 0
)

/** 校园基础服务：加载学期与校历并缓存，课程表、校历模块共用同一套解析规则 */
abstract class SchoolCatalog(context: Context) : BaseService(context) {

    private var termCache: List<Term>? = null

    private val calendarCache = HashMap<String, SchoolCalendar>()

    /** 清空缓存，下拉刷新时调用 */
    open fun invalidate() {
        termCache = null
        calendarCache.clear()
    }

    /** 学期列表 */
    fun terms(): List<Term> = withAuth { termsCached(it) }

    /** 取某一学期的校历 */
    fun calendarOf(term: Term): SchoolCalendar? = withAuth { calendarCached(it, term) }

    /** 计算指定日期所处的学期阶段 */
    fun phaseOf(terms: List<Term>, today: Ymd): TermPhase {
        if (terms.isEmpty()) return TermPhase("none")
        val sorted = terms.sortedBy { it.start }
        sorted.firstOrNull { today >= it.start && today <= it.end }?.let {
            return TermPhase("in", term = it)
        }
        val next = sorted.firstOrNull { it.start > today }
        val prev = sorted.lastOrNull { it.end < today }
        if (next != null && prev == null) {
            return TermPhase("before", term = next, days = Dates.diff(today, next.start))
        }
        if (next != null) {
            return TermPhase(
                "between",
                prev = prev,
                next = next,
                days = Dates.diff(today, next.start)
            )
        }
        val last = sorted.last()
        return TermPhase("after", term = last, days = Dates.diff(last.end, today))
    }

    private fun termsCached(token: String): List<Term> {
        termCache?.let { return it }
        val list = loadTerms(token)
        termCache = list
        return list
    }

    private fun loadTerms(token: String): List<Term> =
        SchoolApi.terms(token).mapNotNull { row ->
            val start = Dates.parse(row.startDate) ?: return@mapNotNull null
            val end = Dates.parse(row.endDate) ?: return@mapNotNull null
            if (end < start) return@mapNotNull null
            val weeks = firstInt(row.week)
                ?: ((Dates.diff(start, end) + 1) / 7 + 1)
            Term(
                id = row.id.trim(),
                name = row.term.trim().ifBlank { row.studyYear.trim() },
                year = row.year.trim().ifBlank { start.y.toString() },
                start = start,
                end = end,
                weekCount = if (weeks in 1..30) weeks else 20
            )
        }.sortedBy { it.start }

    private fun calendarCached(token: String, term: Term): SchoolCalendar? {
        calendarCache[term.id]?.let { return it }
        val cal = loadCalendar(token, term) ?: return null
        calendarCache[term.id] = cal
        return cal
    }

    private fun loadCalendar(token: String, term: Term): SchoolCalendar? {
        val rows = SchoolApi.calendar(token, term.id, term.year)
        if (rows.isEmpty()) return null
        val cells = LinkedHashMap<String, CalendarCell>()
        val weeks = LinkedHashMap<Int, WeekRange>()
        rows.forEach { row ->
            val week = firstInt(row.week) ?: return@forEach
            val month = lastInt(row.month) ?: return@forEach
            if (month !in 1..12) return@forEach
            val year = firstInt(row.yearStr) ?: run {
                val base = term.start.y
                if (month < term.start.m - 1) base + 1 else base
            }
            row.days().forEachIndexed { _, day ->
                if (day !in 1..31) return@forEachIndexed
                val date = Ymd(year, month, day)
                cells[Dates.key(date)] = CalendarCell(
                    date, week, row.weekly, Dates.apiWeekday(date)
                )
                val old = weeks[week]
                weeks[week] = if (old == null) {
                    WeekRange(week, date, date, 1)
                } else {
                    WeekRange(
                        week,
                        if (date < old.start) date else old.start,
                        if (date > old.end) date else old.end,
                        old.days + 1
                    )
                }
            }
        }
        if (cells.isEmpty()) return null
        return SchoolCalendar(cells, weeks)
    }

    private fun firstInt(raw: String): Int? =
        Regex("\\d+").find(raw)?.value?.toIntOrNull()

    private fun lastInt(raw: String): Int? =
        Regex("\\d+").findAll(raw).lastOrNull()?.value?.toIntOrNull()
}
