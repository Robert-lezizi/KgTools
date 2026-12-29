package com.mchx.kgtools.modules.leaveapply.api

import android.content.Context
import com.google.gson.JsonElement
import com.mchx.kgtools.core.BaseService

/** 请假申请模块后端：类型、请假人、提交与记录查询 */
class LeaveService(context: Context) : BaseService(context) {

    private var typeCache: Map<String, String>? = null

    /** 请假类型 */
    fun types(): List<LeaveType> = withAuth { token ->
        LeaveParse.types(LeaveApi.types(token))
    }

    /** 当前请假人信息 */
    fun user(): LeaveUser = withAuth { token ->
        val studentId = prefs.userId
        val name = prefs.realName
        var no = ""
        if (studentId.isNotBlank()) {
            no = accountOf(LeaveApi.userInfo(token, studentId))
        }
        if (no.isBlank()) no = prefs.account
        LeaveUser(studentId, name, no)
    }

    /** 提交请假申请 */
    fun submit(form: LeaveForm, user: LeaveUser): Boolean = withAuth { token ->
        flag(LeaveApi.submit(token, form, user))
    }

    /** 我的请假记录：逐页取全，并把请假类型编号翻译成名称 */
    fun records(): List<LeaveRecord> = withAuth { token ->
        val typeMap = typesOf(token)
        val result = LinkedHashMap<String, LeaveRecord>()
        var page = 1
        while (page <= 20) {
            val batch = LeaveParse.records(LeaveApi.records(token, prefs.userId, page, PAGE_SIZE))
            if (batch.isEmpty()) break
            val before = result.size
            batch.forEach { record -> result[record.id.ifBlank { record.created + record.start }] = record }
            if (batch.size < PAGE_SIZE || result.size == before) break
            page++
        }
        result.values.map { record ->
            val name = typeMap[record.typeValue]
            if (name.isNullOrBlank()) record else record.copy(typeName = name)
        }
    }

    /** 请假类型编号与名称映射 */
    private fun typesOf(token: String): Map<String, String> {
        val cached = typeCache
        if (cached != null) return cached
        val map = LeaveParse.types(LeaveApi.types(token))
            .filter { it.value.isNotBlank() && it.name.isNotBlank() }
            .associate { it.value to it.name }
        typeCache = map
        return map
    }

    /** 删除请假记录 */
    fun remove(id: String): Boolean = withAuth { token ->
        flag(LeaveApi.remove(token, id))
    }

    private companion object {
        const val PAGE_SIZE = 100
    }

    private fun accountOf(element: JsonElement?): String {
        if (element == null || element.isJsonNull) return ""
        if (element.isJsonObject) {
            val obj = element.asJsonObject
            val direct = obj.get("f_Account") ?: obj.get("f_StudentNo")
            if (direct != null && direct.isJsonPrimitive) {
                val value = direct.asString.trim()
                if (value.isNotEmpty()) return value
            }
            val info = obj.get("info") ?: obj.get("userInfo") ?: obj.get("entity")
            if (info != null) return accountOf(info)
        }
        return ""
    }
}
