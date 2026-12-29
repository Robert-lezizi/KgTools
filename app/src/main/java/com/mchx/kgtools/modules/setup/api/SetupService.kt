package com.mchx.kgtools.modules.setup.api

import android.content.Context
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.core.BaseService
import com.mchx.kgtools.data.StudentDorm
import com.mchx.kgtools.data.StudentProfile
import com.mchx.kgtools.modules.auth.api.AuthApi

/** 初始化识别结果 */
data class SetupInfo(
    val profile: StudentProfile? = null,
    val dorm: StudentDorm? = null
) {
    /** 是否已识别到班级 */
    val classReady: Boolean get() = !profile?.classId.isNullOrBlank()

    /** 是否已识别到寝室 */
    val dormReady: Boolean get() = !dorm?.roomId.isNullOrBlank()
}

/** 初始化模块后端：按账号自动识别班级与寝室并写入本地配置 */
class SetupService(context: Context) : BaseService(context) {

    /** 自动识别当前账号的班级与寝室 */
    fun autoDetect(): SetupInfo = withAuth { token ->
        val userId = prefs.userId.ifBlank {
            throw ApiException(401, "登录信息不完整，请重新登录", true)
        }
        val profile = AuthApi.profile(token, userId)
            ?: throw ApiException(-1, "没有获取到学生档案，请重新登录")
        val dorm = AuthApi.dorm(token, userId)

        profile.classId?.takeIf { it.isNotBlank() }?.let { prefs.classId = it }
        profile.className?.takeIf { it.isNotBlank() }?.let { prefs.className = it }

        if (dorm != null && !dorm.roomId.isNullOrBlank()) {
            prefs.roomId = dorm.roomId.orEmpty()
            prefs.roomName = dorm.roomName.orEmpty()
            prefs.buildingName = dorm.buildingName.orEmpty()
            prefs.floor = dorm.floor.orEmpty()
        }
        SetupInfo(profile, dorm)
    }
}
