package com.mchx.kgtools.core.school

import com.google.gson.annotations.SerializedName
import com.mchx.kgtools.util.Ymd

/** 学期：校历与课表共用的时间基准 */
data class Term(
    val id: String,
    val name: String,
    val year: String,
    val start: Ymd,
    val end: Ymd,
    val weekCount: Int
)

/** 校历单元格 */
data class CalendarCell(
    val date: Ymd,
    val week: Int,
    val weekly: String,
    val weekday: Int
)

/** 教学周区间 */
data class WeekRange(val week: Int, val start: Ymd, val end: Ymd, val days: Int)

/** 校历数据 */
class SchoolCalendar(
    val cells: Map<String, CalendarCell>,
    val weeks: Map<Int, WeekRange>
) {
    /** 取某天的校历单元格 */
    fun cell(t: Ymd): CalendarCell? = cells[com.mchx.kgtools.util.Dates.key(t)]

    /** 取某一周的区间 */
    fun range(week: Int): WeekRange? = weeks[week]

    /** 是否为空校历 */
    fun isEmpty(): Boolean = cells.isEmpty()
}

/** 课程 */
data class Course(
    val slot: Int,
    val section: String,
    val name: String,
    val teacher: String,
    val room: String,
    val source: String
)

/** 课程表页面状态 */
sealed class ScheduleState {
    /** 正常展示 */
    data class Ready(
        val today: Ymd,
        val term: Term,
        val week: Int,
        val weekly: String,
        val courses: List<Course>
    ) : ScheduleState()

    /** 周末 */
    data class Weekend(val today: Ymd, val term: Term, val week: Int) : ScheduleState()

    /** 开学前 */
    data class Before(val term: Term, val days: Int) : ScheduleState()

    /** 假期中 */
    data class Between(val prev: Term, val next: Term, val days: Int) : ScheduleState()

    /** 学期结束 */
    data class After(val term: Term, val days: Int) : ScheduleState()

    /** 校历未开放 */
    data class NoCalendar(val term: Term) : ScheduleState()

    /** 未识别到班级 */
    data class NoClass(val term: Term) : ScheduleState()

    /** 查不到学期 */
    object NoTerm : ScheduleState()
}

/** 校历页面状态 */
sealed class CalendarState {
    /** 学期进行中 */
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

    /** 开学前 */
    data class Before(val term: Term, val days: Int) : CalendarState()

    /** 假期中 */
    data class Between(val prev: Term, val next: Term, val days: Int) : CalendarState()

    /** 学期结束 */
    data class After(val term: Term, val days: Int) : CalendarState()

    /** 查不到学期 */
    object NoTerm : CalendarState()
}

/** 通讯录联系人 */
data class Contact(
    val name: String,
    val status: String,
    val phone: String,
    val detail: String,
    val isStudent: Boolean
)

/** 通讯录分组 */
data class ContactGroup(val title: String, val items: List<Contact>)

/** 学期接口原始数据 */
data class TermRow(
    @SerializedName("f_id") val id: String = "",
    @SerializedName("f_term") val term: String = "",
    @SerializedName("f_year") val year: String = "",
    @SerializedName("f_studyyear") val studyYear: String = "",
    @SerializedName("f_termcode") val termCode: String = "",
    @SerializedName("f_startdate") val startDate: String = "",
    @SerializedName("f_enddate") val endDate: String = "",
    @SerializedName("f_week") val week: String = ""
)

/** 校历接口原始数据 */
data class CalendarRow(
    @SerializedName("f_weekly") val weekly: String = "",
    @SerializedName("f_month") val month: String = "",
    @SerializedName("f_yearstr") val yearStr: String = "",
    @SerializedName("f_zj") val week: String = "",
    @SerializedName("f_day1") val day1: Int = 0,
    @SerializedName("f_day2") val day2: Int = 0,
    @SerializedName("f_day3") val day3: Int = 0,
    @SerializedName("f_day4") val day4: Int = 0,
    @SerializedName("f_day5") val day5: Int = 0,
    @SerializedName("f_day6") val day6: Int = 0,
    @SerializedName("f_day7") val day7: Int = 0
) {
    /** 一周七天的日期集合 */
    fun days(): IntArray = intArrayOf(day1, day2, day3, day4, day5, day6, day7)
}

/** 排课接口原始数据 */
data class PaikeRow(
    @SerializedName("f_ID") val id: String = "",
    @SerializedName("f_CourseName") val courseName: String = "",
    @SerializedName("f_CourseAlias") val courseAlias: String = "",
    @SerializedName("f_TeachName") val teacherName: String = "",
    @SerializedName("f_TeacherId") val teacherId: String = "",
    @SerializedName("f_ClassId") val classId: String = "",
    @SerializedName("f_ClassName") val className: String = "",
    @SerializedName("f_WeekNum") val weekNum: Int = 0,
    @SerializedName("f_Slot") val slot: Int = 0,
    @SerializedName("f_Section") val section: String = "",
    @SerializedName("f_SchoolWeek") val schoolWeek: String = "",
    @SerializedName("f_RoomName") val roomName: String = "",
    @SerializedName("f_SpaceName") val spaceName: String = ""
)

/** 教师通讯录分组原始数据 */
data class TeacherGroupRow(
    @SerializedName("f_DeptID") val deptId: String = "",
    @SerializedName("f_DeptName") val deptName: String = "",
    @SerializedName("teacherDetailList") val teachers: List<TeacherRow> = emptyList()
)

/** 教师通讯录原始数据 */
data class TeacherRow(
    @SerializedName("f_TeacherID") val id: String = "",
    @SerializedName("f_TeacherName") val name: String = "",
    @SerializedName("f_Phone") val phone: String = "",
    @SerializedName("f_ParentDeptID") val parentDeptId: String = ""
)

/** 学生通讯录原始数据 */
data class TxlStudentRow(
    @SerializedName("f_ID") val id: String = "",
    @SerializedName("f_Name") val name: String = "",
    @SerializedName("f_StudentNo") val studentNo: String = "",
    @SerializedName("f_ClassName") val className: String = "",
    @SerializedName("f_SexString") val sex: String = "",
    @SerializedName("f_Phone") val phone: String = ""
)
