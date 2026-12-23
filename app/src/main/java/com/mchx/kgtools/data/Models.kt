package com.mchx.kgtools.data

import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName

/** 查寝数据模型 */

data class ApiResp<T>(
    val code: Int = 0,
    val info: String? = null,
    val data: T? = null
)

data class LoginData(
    val token: String = "",
    val user: User? = null
)

data class User(
    @SerializedName("f_UserId") val userId: String = "",
    @SerializedName("f_Account") val account: String = "",
    @SerializedName("f_RealName") val realName: String = "",
    @SerializedName("f_Telephone") val telephone: String? = null,
    @SerializedName("f_Type") val type: String? = null,
    @SerializedName("f_CompanyId") val companyId: String? = null
)

data class ClassItem(
    @SerializedName("f_ClassName") val className: String = "",
    @SerializedName("f_ClassID") val classId: String = "",
    @SerializedName("f_LeaveCount") val leaveCount: Int = 0
)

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

data class DormRow(
    @SerializedName("f_ID") val id: String? = null,
    @SerializedName("f_BID") val buildingId: String? = null,
    @SerializedName("f_RID") val roomId: String? = null,
    @SerializedName("f_buildingname") val buildingName: String? = null,
    @SerializedName("f_floor") val floor: String? = null,
    @SerializedName("f_roomname") val roomName: String? = null,
    @SerializedName("f_ClassName") val className: String? = null,
    @SerializedName("f_Sec") val score: Double? = null,
    @SerializedName("f_Time") val time: String? = null,
    @SerializedName("f_CheckDate") val checkDate: String? = null,
    @SerializedName("f_Remark") val remark: String? = null,
    @SerializedName("f_CreateUserName") val checker: String? = null,
    @SerializedName("f_CreateDate") val createDate: String? = null,
    @SerializedName("f_CheckInInfo") val checkInInfo: String? = null
)

data class DormPage(
    val rows: List<DormRow>? = null,
    val total: Int? = null,
    val page: Int? = null,
    val records: Int? = null
)

data class RoomRow(
    @SerializedName("f_RID") val roomId: String? = null,
    @SerializedName("f_BID") val buildingId: String? = null,
    @SerializedName("f_roomname") val roomName: String? = null,
    @SerializedName("f_floor") val floor: String? = null
)

data class Deduction(val name: String, val score: Double)

data class DormRecord(
    val id: String,
    val roomId: String,
    val buildingName: String,
    val floor: String,
    val roomName: String,
    val className: String,
    val score: Double,
    val session: Int,
    val checkDate: String,
    val remark: String,
    val checker: String,
    val createDate: String,
    val deductions: List<Deduction>
) {
    val dateOnly: String get() = if (checkDate.length >= 10) checkDate.substring(0, 10) else checkDate
    val scoreText: String get() = com.mchx.kgtools.util.Fmt.score(score)
}

data class Room(val roomId: String, val roomName: String, val floor: String)

data class Building(val name: String, val rooms: List<Room>)

fun DormRow.toRecord(): DormRecord {
    val parsed = ArrayList<Deduction>()
    try {
        val array = JsonParser.parseString(checkInInfo.orEmpty().ifBlank { "[]" }).asJsonArray
        array.forEach { element ->
            val obj = element.asJsonObject
            val name = obj.get("f_Name")?.takeIf { !it.isJsonNull }?.asString ?: ""
            val rawScore = obj.get("f_Score")?.takeIf { !it.isJsonNull }?.asString ?: ""
            if (name.isNotBlank() && rawScore.isNotBlank() && rawScore != "0") {
                val value = rawScore.toDoubleOrNull()
                if (value != null && value > 0) parsed.add(Deduction(name, value))
            }
        }
    } catch (_: Exception) {

    }
    return DormRecord(
        id = id.orEmpty(),
        roomId = roomId.orEmpty(),
        buildingName = buildingName.orEmpty(),
        floor = floor.orEmpty(),
        roomName = roomName.orEmpty(),
        className = className.orEmpty(),
        score = score ?: 0.0,
        session = time?.trim()?.toIntOrNull() ?: 1,
        checkDate = checkDate.orEmpty(),
        remark = remark.orEmpty(),
        checker = checker.orEmpty(),
        createDate = createDate.orEmpty(),
        deductions = parsed
    )
}

data class StudentProfile(
    @SerializedName("f_ID") val id: String? = null,
    @SerializedName("f_Name") val name: String? = null,
    @SerializedName("f_StudentNo") val studentNo: String? = null,
    @SerializedName("f_ClassID") val classId: String? = null,
    @SerializedName("f_ClassName") val className: String? = null,
    @SerializedName("f_MajorName") val majorName: String? = null,
    @SerializedName("f_TeacherName") val teacherName: String? = null,
    @SerializedName("f_Phone") val phone: String? = null,
    @SerializedName("f_SexString") val sex: String? = null
)

data class StudentDorm(
    @SerializedName("f_RID") val roomId: String? = null,
    @SerializedName("f_BID") val buildingId: String? = null,
    @SerializedName("f_FID") val floorId: String? = null,
    @SerializedName("f_BuildingName") val buildingName: String? = null,
    @SerializedName("f_Floor") val floor: String? = null,
    @SerializedName("f_RoomName") val roomName: String? = null,
    @SerializedName("f_BedName") val bed: String? = null
)

data class ClassmateRow(
    @SerializedName("f_ID") val id: String? = null,
    @SerializedName("f_Name") val name: String? = null,
    @SerializedName("f_StudentNo") val studentNo: String? = null,
    @SerializedName("f_Sex") val sex: String? = null
)

data class ClassDormMember(
    val name: String,
    val studentNo: String,
    val bed: String,
    val leader: Boolean = false
)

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
    val leaderName: String get() = members.firstOrNull { it.leader }?.name.orEmpty()
    val scoredCount: Int get() = listOfNotNull(morning, afternoon).size

    val average: Double?
        get() {
            val list = listOfNotNull(morning?.score, afternoon?.score)
            return if (list.isEmpty()) null else list.sum() / list.size
        }
}

data class ClassDormReport(
    val className: String,
    val date: String,
    val rooms: List<ClassRoomScore>,
    val dayStudents: List<ClassDormMember>,
    val totalStudents: Int
) {
    val assignedCount: Int get() = rooms.sumOf { it.members.size }
    val scoredRooms: Int get() = rooms.count { it.scoredCount > 0 }
}

data class SetupInfo(
    val profile: StudentProfile? = null,
    val dorm: StudentDorm? = null
) {
    val classReady: Boolean get() = !profile?.classId.isNullOrBlank()
    val dormReady: Boolean get() = !dorm?.roomId.isNullOrBlank()
}
