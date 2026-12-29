package com.mchx.kgtools.modules.leaveapply.api

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.mchx.kgtools.core.HttpClient

/** 请假申请接口 */
object LeaveApi {

    /** 请假类型 */
    fun types(token: String) = HttpClient.get(
        "/data_XG/dataitem/details/xgleaveType",
        token
    )

    /** 学生账号信息，用于取学号 */
    fun userInfo(token: String, studentId: String) = HttpClient.get(
        "/organization/selectUserInfo/$studentId",
        token
    )

    /** 提交请假申请 */
    fun submit(token: String, form: LeaveForm, user: LeaveUser): JsonElement? {
        val hours = LeaveCalc.hours(form.start, form.end)
        val body = JsonObject().apply {
            addProperty("f_ApplyName", user.name)
            addProperty("f_ApplyStudentID", user.studentId)
            addProperty("f_ApplyStudentNo", user.studentNo)
            addProperty("f_StartDate", LeaveCalc.format(form.start))
            addProperty("f_EndDate", LeaveCalc.format(form.end))
            addProperty("f_ID", "")
            addProperty("f_IsOut", if (form.out) "1" else "0")
            addProperty("f_LeaveRemark", form.remark)
            addProperty("f_LeaveType", form.type)
            addProperty("f_OutAddress", if (form.out) form.address else "")
            addProperty("f_IsJzAudit", if (form.parentAudit) "1" else "0")
            addProperty("f_LongTime", LeaveCalc.hourValue(hours))
        }
        return HttpClient.post("/welcomemanage/zj_xgleave/leaveapplication", token, body)
    }

    /** 我的请假记录 */
    fun records(token: String, studentId: String, page: Int, rows: Int) = HttpClient.get(
        "/welcomemanage/zj_XgLeave/page",
        token,
        mapOf(
            "rows" to rows.toString(),
            "page" to page.toString(),
            "F_ApplyStudentID" to studentId
        )
    )

    /** 删除请假记录 */
    fun remove(token: String, id: String) = HttpClient.delete(
        "/welcomemanage/zj_XgLeave/zjXgleave/$id",
        token
    )
}
