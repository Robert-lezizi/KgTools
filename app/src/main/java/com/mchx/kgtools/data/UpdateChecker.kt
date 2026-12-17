package com.mchx.kgtools.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.gson.JsonParser
import com.mchx.kgtools.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 基于 GitHub Releases 的更新检测。
 *
 * 只有 GitHub 上真正发布过 Release 之后才会生效：
 *   - tag 必须写成 vX.Y.Z（例如 v1.1.1），不要勾选 pre-release；
 *   - Release 里附上 apk 文件，用户自己在 Release 页面点下载。
 */
object UpdateChecker {

    const val GITHUB_OWNER = "Robert-lezizi"
    const val GITHUB_REPO = "KgTools"

    private const val API = "https://api.github.com/repos"
    private const val USER_AGENT = "KgTools-Android"

    data class UpdateInfo(
        /** 去掉前缀 v 的版本号，例如 1.1.1 */
        val version: String,
        /** Release 页面地址，用户在这里点 APK 附件下载 */
        val pageUrl: String,
        /** Release 说明正文 */
        val notes: String
    )

    sealed class Result {
        /** 有新版本。 */
        data class Found(val info: UpdateInfo) : Result()

        /** 已是最新（含 GitHub 上 tag 不高于本地的情况）。 */
        object UpToDate : Result()

        /** 仓库或 Release 还不存在（GitHub 返回 404），多见于刚开源还没发版。 */
        object NotPublished : Result()

        /** 没有填仓库地址，直接跳过，不发任何请求。 */
        object NotConfigured : Result()

        /** 断网、超时、限流、解析失败等。 */
        object Failed : Result()
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    /** 没配置仓库地址时直接跳过检测，不发任何请求。 */
    fun isConfigured(): Boolean = GITHUB_OWNER.isNotBlank() && GITHUB_REPO.isNotBlank()

    /**
     * 请求 GitHub Releases 最新版本并与本地版本比较。
     *
     * 未认证的 GitHub API 限流是 60 次/小时/IP，所以调用方要做节流，
     * 不要在每次 onResume 都直接打这个接口。
     */
    suspend fun check(): Result = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext Result.NotConfigured
        try {
            val request = Request.Builder()
                .url("$API/$GITHUB_OWNER/$GITHUB_REPO/releases/latest")
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext if (response.code == 404) {
                        Result.NotPublished
                    } else {
                        Result.Failed
                    }
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@withContext Result.Failed
                val json = JsonParser.parseString(body).asJsonObject
                val tag = json.get("tag_name")?.asString.orEmpty()
                val pageUrl = json.get("html_url")?.asString.orEmpty()
                val notes = json.get("body")?.asString.orEmpty()
                if (tag.isBlank() || pageUrl.isBlank()) return@withContext Result.Failed
                if (compareVersion(tag, BuildConfig.VERSION_NAME) <= 0) {
                    return@withContext Result.UpToDate
                }
                Result.Found(
                    UpdateInfo(
                        version = normalize(tag),
                        pageUrl = pageUrl,
                        notes = notes
                    )
                )
            }
        } catch (_: Throwable) {
            Result.Failed
        }
    }

    /**
     * 语义化版本比较：返回 > 0 表示 a 比 b 新。
     *
     * 1.0.10 > 1.0.9，1.1 == 1.1.0，v1.2.0-beta 按 1.2.0 处理，缺位补 0。
     */
    fun compareVersion(a: String, b: String): Int {
        val pa = numbers(a)
        val pb = numbers(b)
        val size = maxOf(pa.size, pb.size)
        for (i in 0 until size) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    /** 去掉 v 前缀与 -beta / +build 之类的后缀。 */
    private fun normalize(version: String): String = version.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('-')
        .substringBefore('+')

    private fun numbers(version: String): List<Int> =
        normalize(version).split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }

    /** 用系统浏览器打开 Release 页面，让用户自己点页面上的 APK 下载。 */
    fun openReleasePage(context: Context, info: UpdateInfo): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(info.pageUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: Throwable) {
        false
    }
}
