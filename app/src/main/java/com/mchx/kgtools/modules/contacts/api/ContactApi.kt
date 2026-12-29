package com.mchx.kgtools.modules.contacts.api

import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import com.mchx.kgtools.core.HttpClient
import com.mchx.kgtools.core.Json
import com.mchx.kgtools.core.school.TeacherGroupRow
import com.mchx.kgtools.core.school.TxlStudentRow

/** 通讯录接口 */
object ContactApi {

    /** 教师通讯录 */
    fun teacherBook(token: String, keyword: String): List<TeacherGroupRow> = Json.list(
        HttpClient.post(
            "/edu/teaching/getPhoneBook",
            token,
            JsonObject().apply { addProperty("F_name", keyword) }
        ),
        object : TypeToken<List<TeacherGroupRow>>() {}.type
    )

    /** 学生搜索 */
    fun searchStudents(token: String, keyword: String): List<TxlStudentRow> = Json.list(
        HttpClient.post(
            "/edu/zj_studentinfo/getListTxl",
            token,
            JsonObject().apply { addProperty("F_Name", keyword) }
        ),
        object : TypeToken<List<TxlStudentRow>>() {}.type
    )
}
