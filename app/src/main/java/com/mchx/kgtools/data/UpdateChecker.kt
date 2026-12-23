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

/** 版本检测 */

object UpdateChecker {

    const val GITHUB_OWNER = "Robert-lezizi"
    const val GITHUB_REPO = "KgTools"

    private const val API = "https://api.github.com/repos"
    private const val USER_AGENT = "KgTools-Android"

    data class UpdateInfo(

        val version: String,

        val pageUrl: String,

        val notes: String
    )

    sealed class Result {

        data class Found(val info: UpdateInfo) : Result()

        object UpToDate : Result()

        object NotPublished : Result()

        object NotConfigured : Result()

        object Failed : Result()
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun isConfigured(): Boolean = GITHUB_OWNER.isNotBlank() && GITHUB_REPO.isNotBlank()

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

    private fun normalize(version: String): String = version.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('-')
        .substringBefore('+')

    private fun numbers(version: String): List<Int> =
        normalize(version).split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }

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
