package com.mchx.kgtools.data

import com.google.gson.annotations.SerializedName

/** 班级请假概览 */
data class ClassItem(
    @SerializedName("f_ClassName") val className: String = "",
    @SerializedName("f_ClassID") val classId: String = "",
    @SerializedName("f_LeaveCount") val leaveCount: Int = 0
)

/** 班级请假明细 */
data class LeaveDetail(
    @SerializedName("f_ApplyName") val name: String = "",
    @SerializedName("f_StudentNo") val studentNo: String = "",
    @SerializedName("f_CheckStatus") val status: String = "",
    @SerializedName("f_StartDate") val startDate: String = "",
    @SerializedName("f_EndDate") val endDate: String = "",
    @SerializedName("f_IsOut") val isOut: Int = 0,
    @SerializedName("f_ClassName") val className: String = "",
    @SerializedName("f_ClassID") val classId: String = ""
)

/** 班级寝室成员 */
data class ClassDormMember(
    val name: String,
    val studentNo: String,
    val bed: String,
    val leader: Boolean = false
)

/** 班级单个寝室成绩 */
data class ClassRoomScore(
    val roomId: String,
    val buildingName: String,
    val floor: String,
    val roomName: String,
    val members: List<ClassDormMember>,
    val morning: DormRecord? = null,
    val afternoon: DormRecord? = null,
    val mine: Boolean = false
) {
    /** 寝室长姓名 */
    val leaderName: String get() = members.firstOrNull { it.leader }?.name.orEmpty()

    /** 已出分次数 */
    val scoredCount: Int get() = listOfNotNull(morning, afternoon).size

    /** 当天平均分 */
    val average: Double?
        get() {
            val list = listOfNotNull(morning?.score, afternoon?.score)
            return if (list.isEmpty()) null else list.sum() / list.size
        }
}

/** 全班寝室成绩报告 */
data class ClassDormReport(
    val className: String,
    val date: String,
    val rooms: List<ClassRoomScore>,
    val dayStudents: List<ClassDormMember>,
    val totalStudents: Int
) {
    /** 已分配寝室人数 */
    val assignedCount: Int get() = rooms.sumOf { it.members.size }

    /** 已出分寝室数 */
    val scoredRooms: Int get() = rooms.count { it.scoredCount > 0 }
}
