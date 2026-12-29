package com.mchx.kgtools.core

import android.content.Context
import com.google.gson.JsonElement
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.data.SessionManager

/** 业务服务基类：模块后端统一持有本地配置与登录态，并在登录失效时自动重试一次 */
abstract class BaseService(context: Context) {

    /** 应用上下文，避免服务持有页面引用 */
    protected val appContext: Context = context.applicationContext

    /** 本地配置 */
    protected val prefs: Prefs = Prefs(appContext)

    /** 登录会话 */
    protected val session: SessionManager = SessionManager(appContext)

    /** 携带登录态的请求模板 */
    protected fun <T> withAuth(block: (String) -> T): T {
        val token = session.token()
        return try {
            block(token)
        } catch (e: ApiException) {
            if (e.auth) block(session.relogin()) else throw e
        }
    }

    /** 解析接口返回的成功标记 */
    protected fun flag(element: JsonElement?): Boolean {
        if (element == null || element.isJsonNull) return true
        if (element.isJsonPrimitive) {
            val primitive = element.asJsonPrimitive
            if (primitive.isBoolean) return primitive.asBoolean
            val value = primitive.asString.trim().lowercase()
            return value.isEmpty() || value == "true" || value == "1" || value == "成功"
        }
        if (element.isJsonObject) {
            val obj = element.asJsonObject
            val inner = obj.get("result") ?: obj.get("success") ?: obj.get("data")
            if (inner == null) return true
            return flag(inner)
        }
        return true
    }
}
