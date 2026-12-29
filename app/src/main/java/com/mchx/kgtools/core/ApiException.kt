package com.mchx.kgtools.core

/** 接口异常：统一承载业务码、提示信息与登录失效标记 */
class ApiException(
    val code: Int,
    val info: String,
    val auth: Boolean = false
) : Exception(info)
