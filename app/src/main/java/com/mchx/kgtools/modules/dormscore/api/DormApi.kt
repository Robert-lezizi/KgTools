package com.mchx.kgtools.modules.dormscore.api

import com.google.gson.reflect.TypeToken
import com.mchx.kgtools.core.HttpClient
import com.mchx.kgtools.core.Json
import com.mchx.kgtools.data.DormPage
import com.mchx.kgtools.data.RoomRow

/** 查寝成绩接口 */
object DormApi {

    /** 查寝记录分页 */
    fun page(token: String, roomId: String, page: Int, rows: Int): DormPage {
        val data = HttpClient.get(
            "/welcomemanage/zjroutinecheck/page",
            token,
            mapOf(
                "rows" to rows.toString(),
                "page" to page.toString(),
                "sidx" to "",
                "F_RID" to roomId,
                "F_BID" to "",
                "F_Grade" to "",
                "queryType" to "",
                "F_StudentID" to "",
                "f_IsXld" to ""
            )
        ) ?: return DormPage()
        return Json.value(data, DormPage::class.java) ?: DormPage()
    }

    /** 寝室基础数据 */
    fun rooms(token: String): List<RoomRow> = Json.list(
        HttpClient.get("/welcomemanage/zjroutinecheck/zjRoutineCheck/gettempt", token),
        object : TypeToken<List<RoomRow>>() {}.type
    )
}
