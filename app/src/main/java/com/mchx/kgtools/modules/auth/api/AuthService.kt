package com.mchx.kgtools.modules.auth.api

import android.content.Context
import com.mchx.kgtools.core.BaseService
import com.mchx.kgtools.data.LoginData
import com.mchx.kgtools.data.StudentDorm
import com.mchx.kgtools.data.StudentProfile

/** 登录模块后端：负责账号登录与学生档案读取 */
class AuthService(context: Context) : BaseService(context) {

    /** 账号密码登录 */
    fun login(account: String, password: String): LoginData = AuthApi.login(account, password)

    /** 当前账号的学生档案 */
    fun profile(userId: String): StudentProfile? = withAuth { token ->
        AuthApi.profile(token, userId)
    }

    /** 指定学生的宿舍分配 */
    fun dorm(studentId: String): StudentDorm? = withAuth { token ->
        AuthApi.dorm(token, studentId)
    }
}
