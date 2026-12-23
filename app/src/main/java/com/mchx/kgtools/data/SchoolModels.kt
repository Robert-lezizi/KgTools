package com.mchx.kgtools.data

import com.google.gson.annotations.SerializedName

/** 校历课表数据模型 */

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
    fun days(): IntArray = intArrayOf(day1, day2, day3, day4, day5, day6, day7)
}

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

data class TeacherGroupRow(
    @SerializedName("f_DeptID") val deptId: String = "",
    @SerializedName("f_DeptName") val deptName: String = "",
    @SerializedName("teacherDetailList") val teachers: List<TeacherRow> = emptyList()
)

data class TeacherRow(
    @SerializedName("f_TeacherID") val id: String = "",
    @SerializedName("f_TeacherName") val name: String = "",
    @SerializedName("f_Phone") val phone: String = "",
    @SerializedName("f_ParentDeptID") val parentDeptId: String = ""
)

data class TxlStudentRow(
    @SerializedName("f_ID") val id: String = "",
    @SerializedName("f_Name") val name: String = "",
    @SerializedName("f_StudentNo") val studentNo: String = "",
    @SerializedName("f_ClassName") val className: String = "",
    @SerializedName("f_SexString") val sex: String = "",
    @SerializedName("f_Phone") val phone: String = ""
)
