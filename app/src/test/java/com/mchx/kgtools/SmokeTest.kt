package com.mchx.kgtools

import com.google.gson.JsonParser
import com.mchx.kgtools.core.school.TeacherRow
import com.mchx.kgtools.core.school.TxlStudentRow
import com.mchx.kgtools.modules.contacts.api.ContactParse
import com.mchx.kgtools.modules.evaluation.api.EvalParse
import com.mchx.kgtools.modules.leaveapply.api.LeaveCalc
import com.mchx.kgtools.modules.leaveapply.api.LeaveIssue
import com.mchx.kgtools.modules.leaveapply.api.LeaveParse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 冒烟测试 */

class SmokeTest {

    private fun json(text: String) = JsonParser.parseString(text)

    @Test
    fun evalTeachersParse() {
        val raw = json(
            """{"rows":[
                {"f_TeacherId":"t1","f_TeacherName":"张老师","f_BatchId":"b1","f_IsSubmit":"1","f_CourseName":"高等数学"},
                {"f_TeacherId":"t2","f_TeacherName":"李老师","f_BatchId":"b1","f_IsFinish":0}
            ]}"""
        )
        val list = EvalParse.teachers(raw)
        assertEquals(2, list.size)
        assertEquals("张老师", list[0].name)
        assertTrue(list[0].done)
        assertEquals("高等数学", list[0].note)
        assertEquals("b1", list[1].batchId)
        assertTrue(!list[1].done)
    }

    @Test
    fun evalQuestionsParse() {
        val raw = json(
            """{"list":[
                {"questionList":[
                    {"f_ID":"q1","f_QuestionName":"教学态度","f_Options":[
                        {"f_ID":"o1","f_ItemName":"满意","f_Score":"100"},
                        {"f_ID":"o2","f_ItemName":"一般","f_Score":"80"}
                    ]},
                    {"f_ID":"q2","f_Title":"课堂组织","itemList":[
                        {"f_ID":"o3","f_ItemName":"满意"}
                    ]}
                ]}
            ]}"""
        )
        val list = EvalParse.questions(raw)
        assertEquals(2, list.size)
        assertEquals("教学态度", list[0].title)
        assertEquals(2, list[0].options.size)
        assertEquals("满意", list[0].options[0].label)
        assertEquals("课堂组织", list[1].title)
    }

    @Test
    fun evalQuestionsFallbackTitle() {
        val raw = json("""[{"f_ID":"q9","f_Options":[{"f_ItemName":"满意"}]}]""")
        val list = EvalParse.questions(raw)
        assertEquals(1, list.size)
        assertEquals("第 1 题", list[0].title)
        assertEquals("满意", list[0].options[0].label)
    }

    @Test
    fun evalPayloadKeepsFields() {
        val list = EvalParse.questions(
            json("""[{"f_ID":"q1","f_QuestionName":"态度","f_Options":[{"f_ID":"o1","f_ItemName":"满意","f_Score":"100"}]}]""")
        )
        val payload = EvalParse.payload(listOf(list[0] to list[0].options[0]))
        assertEquals(1, payload.size())
        val item = payload.get(0).asJsonObject
        assertEquals("", item.get("f_ID").asString)
        assertEquals("满意", item.get("f_ItemName").asString)
        assertEquals("100", item.get("f_Score").asString)
    }

    @Test
    fun leaveTypesParse() {
        val list = LeaveParse.types(
            json("""[{"f_ItemName":"病假","f_ItemValue":"1"},{"f_ItemName":"事假","f_ItemValue":"2"}]""")
        )
        assertEquals(2, list.size)
        assertEquals("病假", list[0].name)
        assertEquals("2", list[1].value)
    }

    @Test
    fun leaveRecordsParse() {
        val list = LeaveParse.records(
            json(
                """{"rows":[
                    {"f_ID":"r1","f_LeaveTypeName":"病假","f_StartDate":"2026-12-01 08:00:00",
                     "f_EndDate":"2026-12-01 18:00:00","f_Status":"1","f_LeaveRemark":"发烧","f_LongTime":"10"},
                    {"f_ID":"r2","f_LeaveType":"事假","f_StatusName":"审核不通过","f_StartDate":"2026-12-02 08:00:00"}
                ]}"""
            )
        )
        assertEquals(2, list.size)
        assertEquals("病假", list[0].typeName)
        assertEquals(1, list[0].status)
        assertEquals("审核通过", list[0].statusText)
        assertEquals("发烧", list[0].remark)
        assertEquals(2, list[1].status)
        assertEquals("审核不通过", list[1].statusText)
    }

    @Test
    fun leaveDurationAndText() {
        val start = LeaveCalc.parse("2026-12-01 08:00:00")!!
        val end = LeaveCalc.parse("2026-12-01 18:30:00")!!
        val hours = LeaveCalc.hours(start, end)
        assertEquals(10.5, hours, 0.001)
        assertEquals("10 小时 30 分", LeaveCalc.hoursText(hours))
        assertEquals("10.5", LeaveCalc.hourValue(hours))
        assertEquals(0.0, LeaveCalc.hours(end, start), 0.001)
        assertEquals("1 天 2 小时", LeaveCalc.hoursText(26.0))
    }

    @Test
    fun leaveValidateRules() {
        val start = LeaveCalc.parse("2026-12-01 08:00:00")!!
        val end = LeaveCalc.parse("2026-12-01 18:00:00")!!
        assertTrue(LeaveCalc.validate("", 0L, 0L, true, "", "").contains(LeaveIssue.Type))
        assertTrue(LeaveCalc.validate("1", start, end, true, "", "看病").contains(LeaveIssue.Address))
        assertTrue(LeaveCalc.validate("1", start, end, false, "", "").contains(LeaveIssue.Remark))
        assertTrue(LeaveCalc.validate("1", end, start, false, "", "看病").contains(LeaveIssue.Range))
        assertTrue(LeaveCalc.validate("1", start, end, true, "校医院", "看病").isEmpty())
    }


    @Test
    fun evalFlatOptionsGrouped() {
        val titles = listOf(
            "1.你认为老师的教学态度?",
            "2.你认为老师的教学方法?",
            "3.你认为老师的课堂组织?",
            "4.你认为老师的作业批改?",
            "5.你认为老师的答疑辅导?",
            "6.你认为老师的教学效果?",
            "7.你认为老师的师德师风?",
            "8.你认为老师的课堂纪律?",
            "9.你对本课程的总体评价?",
            "10.你是否愿意推荐本课程?"
        )
        val options = listOf("工作热情高", "工作热情一般", "工作热情较低", "气氛沉闷")
        val rows = StringBuilder("[")
        var index = 0
        for (title in titles) {
            for (option in options) {
                if (index > 0) rows.append(',')
                rows.append(
                    """{"f_ID":"o$index","f_QuestionName":"$title","f_ItemName":"$option","f_Score":"${100 - index}"}"""
                )
                index++
            }
        }
        rows.append(']')
        val list = EvalParse.questions(json(rows.toString()))
        assertEquals(10, list.size)
        assertEquals(titles[0], list[0].title)
        assertEquals(4, list[0].options.size)
        assertEquals("工作热情高", list[0].options[0].label)
        assertEquals(titles[9], list[9].title)
        assertEquals(4, list[9].options.size)
    }

    @Test
    fun evalPageCounts() {
        val raw = json(
            """{"rows":[
                {"f_TeacherId":"t1","f_TeacherName":"张老师","f_BatchId":"b1","f_IsSubmit":"1"},
                {"f_TeacherId":"t2","f_TeacherName":"李老师","f_BatchId":"b1"},
                {"f_TeacherId":"t3","f_TeacherName":"王老师","f_BatchId":"b1"}
            ]}"""
        )
        val page = com.mchx.kgtools.modules.evaluation.api.EvalPage(
            com.mchx.kgtools.modules.evaluation.api.EvalStudent("s1", "张三"),
            EvalParse.teachers(raw),
            com.mchx.kgtools.modules.evaluation.api.EvalBatch("2026年下半年期末学生评教", "2026-12-01 至 2026-12-31")
        )
        assertEquals(1, page.doneCount)
        assertEquals(2, page.todoCount)
        assertTrue(!page.allDone)
    }

    @Test
    fun leaveDurationText() {
        assertEquals("0.0", LeaveCalc.durationText(0.0))
        assertEquals("1.5", LeaveCalc.durationText(1.5))
        assertEquals("13", LeaveCalc.hourValue(13.0))
        assertEquals("2.5", LeaveCalc.hourValue(2.5))
        assertTrue(LeaveCalc.longTime(26.0))
        assertTrue(!LeaveCalc.longTime(6.0))
    }


    @Test
    fun evalSavedAnswersSelected() {
        val raw = json(
            """{"list":[{"f_Question":"你认为老师的教学态度？","questionList":[
                {"f_OptionText":"A","selectid":"0f70","checkoption":"1","f_ID":"0f70","f_Content":"工作热情高，关心、爱护学生"},
                {"f_OptionText":"B","selectid":"","checkoption":null,"f_ID":"22be","f_Content":"工作较认真，对学生比较关心"},
                {"f_OptionText":"C","selectid":"","f_ID":"3d30","f_Content":"工作一般，对学生比较关心"},
                {"f_OptionText":"D","selectid":"","f_ID":"de1e","f_Content":"工作不够认真，不关心学生"}
            ]}]}"""
        )
        val list = EvalParse.questions(raw)
        assertEquals(1, list.size)
        assertEquals(4, list[0].options.size)
        assertTrue(list[0].options[0].selected)
        assertTrue(!list[0].options[1].selected)
        assertTrue(!list[0].options[3].selected)
    }

    @Test
    fun evalBatchNestedEntity() {
        val raw = json(
            """{"zjEvaluationBatchEntity":{"f_BatchName":"2026年下半年期末学生评教","f_EvalDateStart":"2026-12-13","f_EvalDateEnd":"2026-12-22"}}"""
        )
        val batch = EvalParse.batch(raw)
        assertEquals("2026年下半年期末学生评教", batch.name)
        assertEquals("2026-12-13 ~ 2026-12-22", batch.range)
    }

    @Test
    fun leaveRecordStatusAndType() {
        val raw = json(
            """{"rows":[
                {"f_ID":"a","f_ApplyName":"刘杨金","f_StartDate":"2026-12-20T16:58:14","f_EndDate":"2026-12-20T19:00:00","f_LongTime":2.0,"f_LeaveType":"2","f_CheckStatus":1,"f_LeaveRemark":"看病"},
                {"f_ID":"b","f_ApplyName":"刘杨金","f_StartDate":"2026-05-15T11:30:00","f_EndDate":"2026-05-17T19:00:00","f_LongTime":56.0,"f_LeaveType":"4","f_CheckStatus":2,"f_LeaveRemark":"回家"}
            ]}"""
        )
        val list = LeaveParse.records(raw)
        assertEquals(2, list.size)
        assertEquals(1, list[0].status)
        assertEquals("审核通过", list[0].statusText)
        assertEquals("2", list[0].typeValue)
        assertEquals("2026-12-20 16:58:14", list[0].start)
        assertEquals("2", list[0].hoursText)
        assertEquals(2, list[1].status)
        assertEquals("审核不通过", list[1].statusText)
        assertEquals("4", list[1].typeValue)
    }

    @Test
    fun leaveFormatRoundTrip() {
        val millis = LeaveCalc.parse("2026-12-01 08:05:00")!!
        assertEquals("2026-12-01 08:05:00", LeaveCalc.format(millis))
        assertEquals(millis, LeaveCalc.parse(LeaveCalc.format(millis)))
    }

    @Test
    fun contactTeacherParsed() {
        val row = TeacherRow(id = "t1", name = "张军(在校):15874035758", phone = "15874035758")
        val contact = ContactParse.teacher(row)!!
        assertEquals("张军", contact.name)
        assertEquals("在校", contact.status)
        assertEquals("15874035758", contact.phone)
        val plain = ContactParse.teacher(TeacherRow(name = "李四"))!!
        assertEquals("李四", plain.name)
        assertEquals("", plain.phone)
    }

    @Test
    fun contactStudentParsed() {
        val row = TxlStudentRow(
            name = "张金云",
            studentNo = "191139",
            className = "2402班",
            phone = "15007422454"
        )
        val contact = ContactParse.student(row)!!
        assertEquals("张金云", contact.name)
        assertEquals("学生", contact.status)
        assertEquals("191139 · 2402班", contact.detail)
        assertEquals("15007422454", contact.phone)
    }
}
