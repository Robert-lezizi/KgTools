package com.mchx.kgtools.data

import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import com.mchx.kgtools.util.Fmt

/** 查寝原始记录 */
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

/** 查寝分页结果 */
data class DormPage(
    val rows: List<DormRow>? = null,
    val total: Int? = null,
    val page: Int? = null,
    val records: Int? = null
)

/** 寝室原始数据 */
data class RoomRow(
    @SerializedName("f_RID") val roomId: String? = null,
    @SerializedName("f_BID") val buildingId: String? = null,
    @SerializedName("f_roomname") val roomName: String? = null,
    @SerializedName("f_floor") val floor: String? = null
)

/** 扣分明细 */
data class Deduction(val name: String, val score: Double)

/** 查寝记录 */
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
    /** 检查日期（仅日期） */
    val dateOnly: String get() = if (checkDate.length >= 10) checkDate.substring(0, 10) else checkDate

    /** 分数展示文本 */
    val scoreText: String get() = Fmt.score(score)
}

/** 寝室 */
data class Room(val roomId: String, val roomName: String, val floor: String)

/** 宿舍楼 */
data class Building(val name: String, val rooms: List<Room>)

/** 原始记录转业务记录 */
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
