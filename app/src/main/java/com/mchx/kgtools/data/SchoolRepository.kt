package com.mchx.kgtools.data

import android.content.Context
import com.mchx.kgtools.util.Dates
import com.mchx.kgtools.util.Ymd

/** 校历、课表、通讯录数据 */

private fun firstInt(raw: String): Int? =
    Regex("\\d+").find(raw)?.value?.toIntOrNull()

private fun lastInt(raw: String): Int? =
    Regex("\\d+").findAll(raw).lastOrNull()?.value?.toIntOrNull()

data class Term(
    val id: String,
    val name: String,
    val year: String,
    val start: Ymd,
    val end: Ymd,
    val weekCount: Int
)

data class CalendarCell(
    val date: Ymd,
    val week: Int,
    val weekly: String,
    val weekday: Int
)

data class WeekRange(val week: Int, val start: Ymd, val end: Ymd, val days: Int)

class SchoolCalendar(
    val cells: Map<String, CalendarCell>,
    val weeks: Map<Int, WeekRange>
) {
    fun cell(t: Ymd): CalendarCell? = cells[Dates.key(t)]
    fun range(week: Int): WeekRange? = weeks[week]
    fun isEmpty(): Boolean = cells.isEmpty()
}

data class Course(
    val slot: Int,
    val section: String,
    val name: String,
    val teacher: String,
    val room: String,
    val source: String
)

sealed class ScheduleState {
    data class Ready(
        val today: Ymd,
        val term: Term,
        val week: Int,
        val weekly: String,
        val courses: List<Course>
    ) : ScheduleState()

    data class Weekend(val today: Ymd, val term: Term, val week: Int) : ScheduleState()
    data class Before(val term: Term, val days: Int) : ScheduleState()
    data class Between(val prev: Term, val next: Term, val days: Int) : ScheduleState()
    data class After(val term: Term, val days: Int) : ScheduleState()
    data class NoCalendar(val term: Term) : ScheduleState()
    data class NoClass(val term: Term) : ScheduleState()
    object NoTerm : ScheduleState()
}

sealed class CalendarState {
    data class In(
        val term: Term,
        val total: Int,
        val week: Int?,
        val weekly: String?,
        val weekStart: Ymd?,
        val weekEnd: Ymd?,
        val daysToEnd: Int,
        val nextStart: Ymd?,
        val daysToNext: Int?,
        val calendar: SchoolCalendar
    ) : CalendarState()

    data class Before(val term: Term, val days: Int) : CalendarState()
    data class Between(val prev: Term, val next: Term, val days: Int) : CalendarState()
    data class After(val term: Term, val days: Int) : CalendarState()
    object NoTerm : CalendarState()
}

data class Contact(
    val name: String,
    val status: String,
    val phone: String,
    val detail: String,
    val isStudent: Boolean
)

data class ContactGroup(val title: String, val items: List<Contact>)

class SchoolRepository(context: Context) {

    private val prefs = Prefs(context)
    private val session = SessionManager(context)

    private var termCache: List<Term>? = null
    private val calendarCache = HashMap<String, SchoolCalendar>()
    private val paikeCache = HashMap<String, List<PaikeRow>>()

    fun invalidate() {
        termCache = null
        calendarCache.clear()
        paikeCache.clear()
    }

    private fun termsCached(token: String): List<Term> {
        termCache?.let { return it }
        val list = loadTerms(token)
        termCache = list
        return list
    }

    private fun calendarCached(token: String, term: Term): SchoolCalendar? {
        calendarCache[term.id]?.let { return it }
        val cal = loadCalendar(token, term) ?: return null
        calendarCache[term.id] = cal
        return cal
    }

    private fun <T> withAuth(block: (String) -> T): T {
        val token = session.token()
        return try {
            block(token)
        } catch (e: KgApi.ApiException) {
            if (e.auth) block(session.relogin()) else throw e
        }
    }

    fun terms(): List<Term> = withAuth { termsCached(it) }

    private fun loadTerms(token: String): List<Term> =
        KgApi.terms(token).mapNotNull { row ->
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

    private class Phase(
        val kind: String,
        val term: Term? = null,
        val prev: Term? = null,
        val next: Term? = null,
        val days: Int = 0
    )

    private fun pickTermPhase(terms: List<Term>, today: Ymd): Phase {
        if (terms.isEmpty()) return Phase("none")
        val sorted = terms.sortedBy { it.start }
        sorted.firstOrNull { today >= it.start && today <= it.end }?.let {
            return Phase("in", term = it)
        }
        val next = sorted.firstOrNull { it.start > today }
        val prev = sorted.lastOrNull { it.end < today }
        if (next != null && prev == null) {
            return Phase("before", term = next, days = Dates.diff(today, next.start))
        }
        if (next != null) {
            return Phase(
                "between",
                prev = prev,
                next = next,
                days = Dates.diff(today, next.start)
            )
        }
        val last = sorted.last()
        return Phase("after", term = last, days = Dates.diff(last.end, today))
    }

    private fun loadCalendar(token: String, term: Term): SchoolCalendar? {
        val rows = KgApi.schoolTimeTable(token, term.id, term.year)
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

    fun calendar(termId: String? = null): CalendarState = withAuth { token ->
        val terms = termsCached(token)
        if (terms.isEmpty()) return@withAuth CalendarState.NoTerm
        val today = Dates.today()
        val phase = pickTermPhase(terms, today)

        if (termId.isNullOrBlank()) {
            when (phase.kind) {
                "before" -> {
                    val term = phase.term ?: return@withAuth CalendarState.NoTerm
                    return@withAuth CalendarState.Before(term, Dates.diff(today, term.start))
                }
                "between" -> {
                    val prev = phase.prev ?: return@withAuth CalendarState.NoTerm
                    val next = phase.next ?: return@withAuth CalendarState.NoTerm
                    return@withAuth CalendarState.Between(prev, next, Dates.diff(today, next.start))
                }
                "after" -> {
                    val term = phase.term ?: return@withAuth CalendarState.NoTerm
                    return@withAuth CalendarState.After(term, Dates.diff(term.end, today))
                }
            }
        }

        val target = if (termId.isNullOrBlank()) {
            phase.term ?: terms.last()
        } else {
            terms.firstOrNull { it.id == termId } ?: phase.term ?: terms.last()
        }
        val cal = calendarCached(token, target) ?: SchoolCalendar(emptyMap(), emptyMap())
        val total = cal.weeks.keys.maxOrNull() ?: target.weekCount
        val firstMonday = Dates.plusDays(target.start, -(Dates.apiWeekday(target.start) - 1))
        val rawWeek = if (today >= target.start && today <= target.end) {
            Dates.diff(firstMonday, today) / 7 + 1
        } else {
            0
        }
        val week = if (rawWeek in 1..total) rawWeek else null
        val range = week?.let { w ->
            cal.range(w) ?: WeekRange(
                w,
                Dates.plusDays(firstMonday, (w - 1) * 7),
                Dates.plusDays(firstMonday, (w - 1) * 7 + 6),
                7
            )
        }
        val next = terms.firstOrNull { it.start > target.end }
        CalendarState.In(
            term = target,
            total = total,
            week = week,
            weekly = cal.cell(today)?.weekly,
            weekStart = range?.start,
            weekEnd = range?.end,
            daysToEnd = Dates.diff(today, target.end),
            nextStart = next?.start,
            daysToNext = next?.let { Dates.diff(today, it.start) },
            calendar = cal
        )
    }

    fun schedule(date: Ymd = Dates.today()): ScheduleState = withAuth { token ->
        val today = date
        val terms = termsCached(token)
        if (terms.isEmpty()) return@withAuth ScheduleState.NoTerm
        val phase = pickTermPhase(terms, today)
        when (phase.kind) {
            "before" -> {
                val term = phase.term ?: return@withAuth ScheduleState.NoTerm
                return@withAuth ScheduleState.Before(term, Dates.diff(today, term.start))
            }
            "between" -> {
                val prev = phase.prev ?: return@withAuth ScheduleState.NoTerm
                val next = phase.next ?: return@withAuth ScheduleState.NoTerm
                return@withAuth ScheduleState.Between(prev, next, Dates.diff(today, next.start))
            }
            "after" -> {
                val term = phase.term ?: return@withAuth ScheduleState.NoTerm
                return@withAuth ScheduleState.After(term, Dates.diff(term.end, today))
            }
        }
        val term = phase.term ?: return@withAuth ScheduleState.NoTerm

        val cal = calendarCached(token, term)
            ?: return@withAuth ScheduleState.NoCalendar(term)
        val total = cal.weeks.keys.maxOrNull() ?: term.weekCount
        val firstMonday = Dates.plusDays(term.start, -(Dates.apiWeekday(term.start) - 1))
        val rawWeek = Dates.diff(firstMonday, today) / 7 + 1
        val cell = cal.cell(today)
        val week = cell?.week ?: (if (rawWeek in 1..total) rawWeek else null)
            ?: return@withAuth ScheduleState.NoCalendar(term)
        val weekday = cell?.weekday ?: Dates.apiWeekday(today)
        val weekly = cell?.weekly ?: week.toString()
        if (weekday > 5) {
            return@withAuth ScheduleState.Weekend(today, term, week)
        }
        val classId = prefs.classId.ifBlank {
            val uid = prefs.userId
            if (uid.isBlank()) "" else {
                KgApi.studentProfile(token, uid).classId.orEmpty().also { fetched ->
                    if (fetched.isNotBlank()) prefs.classId = fetched
                }
            }
        }
        if (classId.isBlank()) return@withAuth ScheduleState.NoClass(term)

        val cacheKey = "$classId|${term.id}|$weekday|$week"
        val rows = paikeCache[cacheKey]
            ?: KgApi.paikeByClass(token, classId, term.id, weekday, week.toString())
                .also { paikeCache[cacheKey] = it }
        val courses = rows
            .filter { it.slot >= 1 && it.courseName.isNotBlank() }
            .distinctBy { it.slot to it.courseName }
            .map { row ->
                Course(
                    slot = row.slot,
                    section = row.section.trim(),
                    name = row.courseAlias.trim().ifBlank { row.courseName.trim() },
                    teacher = row.teacherName.trim(),
                    room = row.roomName.trim().ifBlank { row.spaceName.trim() },
                    source = "class"
                )
            }
            .sortedBy { it.slot }
        ScheduleState.Ready(today, term, week, weekly, courses)
    }

    fun teacherBook(): List<ContactGroup> = withAuth { token ->
        KgApi.phoneBook(token, "").mapNotNull { group ->
            val items = group.teachers.mapNotNull { parseTeacher(it) }
            if (items.isEmpty()) null
            else ContactGroup(
                title = group.deptName.trim().ifBlank { "其他" },
                items = items.sortedBy { it.name }
            )
        }
    }

    fun searchStudents(keyword: String): List<Contact> = withAuth { token ->
        val key = keyword.trim()
        if (key.isEmpty()) return@withAuth emptyList()
        KgApi.searchStudents(token, key).mapNotNull { row ->
            val name = row.name.trim()
            if (name.isEmpty()) return@mapNotNull null
            Contact(
                name = name,
                status = "学生",
                phone = row.phone.trim(),
                detail = listOf(row.studentNo.trim(), row.className.trim())
                    .filter { it.isNotEmpty() }
                    .joinToString(" · "),
                isStudent = true
            )
        }
    }

    private fun parseTeacher(row: TeacherRow): Contact? {
        val raw = row.name.trim()
        if (raw.isEmpty()) return null
        var name = raw
        var status = ""
        var phone = row.phone.trim()
        val match = Regex("^(.+?)\\s*[（(]([^（）()]*)[）)]\\s*[:：]\\s*(.*)$").find(raw)
        if (match != null) {
            val parsedName = match.groupValues[1].trim()
            if (parsedName.isNotEmpty()) {
                name = parsedName
                status = match.groupValues[2].trim()
                val parsedPhone = match.groupValues[3].trim()
                if (parsedPhone.isNotEmpty()) phone = parsedPhone
            }
        }
        return Contact(
            name = name,
            status = status,
            phone = phone,
            detail = "",
            isStudent = false
        )
    }
}
