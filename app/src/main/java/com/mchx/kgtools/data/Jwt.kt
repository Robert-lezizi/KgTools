package com.mchx.kgtools.data

import android.util.Base64
import com.google.gson.JsonParser

/** JWT 解析 */

object Jwt {
    fun exp(token: String): Long {
        return try {
            val part = token.split(".").getOrNull(1) ?: return 0L
            val bytes = Base64.decode(
                part,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val obj = JsonParser.parseString(String(bytes, Charsets.UTF_8)).asJsonObject
            obj.get("exp")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
        } catch (_: Exception) {
            0L
        }
    }
}
