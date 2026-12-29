package com.mchx.kgtools.core

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.mchx.kgtools.data.NullSafeTypeAdapterFactory
import java.lang.reflect.Type

/** JSON 工具：统一 Gson 配置与安全解析 */
object Json {

    /** 全局 Gson 实例，空值按默认值处理 */
    val gson: Gson = GsonBuilder()
        .registerTypeAdapterFactory(NullSafeTypeAdapterFactory())
        .create()

    /** 解析对象，失败返回 null */
    fun <T> value(element: JsonElement?, clazz: Class<T>): T? {
        if (element == null || element.isJsonNull) return null
        return try {
            gson.fromJson(element, clazz)
        } catch (e: Exception) {
            null
        }
    }

    /** 解析列表，失败返回空列表 */
    fun <T> list(element: JsonElement?, type: Type): List<T> {
        if (element == null || element.isJsonNull) return emptyList()
        return try {
            gson.fromJson<List<T>>(element, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
