package com.mchx.kgtools.work

import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.mchx.kgtools.R
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.modules.dormscore.api.DormService
import com.mchx.kgtools.util.Fmt

/** 查寝巡检 */

class DormCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    private companion object {

        const val MAX_ATTEMPTS = 12
        const val FOREGROUND_ID = 2001
    }

    override fun getForegroundInfo(): ForegroundInfo {
        Notifier.ensureChannels(applicationContext)
        val builder = NotificationCompat.Builder(applicationContext, Notifier.CHANNEL_WORK)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(applicationContext.getString(R.string.work_running_title))
            .setContentText(applicationContext.getString(R.string.work_running_text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
        val notification: Notification = builder.build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                FOREGROUND_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(FOREGROUND_ID, notification)
        }
    }

    override fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        if (!prefs.setupDone || prefs.roomId.isBlank()) {
            mark(prefs, 1, "未完成初始化，跳过")
            return Result.success()
        }

        val requested = inputData.getInt("session", 0)
        val catchUp = inputData.getBoolean("catch_up", false)
        val force = inputData.getBoolean("force", false)
        val session = if (requested == 1 || requested == 2) {
            requested
        } else {
            Scheduler.currentSession(prefs)
        }
        if (session == 0) {
            mark(prefs, 1, "还没到上午通知时间，跳过")
            return Result.success()
        }
        if (!prefs.notifyEnabled(session)) {
            mark(prefs, session, "该时段通知已关闭")
            return Result.success()
        }

        val today = Fmt.today()
        if (!force && prefs.lastNotified(session) == today) {
            mark(prefs, session, "今天已通知过")
            return Result.success()
        }

        val explicit = requested == 1 || requested == 2
        if (!force && !explicit && !catchUp &&
            !Scheduler.withinWindow(prefs, session, Scheduler.LATE_WINDOW_MINUTES)
        ) {
            mark(prefs, session, "不在补发时间窗口内")
            return Result.success()
        }

        return try {
            val roomId = prefs.roomId
            val records = DormService(applicationContext).dormRecords()
            val record = records.firstOrNull {
                it.roomId == roomId && it.session == session && it.dateOnly == today
            }
            if (record == null) {
                mark(prefs, session, "暂无查寝记录，稍后重试")
                retryOrGiveUp(prefs, session)
            } else {
                val ok = Notifier.notifyDorm(applicationContext, record)
                if (ok) {
                    prefs.setLastNotified(session, today)
                    mark(prefs, session, "已通知 ${record.scoreText} 分")

                    Scheduler.cancelBackup(
                        applicationContext,
                        session,
                        Scheduler.todayTriggerAt(prefs, session)
                    )
                    Result.success()
                } else {

                    mark(prefs, session, "通知被系统拦截，请检查通知权限")
                    retryOrGiveUp(prefs, session)
                }
            }
        } catch (e: ApiException) {
            if (e.auth) {
                mark(prefs, session, "登录已过期，请重新登录")
                Notifier.notifyAuthExpired(applicationContext)
                Result.success()
            } else {
                mark(prefs, session, e.message ?: "接口异常")
                retryOrGiveUp(prefs, session)
            }
        } catch (e: Exception) {
            mark(prefs, session, "网络异常：${e.javaClass.simpleName}")
            retryOrGiveUp(prefs, session)
        }
    }

    private fun retryOrGiveUp(prefs: Prefs, session: Int): Result {
        if (runAttemptCount + 1 >= MAX_ATTEMPTS) {
            mark(prefs, session, "重试 ${runAttemptCount + 1} 次仍未成功，已停止")
            return Result.success()
        }
        if (!Scheduler.withinWindow(prefs, session, Scheduler.LATE_WINDOW_MINUTES)) {
            return Result.success()
        }
        return Result.retry()
    }

    private fun mark(prefs: Prefs, session: Int, status: String) {
        val label = if (session == 1) "上午" else "下午"
        prefs.lastCheck = "${Fmt.nowHM()} $label：$status"
    }
}
