package com.mchx.kgtools.modules.classleave.api

import com.google.gson.reflect.TypeToken
import com.mchx.kgtools.core.HttpClient
import com.mchx.kgtools.core.Json
import com.mchx.kgtools.data.ClassItem
import com.mchx.kgtools.data.LeaveDetail

/** 班级请假接口 */
object ClassLeaveApi {

    /** 班级请假概览 */
    fun classes(token: String, classId: String, date: String): List<ClassItem> = Json.list(
        HttpClient.get(
            "/welcomemanage/zj_XgLeave/getclassleave",
            token,
            mapOf("classID" to classId, "toDay" to date)
        ),
        object : TypeToken<List<ClassItem>>() {}.type
    )

    /** 班级请假明细 */
    fun details(token: String, classId: String, date: String): List<LeaveDetail> = Json.list(
        HttpClient.get(
            "/welcomemanage/zj_XgLeave/getclassleavedetail/$classId/$date",
            token
        ),
        object : TypeToken<List<LeaveDetail>>() {}.type
    )
}
