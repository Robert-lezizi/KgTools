package com.mchx.kgtools.modules.leaveapply.api

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** 请假类型 */
data class LeaveType(val value: String, val name: String)

/** 请假记录 */
data class LeaveRecord(
    val id: String,
    val applicant: String,
    val typeName: String,
    val start: String,
    val end: String,
    val hours: String,
    val status: Int,
    val remark: String,
    val address: String,
    val created: String,
    val typeValue: String = ""
) {
    /** 审核状态文案 */
    val statusText: String
        get() = when (status) {
            -1 -> "草稿"
            0 -> "审核中"
            1 -> "审核通过"
            2 -> "审核不通过"
            else -> "未知状态"
        }

    /** 时长展示，优先使用服务端值 */
    val hoursText: String
        get() {
            val value = hours.trim()
            if (value.isEmpty()) return "—"
            val parsed = value.toDoubleOrNull() ?: return value
            return LeaveCalc.hourValue(parsed)
        }
}

/** 请假表单 */
data class LeaveForm(
    val type: String,
    val start: Long,
    val end: Long,
    val parentAudit: Boolean,
    val out: Boolean,
    val address: String,
    val remark: String
)

/** 请假人信息 */
data class LeaveUser(val studentId: String, val name: String, val studentNo: String)

/** 表单校验问题 */
enum class LeaveIssue(val text: String) {
    Type("请选择请假类型"),
    Start("请选择开始时间"),
    End("请选择结束时间"),
    Range("结束时间需晚于开始时间"),
    Address("外出请假需填写去向地址"),
    Remark("请填写请假原因")
}

/** 请假计算：时间格式化、时长换算与表单校验 */
object LeaveCalc {

    private const val PATTERN = "yyyy-MM-dd HH:mm:ss"

    private fun format(): SimpleDateFormat = SimpleDateFormat(PATTERN, Locale.CHINA)

    /** 时间戳转标准时间文本 */
    fun format(millis: Long): String = format().format(millis)

    /** 标准时间文本转时间戳 */
    fun parse(text: String): Long? {
        val value = text.trim().replace("T", " ").replace("/", "-")
        if (value.isEmpty()) return null
        val candidates = listOf(PATTERN, "yyyy-MM-dd HH:mm", "yyyy-MM-dd")
        for (pattern in candidates) {
            val parser = SimpleDateFormat(pattern, Locale.CHINA).apply { isLenient = false }
            try {
                val date = parser.parse(value) ?: continue
                return date.time
            } catch (e: Exception) {
                continue
            }
        }
        return null
    }

    /** 两个时间点之间的小时数 */
    fun hours(start: Long, end: Long): Double {
        if (start <= 0L || end <= 0L || end <= start) return 0.0
        val span = (end - start).toDouble() / 3600000.0
        return Math.round(span * 100.0) / 100.0
    }

    /** 时长的可读文本 */
    fun hoursText(hours: Double): String {
        if (hours <= 0.0) return "0 小时"
        val whole = hours.toInt()
        val minutes = Math.round((hours - whole) * 60).toInt()
        val day = whole / 24
        val rest = whole % 24
        val builder = StringBuilder()
        if (day > 0) builder.append(day).append(" 天")
        if (rest > 0) {
            if (builder.isNotEmpty()) builder.append(" ")
            builder.append(rest).append(" 小时")
        }
        if (minutes > 0) {
            if (builder.isNotEmpty()) builder.append(" ")
            builder.append(minutes).append(" 分")
        }
        return if (builder.isEmpty()) "0 小时" else builder.toString()
    }

    /** 时长数值文本，整数不补小数位 */
    fun hourValue(hours: Double): String {
        val rounded = Math.round(hours * 100.0) / 100.0
        return if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }

    /** 表单里的时长文本，保留一位小数 */
    fun durationText(hours: Double): String = String.format(Locale.CHINA, "%.1f", hours)

    /** 是否跨天 */
    fun longTime(hours: Double): Boolean = hours >= 24.0

    /** 表单校验 */
    fun validate(
        type: String,
        start: Long,
        end: Long,
        out: Boolean,
        address: String,
        remark: String
    ): List<LeaveIssue> {
        val issues = ArrayList<LeaveIssue>()
        if (type.isBlank()) issues.add(LeaveIssue.Type)
        if (start <= 0L) issues.add(LeaveIssue.Start)
        if (end <= 0L) issues.add(LeaveIssue.End)
        if (start > 0L && end > 0L && end <= start) issues.add(LeaveIssue.Range)
        if (out && address.isBlank()) issues.add(LeaveIssue.Address)
        if (remark.isBlank()) issues.add(LeaveIssue.Remark)
        return issues
    }

    /** 当前时间，秒归零 */
    fun now(): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}

/** 请假解析：兼容多种字段命名 */
object LeaveParse {

    private fun text(obj: JsonObject, vararg keys: String): String {
        for (key in keys) {
            val element = obj.get(key) ?: continue
            if (element.isJsonNull || !element.isJsonPrimitive) continue
            val value = element.asString.trim()
            if (value.isNotEmpty()) return value
        }
        return ""
    }

    private fun arrayOf(element: JsonElement?): JsonArray? {
        if (element == null || element.isJsonNull) return null
        if (element.isJsonArray) return element.asJsonArray
        if (element.isJsonObject) {
            val obj = element.asJsonObject
            val inner = obj.get("rows") ?: obj.get("list") ?: obj.get("data")
            if (inner != null && inner.isJsonArray) return inner.asJsonArray
        }
        return null
    }

    /** 请假类型列表 */
    fun types(element: JsonElement?): List<LeaveType> {
        val rows = arrayOf(element) ?: return emptyList()
        val result = ArrayList<LeaveType>()
        for (index in 0 until rows.size()) {
            val item = rows.get(index)
            if (!item.isJsonObject) continue
            val obj = item.asJsonObject
            val name = text(obj, "f_ItemName", "f_Name", "name")
            val value = text(obj, "f_ItemValue", "f_Value", "value", "f_ItemCode")
            if (name.isEmpty() && value.isEmpty()) continue
            result.add(LeaveType(value.ifEmpty { name }, name.ifEmpty { value }))
        }
        return result
    }

    /** 请假记录列表 */
    fun records(element: JsonElement?): List<LeaveRecord> {
        val rows = arrayOf(element) ?: return emptyList()
        val result = ArrayList<LeaveRecord>()
        for (index in 0 until rows.size()) {
            val item = rows.get(index)
            if (!item.isJsonObject) continue
            val obj = item.asJsonObject
            val id = text(obj, "f_ID", "f_Id", "F_ID")
            val start = text(obj, "f_StartDate", "f_StartTime", "f_BeginDate")
            val end = text(obj, "f_EndDate", "f_EndTime", "f_FinishDate")
            if (id.isEmpty() && start.isEmpty() && end.isEmpty()) continue
            val statusText = text(
                obj,
                "f_CheckStatus",
                "f_CheckStatusName",
                "f_Status",
                "f_StatusName",
                "f_State"
            )
            result.add(
                LeaveRecord(
                    id = id,
                    applicant = text(obj, "f_ApplyName", "f_ApplyStudentName", "f_StudentName", "f_Name"),
                    typeName = text(obj, "f_LeaveTypeName", "f_TypeName"),
                    start = timeText(start),
                    end = timeText(end),
                    hours = text(obj, "f_LongTime", "f_Hours", "f_Days"),
                    status = status(statusText),
                    remark = text(obj, "f_LeaveRemark", "f_Remark", "f_Reason"),
                    address = text(obj, "f_OutAddress", "f_Address"),
                    created = timeText(text(obj, "f_CreateDate", "f_ApplyDate", "f_CreateTime")),
                    typeValue = text(obj, "f_LeaveType", "f_TypeValue", "f_LeaveTypeId")
                )
            )
        }
        return result
    }

    /** ISO 时间转「yyyy-MM-dd HH:mm:ss」 */
    private fun timeText(raw: String): String {
        val value = raw.trim().replace('T', ' ')
        return if (value.length > 19) value.substring(0, 19) else value
    }

    private fun status(raw: String): Int {
        val value = raw.trim()
        if (value.isEmpty()) return 0
        value.toIntOrNull()?.let { return it }
        return when {
            value.contains("不通过") || value.contains("驳回") || value.contains("拒绝") -> 2
            value.contains("通过") || value.contains("同意") -> 1
            value.contains("草稿") -> -1
            else -> 0
        }
    }
}
