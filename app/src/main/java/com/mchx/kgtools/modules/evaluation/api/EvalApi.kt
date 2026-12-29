package com.mchx.kgtools.modules.evaluation.api

import com.google.gson.JsonObject
import com.mchx.kgtools.core.HttpClient

/** 教学评价接口 */
object EvalApi {

    /** 评教学生信息 */
    fun student(token: String) = HttpClient.get(
        "/edu/zj_evaluation_stuquetion/ZjEvaluationStuInfo",
        token
    )

    /** 参评教师列表 */
    fun teachers(token: String) = HttpClient.get(
        "/edu/zj_evaluation_stuquetion/ZjEvaluationTeacherList",
        token
    )

    /** 评教批次 */
    fun batch(token: String, batchId: String) = HttpClient.get(
        "/edu/zj_evaluation_batch/$batchId",
        token
    )

    /** 教师问卷题目 */
    fun questions(token: String, teacherId: String, batchId: String) = HttpClient.get(
        "/edu/zj_evaluation_stuquetion/ZjEvaluationStuQuestionItems_APP/$teacherId/$batchId",
        token
    )

    /** 保存单个教师的评教结果 */
    fun save(
        token: String,
        teacher: EvalTeacher,
        studentId: String,
        description: String,
        selections: List<Pair<EvalQuestion, EvalOption>>
    ) = HttpClient.post(
        "/edu/zj_evaluation_stuquetion/savestuquetion",
        token,
        JsonObject().apply {
            add("info", JsonObject().apply {
                addProperty("F_ID", "")
                addProperty("F_BatchId", teacher.batchId)
                addProperty("F_TeacherId", teacher.id)
                addProperty("F_StudentId", studentId)
                addProperty("F_Description", description)
            })
            add("itemList", EvalParse.payload(selections))
        }
    )

    /** 一键提交整批评教 */
    fun submitAll(token: String, batchId: String, studentId: String) = HttpClient.get(
        "/edu/zj_evaluation_stuquetion/submitstuquetion/$batchId/$studentId",
        token
    )
}
