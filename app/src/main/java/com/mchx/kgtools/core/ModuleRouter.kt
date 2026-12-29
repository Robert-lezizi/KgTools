package com.mchx.kgtools.core

import android.content.Context
import android.content.Intent
import com.mchx.kgtools.modules.about.ui.AboutActivity
import com.mchx.kgtools.modules.calendar.ui.CalendarActivity
import com.mchx.kgtools.modules.contacts.ui.ContactsActivity
import com.mchx.kgtools.modules.evaluation.ui.EvaluationActivity
import com.mchx.kgtools.modules.leaveapply.ui.LeaveRecordActivity
import com.mchx.kgtools.modules.schedule.ui.ScheduleActivity

/** 模块路由：页面统一跳转入口，模块之间不直接引用对方页面 */
object ModuleRouter {

    /** 课程表 */
    const val SCHEDULE = "schedule"

    /** 校历 */
    const val CALENDAR = "calendar"

    /** 通讯录 */
    const val CONTACTS = "contacts"

    /** 教学评价 */
    const val EVALUATION = "evaluation"

    /** 请假申请 */
    const val LEAVE_APPLY = "leave_apply"

    /** 关于 */
    const val ABOUT = "about"

    /** 打开指定模块，返回是否找到入口 */
    fun open(context: Context, moduleId: String): Boolean {
        val target = when (moduleId) {
            SCHEDULE -> ScheduleActivity::class.java
            CALENDAR -> CalendarActivity::class.java
            CONTACTS -> ContactsActivity::class.java
            EVALUATION -> EvaluationActivity::class.java
            LEAVE_APPLY -> LeaveRecordActivity::class.java
            ABOUT -> AboutActivity::class.java
            else -> null
        } ?: return false
        context.startActivity(Intent(context, target))
        return true
    }
}
