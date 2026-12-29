package com.mchx.kgtools.modules.classleave.api

import android.content.Context
import com.mchx.kgtools.core.BaseService
import com.mchx.kgtools.data.ClassItem
import com.mchx.kgtools.data.LeaveDetail
import com.mchx.kgtools.util.Fmt

/** 班级请假模块后端 */
class ClassLeaveService(context: Context) : BaseService(context) {

    /** 班级请假概览，date 为空时取当天 */
    fun classes(date: String = Fmt.today()): List<ClassItem> = withAuth { token ->
        ClassLeaveApi.classes(token, "", date)
    }

    /** 本班请假概览 */
    fun leaveSummary(date: String): ClassItem? = withAuth { token ->
        val list = ClassLeaveApi.classes(token, prefs.classId, date)
        list.firstOrNull { it.classId.equals(prefs.classId, ignoreCase = true) }
            ?: list.firstOrNull()
    }

    /** 本班请假明细 */
    fun leaveDetails(date: String): List<LeaveDetail> = withAuth { token ->
        ClassLeaveApi.details(token, prefs.classId, date)
    }
}
