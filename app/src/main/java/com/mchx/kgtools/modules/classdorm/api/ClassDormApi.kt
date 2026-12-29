package com.mchx.kgtools.modules.classdorm.api

import com.google.gson.reflect.TypeToken
import com.mchx.kgtools.core.HttpClient
import com.mchx.kgtools.core.Json
import com.mchx.kgtools.data.ClassmateRow

/** 全班寝室成绩接口 */
object ClassDormApi {

    /** 班级学生名单 */
    fun classmates(token: String, classId: String): List<ClassmateRow> = Json.list(
        HttpClient.get(
            "/welcomemanage/zjstudentinfos/getClassStudentInfoList",
            token,
            mapOf("f_ClassID" to classId)
        ),
        object : TypeToken<List<ClassmateRow>>() {}.type
    )
}
