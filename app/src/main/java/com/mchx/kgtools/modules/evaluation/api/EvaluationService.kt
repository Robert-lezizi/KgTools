package com.mchx.kgtools.modules.evaluation.api

import android.content.Context
import com.mchx.kgtools.core.BaseService

/** 教学评价模块后端：加载教师、题目并保存评教结果 */
class EvaluationService(context: Context) : BaseService(context) {

    /** 评教首页数据 */
    fun load(): EvalPage = withAuth { token ->
        val student = EvalParse.student(EvalApi.student(token))
        val teachers = EvalParse.teachers(EvalApi.teachers(token))
        val batchId = teachers.firstOrNull { it.batchId.isNotBlank() }?.batchId.orEmpty()
        val batch = if (batchId.isEmpty()) {
            EvalBatch("", "")
        } else {
            EvalParse.batch(EvalApi.batch(token, batchId))
        }
        EvalPage(student, teachers, batch)
    }

    /** 指定教师的问卷题目 */
    fun questions(teacherId: String, batchId: String): List<EvalQuestion> = withAuth { token ->
        EvalParse.questions(EvalApi.questions(token, teacherId, batchId))
    }

    /** 保存单个教师的评教结果 */
    fun save(
        teacher: EvalTeacher,
        studentId: String,
        description: String,
        selections: List<Pair<EvalQuestion, EvalOption>>
    ): Boolean = withAuth { token ->
        flag(EvalApi.save(token, teacher, studentId, description, selections))
    }

    /** 一键提交整批评教 */
    fun submitAll(batchId: String, studentId: String): Boolean = withAuth { token ->
        flag(EvalApi.submitAll(token, batchId, studentId))
    }
}
