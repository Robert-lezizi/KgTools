package com.mchx.kgtools.core

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** 网络通道：统一处理请求、鉴权头与业务信封，各模块只关心自己的接口 */
object HttpClient {

    /** 校园接口根地址 */
    const val BASE = "https://mobileapi.csbes.com"

    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /** GET 请求，返回业务 data */
    fun get(path: String, token: String, params: Map<String, String> = emptyMap()): JsonElement? {
        val builder = (BASE + path).toHttpUrl().newBuilder()
        params.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        val request = Request.Builder()
            .url(builder.build())
            .header("token", token)
            .get()
            .build()
        return data(execute(request))
    }

    /** POST 请求，返回业务 data */
    fun post(path: String, token: String, body: JsonObject): JsonElement? =
        postJson(path, token, body.toString())

    /** POST 原始 JSON，返回业务 data */
    fun postJson(path: String, token: String, json: String): JsonElement? {
        val request = Request.Builder()
            .url(BASE + path)
            .header("token", token)
            .post(json.toRequestBody(JSON))
            .build()
        return data(execute(request))
    }

    /** PUT 请求，返回业务 data */
    fun put(path: String, token: String, body: JsonObject): JsonElement? {
        val request = Request.Builder()
            .url(BASE + path)
            .header("token", token)
            .put(body.toString().toRequestBody(JSON))
            .build()
        return data(execute(request))
    }

    /** DELETE 请求，返回业务 data */
    fun delete(path: String, token: String): JsonElement? {
        val request = Request.Builder()
            .url(BASE + path)
            .header("token", token)
            .delete()
            .build()
        return data(execute(request))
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

    private fun data(body: String): JsonElement? {
        val root = try {
            JsonParser.parseString(body).asJsonObject
        } catch (e: Exception) {
            throw ApiException(-1, "服务器返回格式异常")
        }
        val code = root.get("code")?.takeIf { !it.isJsonNull }?.asInt ?: -1
        val info = root.get("info")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        if (code != 200) {
            throw ApiException(code, info.ifBlank { "请求失败($code)" }, authError(code, info))
        }
        return root.get("data")?.takeIf { !it.isJsonNull }
    }

    private fun authError(code: Int, info: String): Boolean {
        if (code == 401) return true
        if (info.contains("登录失效") || info.contains("重新登录")) return true
        return info.contains("token", ignoreCase = true) && info.contains("过期")
    }
}
