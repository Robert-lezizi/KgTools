package com.mchx.kgtools.data

import com.google.gson.Gson
import com.google.gson.TypeAdapter
import com.google.gson.TypeAdapterFactory
import com.google.gson.reflect.TypeToken
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter

/**
 * 让 Gson 在遇到 JSON 显式 `null` 时返回类型默认值，而不是把 null 写进 Kotlin 的非空字段。
 *
 * 服务端（learun 框架）经常把「备注」「楼层」等未填写字段序列化成 `null`。Gson 通过反射
 * 直接给字段赋值，绕过了 Kotlin 的空检查，于是字段变成 null，后续再作为非空参数传递时
 * 就会抛出 `Parameter specified as non-null is null`。这里统一在反序列化层兜底：
 *
 * - String → ""
 * - Int / Long / Double / Float / Boolean → 0 / 0L / 0.0 / 0f / false
 * - List → 空列表，Map → 空 Map
 */
class NullSafeTypeAdapterFactory : TypeAdapterFactory {

    override fun <T> create(gson: Gson, type: TypeToken<T>): TypeAdapter<T>? {
        val delegate = gson.getDelegateAdapter(this, type)
        val rawType = type.rawType

        return object : TypeAdapter<T>() {
            override fun write(out: JsonWriter, value: T?) = delegate.write(out, value)

            @Suppress("UNCHECKED_CAST")
            override fun read(input: JsonReader): T? {
                if (input.peek() == JsonToken.NULL) {
                    input.nextNull()
                    return defaultValue(rawType) as T?
                }
                return delegate.read(input)
            }
        }
    }

    private fun defaultValue(rawType: Class<*>): Any? = when {
        rawType == String::class.java || rawType == CharSequence::class.java -> ""
        rawType == Int::class.javaPrimitiveType || rawType == Int::class.javaObjectType -> 0
        rawType == Long::class.javaPrimitiveType || rawType == Long::class.javaObjectType -> 0L
        rawType == Double::class.javaPrimitiveType || rawType == Double::class.javaObjectType -> 0.0
        rawType == Float::class.javaPrimitiveType || rawType == Float::class.javaObjectType -> 0f
        rawType == Boolean::class.javaPrimitiveType || rawType == Boolean::class.javaObjectType -> false
        List::class.java.isAssignableFrom(rawType) -> emptyList<Any>()
        Map::class.java.isAssignableFrom(rawType) -> emptyMap<String, Any>()
        else -> null
    }
}
