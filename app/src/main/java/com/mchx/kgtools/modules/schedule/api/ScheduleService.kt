package com.mchx.kgtools.modules.schedule.api

import android.content.Context
import com.mchx.kgtools.core.school.Course
import com.mchx.kgtools.core.school.ScheduleState
import com.mchx.kgtools.core.school.SchoolApi
import com.mchx.kgtools.core.school.SchoolCatalog
import com.mchx.kgtools.modules.auth.api.AuthApi
import com.mchx.kgtools.util.Dates
import com.mchx.kgtools.util.Ymd

/** 课程表模块后端：按日期解析学期、教学周与当天课程 */
class ScheduleService(context: Context) : SchoolCatalog(context) {

    private val courseCache = HashMap<String, List<Course>>()

    /** 指定日期的课表状态 */
    fun schedule(date: Ymd = Dates.today()): ScheduleState = withAuth { token ->
        val terms = terms()
        if (terms.isEmpty()) return@withAuth ScheduleState.NoTerm
        val phase = phaseOf(terms, date)
        when (phase.kind) {
            "before" -> {
                val term = phase.term ?: return@withAuth ScheduleState.NoTerm
                return@withAuth ScheduleState.Before(term, phase.days)
            }
            "between" -> {
                val prev = phase.prev ?: return@withAuth ScheduleState.NoTerm
                val next = phase.next ?: return@withAuth ScheduleState.NoTerm
                return@withAuth ScheduleState.Between(prev, next, phase.days)
            }
            "after" -> {
                val term = phase.term ?: return@withAuth ScheduleState.NoTerm
                return@withAuth ScheduleState.After(term, phase.days)
            }
        }
        val term = phase.term ?: return@withAuth ScheduleState.NoTerm
        val calendar = calendarOf(term)
            ?: return@withAuth ScheduleState.NoCalendar(term)
        val total = calendar.weeks.keys.maxOrNull() ?: term.weekCount
        val firstMonday = Dates.plusDays(term.start, -(Dates.apiWeekday(term.start) - 1))
        val rawWeek = Dates.diff(firstMonday, date) / 7 + 1
        val cell = calendar.cell(date)
        val week = cell?.week ?: (if (rawWeek in 1..total) rawWeek else null)
            ?: return@withAuth ScheduleState.NoCalendar(term)
        val weekday = cell?.weekday ?: Dates.apiWeekday(date)
        val weekly = cell?.weekly ?: week.toString()
        if (weekday > 5) {
            return@withAuth ScheduleState.Weekend(date, term, week)
        }

        val classId = classId(token)
        if (classId.isBlank()) return@withAuth ScheduleState.NoClass(term)

        val cacheKey = "$classId|${term.id}|$weekday|$week"
        val courses = courseCache[cacheKey] ?: loadCourses(
            token,
            classId,
            term.id,
            weekday,
            week
        ).also { courseCache[cacheKey] = it }
        ScheduleState.Ready(date, term, week, weekly, courses)
    }

    /** 清空课表与学期缓存 */
    override fun invalidate() {
        super.invalidate()
        courseCache.clear()
    }

    private fun classId(token: String): String {
        val cached = prefs.classId
        if (cached.isNotBlank()) return cached
        val uid = prefs.userId
        if (uid.isBlank()) return ""
        val fetched = AuthApi.profile(token, uid)?.classId.orEmpty()
        if (fetched.isNotBlank()) prefs.classId = fetched
        return fetched
    }

    private fun loadCourses(
        token: String,
        classId: String,
        termId: String,
        weekday: Int,
        week: Int
    ): List<Course> = SchoolApi.paike(token, classId, termId, weekday, week.toString())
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
}
