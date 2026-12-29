package com.mchx.kgtools.core.school

import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import com.mchx.kgtools.core.HttpClient
import com.mchx.kgtools.core.Json

/** 校园基础接口：学期、校历、排课，供课程表与校历模块共用 */
object SchoolApi {

    /** 学期列表 */
    fun terms(token: String): List<TermRow> = Json.list(
        HttpClient.get("/data_JW/dbsource/xq/list", token),
        object : TypeToken<List<TermRow>>() {}.type
    )

    /** 校历原始数据 */
    fun calendar(token: String, termId: String, year: String): List<CalendarRow> {
        val payload = JsonObject().apply {
            addProperty("F_Term", termId)
            addProperty("F_Year", year)
        }
        return Json.list(
            HttpClient.post("/edu/zj_schoolcalendar/getSchooltimeTable", token, payload),
            object : TypeToken<List<CalendarRow>>() {}.type
        )
    }

    /** 按班级查询排课 */
    fun paike(
        token: String,
        classId: String,
        termId: String,
        weekday: Int,
        schoolWeek: String
    ): List<PaikeRow> {
        val payload = JsonObject().apply {
            addProperty("F_ClassId", classId)
            addProperty("F_Term", termId)
            addProperty("F_WeekNum", weekday)
            addProperty("F_SchoolWeek", schoolWeek)
        }
        return Json.list(
            HttpClient.post("/edu/zj_paike_schedual_cache/getPaikeByClass", token, payload),
            object : TypeToken<List<PaikeRow>>() {}.type
        )
    }
}
