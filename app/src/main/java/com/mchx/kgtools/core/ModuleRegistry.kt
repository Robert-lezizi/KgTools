package com.mchx.kgtools.core

import android.content.Context
import com.mchx.kgtools.modules.auth.api.AuthService
import com.mchx.kgtools.modules.calendar.api.CalendarService
import com.mchx.kgtools.modules.classdorm.api.ClassDormService
import com.mchx.kgtools.modules.classleave.api.ClassLeaveService
import com.mchx.kgtools.modules.contacts.api.ContactService
import com.mchx.kgtools.modules.dormscore.api.DormService
import com.mchx.kgtools.modules.evaluation.api.EvaluationService
import com.mchx.kgtools.modules.leaveapply.api.LeaveService
import com.mchx.kgtools.modules.schedule.api.ScheduleService
import com.mchx.kgtools.modules.setup.api.SetupService

/** 模块注册表：集中装配各功能模块的后端服务，前端页面只从这里获取服务 */
object ModuleRegistry {

    private lateinit var appContext: Context

    /** 应用启动时初始化，避免服务持有页面引用 */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** 登录模块 */
    val auth: AuthService by lazy { AuthService(appContext) }

    /** 初始化模块 */
    val setup: SetupService by lazy { SetupService(appContext) }

    /** 查寝成绩模块 */
    val dorm: DormService by lazy { DormService(appContext) }

    /** 全班寝室成绩模块 */
    val classDorm: ClassDormService by lazy { ClassDormService(appContext) }

    /** 班级请假模块 */
    val classLeave: ClassLeaveService by lazy { ClassLeaveService(appContext) }

    /** 教学评价模块 */
    val evaluation: EvaluationService by lazy { EvaluationService(appContext) }

    /** 请假申请模块 */
    val leave: LeaveService by lazy { LeaveService(appContext) }

    /** 课程表模块 */
    val schedule: ScheduleService by lazy { ScheduleService(appContext) }

    /** 校历模块 */
    val calendar: CalendarService by lazy { CalendarService(appContext) }

    /** 通讯录模块 */
    val contacts: ContactService by lazy { ContactService(appContext) }
}
