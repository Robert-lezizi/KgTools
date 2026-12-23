package com.mchx.kgtools.data

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.lang.reflect.Type
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** 校园接口 */

object KgApi {

    const val BASE = "https://mobileapi.csbes.com"
    private const val F_VERSION = "1.0.84"
    private const val VERIFY_CODE = "learun.com"

    private val JSON = "application/json; charset=utf-8".toMediaType()
    private val gson: Gson = GsonBuilder()
        .registerTypeAdapterFactory(NullSafeTypeAdapterFactory())
        .create()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    class ApiException(
        val code: Int,
        val info: String,
        val auth: Boolean = false
    ) : Exception(info)

    fun login(account: String, password: String): LoginData {
        val payload = JsonObject().apply {
            addProperty("account", account)
            addProperty("password", md5(password))
            addProperty("verifycode", VERIFY_CODE)
            addProperty("f_version", F_VERSION)
        }
        val body = post("/loginapp", payload.toString())
        return extract(body, LoginData::class.java)
    }

    fun classList(token: String, classId: String, date: String): List<ClassItem> {
        val body = get(
            "/welcomemanage/zj_XgLeave/getclassleave",
            mapOf("classID" to classId, "toDay" to date),
            token
        )
        return extractList(body, object : TypeToken<List<ClassItem>>() {}.type)
    }

    fun leaveDetail(token: String, classId: String, date: String): List<LeaveDetail> {
        val body = get(
            "/welcomemanage/zj_XgLeave/getclassleavedetail/$classId/$date",
            emptyMap(),
            token
        )
        return extractList(body, object : TypeToken<List<LeaveDetail>>() {}.type)
    }

    fun dormPage(token: String, roomId: String, page: Int, rows: Int): DormPage {
        val body = get(
            "/welcomemanage/zjroutinecheck/page",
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
            ),
            token
        )
        val data = dataElement(body) ?: return DormPage()
        return gson.fromJson(data, DormPage::class.java) ?: DormPage()
    }

    fun dormRooms(token: String): List<RoomRow> {
        val body = get(
            "/welcomemanage/zjroutinecheck/zjRoutineCheck/gettempt",
            emptyMap(),
            token
        )
        return extractList(body, object : TypeToken<List<RoomRow>>() {}.type)
    }

    fun studentProfile(token: String, userId: String): StudentProfile {
        val body = get("/edu/zj_studentinfo/zjStudentinfo/$userId", emptyMap(), token)
        return extract(body, StudentProfile::class.java)
    }

    fun studentDorm(token: String, studentId: String): StudentDorm? {
        val body = get("/welcomemanage/zjbeddistribution/getdormitoryinfo/$studentId", emptyMap(), token)
        val data = dataElement(body) ?: return null
        return gson.fromJson(data, StudentDorm::class.java)
    }

    fun classStudents(token: String, classId: String): List<ClassmateRow> {
        val body = get(
            "/welcomemanage/zjstudentinfos/getClassStudentInfoList",
            mapOf("f_ClassID" to classId),
            token
        )
        return extractList(body, object : TypeToken<List<ClassmateRow>>() {}.type)
    }

    fun terms(token: String): List<TermRow> {
        val body = get("/data_JW/dbsource/xq/list", emptyMap(), token)
        return extractList(body, object : TypeToken<List<TermRow>>() {}.type)
    }

    fun schoolTimeTable(token: String, termId: String, year: String): List<CalendarRow> {
        val payload = JsonObject().apply {
            addProperty("F_Term", termId)
            addProperty("F_Year", year)
        }
        val body = postAuth("/edu/zj_schoolcalendar/getSchooltimeTable", payload.toString(), token)
        return extractList(body, object : TypeToken<List<CalendarRow>>() {}.type)
    }

    fun paikeByClass(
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
        val body = postAuth("/edu/zj_paike_schedual_cache/getPaikeByClass", payload.toString(), token)
        return extractList(body, object : TypeToken<List<PaikeRow>>() {}.type)
    }

    fun phoneBook(token: String, keyword: String): List<TeacherGroupRow> {
        val payload = JsonObject().apply { addProperty("name", keyword) }
        val body = postAuth("/edu/teaching/getPhoneBook", payload.toString(), token)
        return extractList(body, object : TypeToken<List<TeacherGroupRow>>() {}.type)
    }

    fun searchStudents(token: String, keyword: String): List<TxlStudentRow> {
        val payload = JsonObject().apply { addProperty("f_Name", keyword) }
        val body = postAuth("/edu/zj_studentinfo/getListTxl", payload.toString(), token)
        return extractList(body, object : TypeToken<List<TxlStudentRow>>() {}.type)
    }

    private fun postAuth(path: String, json: String, token: String): String {
        val request = Request.Builder()
            .url(BASE + path)
            .header("token", token)
            .post(json.toRequestBody(JSON))
            .build()
        return execute(request)
    }

    private fun get(path: String, params: Map<String, String>, token: String): String {
        val builder = (BASE + path).toHttpUrl().newBuilder()
        params.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        val request = Request.Builder()
            .url(builder.build())
            .header("token", token)
            .get()
            .build()
        return execute(request)
    }

    private fun post(path: String, json: String): String {
        val request = Request.Builder()
            .url(BASE + path)
            .post(json.toRequestBody(JSON))
            .build()
        return execute(request)
    }

    private fun execute(request: Request): String {
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw ApiException(response.code, "网络请求失败(${response.code})")
            }
            if (text.isBlank()) throw ApiException(-1, "服务器返回为空")
            return text
        }
    }

    private fun <T> extract(body: String, clazz: Class<T>): T {
        val data = dataElement(body) ?: throw ApiException(-1, "服务器返回数据为空")
        return gson.fromJson(data, clazz)
    }

    private fun <T> extractList(body: String, type: Type): List<T> {
        val data = dataElement(body) ?: return emptyList()
        return gson.fromJson<List<T>>(data, type) ?: emptyList()
    }

    private fun dataElement(body: String): JsonElement? {
        val root = try {
            JsonParser.parseString(body).asJsonObject
        } catch (_: Exception) {
            throw ApiException(-1, "服务器返回格式异常")
        }
        val code = root.get("code")?.takeIf { !it.isJsonNull }?.asInt ?: -1
        val info = root.get("info")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        if (code != 200) {
            throw ApiException(code, info.ifBlank { "请求失败($code)" }, isAuthError(code, info))
        }
        return root.get("data")?.takeIf { !it.isJsonNull }
    }

    private fun isAuthError(code: Int, info: String): Boolean {
        if (code == 401) return true
        if (info.contains("登录失效") || info.contains("重新登录")) return true
        return info.contains("token", ignoreCase = true) && info.contains("过期")
    }

    private fun md5(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(digest.size * 2)
        digest.forEach { byte -> builder.append("%02x".format(byte.toInt() and 0xFF)) }
        return builder.toString()
    }
}
