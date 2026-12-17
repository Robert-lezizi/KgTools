package com.mchx.kgtools.data

import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName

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

/**
 * 查寝记录原始行。
 *
 * 服务端对未填写备注、未分配楼层等字段会直接返回 `null`，Gson 通过反射赋值时会绕过
 * Kotlin 的空检查，把非空字段写成 null，之后在 `toRecord()` 中传给非空参数就会抛出
 * `Parameter specified as non-null is null: ... DormRecord.<init>, parameter remark`。
 * 因此这里所有字段都声明为可空类型，统一在 `toRecord()` 里做兜底。
 */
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

/** gettempt 返回的宿舍房间字典，字段可能为 null，因此全部使用可空类型。 */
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
        // ignore broken json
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

/** 学生档案（/edu/zj_studentinfo/zjStudentinfo/{userId}），字段极多，只取需要的。 */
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

/** 宿舍分配（/welcomemanage/zjbeddistribution/getdormitoryinfo/{studentId}）；走读时接口返回 data=null。 */
data class StudentDorm(
    @SerializedName("f_RID") val roomId: String? = null,
    @SerializedName("f_BID") val buildingId: String? = null,
    @SerializedName("f_FID") val floorId: String? = null,
    @SerializedName("f_BuildingName") val buildingName: String? = null,
    @SerializedName("f_Floor") val floor: String? = null,
    @SerializedName("f_RoomName") val roomName: String? = null,
    @SerializedName("f_BedName") val bed: String? = null
)

/** 班级学生（/welcomemanage/zjstudentinfos/getClassStudentInfoList），寝室字段在该接口里恒为 null。 */
data class ClassmateRow(
    @SerializedName("f_ID") val id: String? = null,
    @SerializedName("f_Name") val name: String? = null,
    @SerializedName("f_StudentNo") val studentNo: String? = null,
    @SerializedName("f_Sex") val sex: String? = null
)

/** 班级寝室里的一个成员。 */
data class ClassDormMember(
    val name: String,
    val studentNo: String,
    val bed: String,
    val leader: Boolean = false
)

/** 全班某一间寝室在指定日期的查寝情况。 */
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

    /** 用于排序：有成绩时取两个时段的平均分，没有成绩返回 null。 */
    val average: Double?
        get() {
            val list = listOfNotNull(morning?.score, afternoon?.score)
            return if (list.isEmpty()) null else list.sum() / list.size
        }
}

/** 全班寝室分数报告。 */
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

/** 初始化自动识别结果。 */
data class SetupInfo(
    val profile: StudentProfile? = null,
    val dorm: StudentDorm? = null
) {
    val classReady: Boolean get() = !profile?.classId.isNullOrBlank()
    val dormReady: Boolean get() = !dorm?.roomId.isNullOrBlank()
}
