package com.mchx.kgtools.data

import com.google.gson.Gson
import com.google.gson.TypeAdapter
import com.google.gson.TypeAdapterFactory
import com.google.gson.reflect.TypeToken
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter

/** 空值兜底 */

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
