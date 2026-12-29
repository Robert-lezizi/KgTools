package com.mchx.kgtools.data

import android.content.Context
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.modules.auth.api.AuthApi

/** 登录态 */

class SessionManager(context: Context) {

    private val prefs = Prefs(context)

    @Synchronized
    fun token(): String {
        val cached = prefs.token
        val exp = prefs.tokenExp
        if (cached.isNotBlank() && exp > System.currentTimeMillis() + 5 * 60_000L) {
            return cached
        }
        return relogin()
    }

    @Synchronized
    fun relogin(): String {
        val account = prefs.account
        val password = prefs.password
        if (account.isBlank() || password.isBlank()) {
            throw ApiException(401, "登录状态已失效，请重新登录", true)
        }
        val data = AuthApi.login(account, password)
        if (data.token.isBlank()) {
            throw ApiException(401, "自动登录失败，请重新登录", true)
        }
        prefs.token = data.token
        prefs.tokenExp = Jwt.exp(data.token).takeIf { it > 0L }
            ?: (System.currentTimeMillis() + 3600_000L)
        data.user?.let { prefs.saveUser(it) }
        return data.token
    }
}
