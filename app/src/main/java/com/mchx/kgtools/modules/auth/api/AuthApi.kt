package com.mchx.kgtools.modules.auth.api

import com.google.gson.JsonObject
import com.mchx.kgtools.core.HttpClient
import com.mchx.kgtools.core.Json
import com.mchx.kgtools.data.LoginData
import com.mchx.kgtools.data.StudentDorm
import com.mchx.kgtools.data.StudentProfile
import java.security.MessageDigest

/** 登录与账号接口 */
object AuthApi {

    private const val F_VERSION = "1.0.84"

    private const val VERIFY_CODE = "learun.com"

    /** 账号密码登录，密码按官方规则 MD5 */
    fun login(account: String, password: String): LoginData {
        val payload = JsonObject().apply {
            addProperty("account", account)
            addProperty("password", md5(password))
            addProperty("verifycode", VERIFY_CODE)
            addProperty("f_version", F_VERSION)
        }
        val data = HttpClient.post("/loginapp", "", payload)
            ?: throw com.mchx.kgtools.core.ApiException(-1, "服务器返回数据为空")
        return Json.value(data, LoginData::class.java) ?: LoginData()
    }

    /** 学生档案 */
    fun profile(token: String, userId: String): StudentProfile? =
        Json.value(
            HttpClient.get("/edu/zj_studentinfo/zjStudentinfo/$userId", token),
            StudentProfile::class.java
        )

    /** 学生宿舍分配 */
    fun dorm(token: String, studentId: String): StudentDorm? =
        Json.value(
            HttpClient.get("/welcomemanage/zjbeddistribution/getdormitoryinfo/$studentId", token),
            StudentDorm::class.java
        )

    private fun md5(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(digest.size * 2)
        digest.forEach { byte -> builder.append("%02x".format(byte.toInt() and 0xFF)) }
        return builder.toString()
    }
}
