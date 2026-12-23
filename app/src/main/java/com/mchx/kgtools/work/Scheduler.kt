package com.mchx.kgtools.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.util.Fmt
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** 定时任务 */

object Scheduler {

    const val ACTION_ALARM = "com.mchx.kgtools.action.DORM_ALARM"
    const val EXTRA_SESSION = "session"
    const val EXTRA_FORCE = "force"

    private const val REQUEST_MORNING = 1101
    private const val REQUEST_AFTERNOON = 1102
    private const val PERIODIC_NAME = "kg_dorm_fallback"
    private const val CATCH_UP_MORNING = "kg_dorm_catchup_morning"
    private const val CATCH_UP_AFTERNOON = "kg_dorm_catchup_afternoon"

    const val TAG_BACKUP = "kg_dorm_backup"

    const val LATE_WINDOW_MINUTES = 360

    private const val GRACE_MILLIS = 180_000L

    data class Trigger(val at: Long, val today: Boolean)

    fun scheduleAll(context: Context, allowGrace: Boolean = false) {
        val prefs = Prefs(context)

        prefs.flush()
        try {
            schedule(context, prefs.morningHour, prefs.morningMinute, 1, allowGrace)
        } catch (_: Throwable) {
        }
        try {
            schedule(context, prefs.afternoonHour, prefs.afternoonMinute, 2, allowGrace)
        } catch (_: Throwable) {
        }
    }

    fun ensurePeriodic(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<DormCheckWorker>(1, TimeUnit.HOURS)
            .setInputData(workDataOf("session" to 0))
            .setConstraints(constraints)
            .build()
        try {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } catch (_: Throwable) {
        }
    }

    fun catchUp(context: Context) {
        val prefs = Prefs(context)
        if (!prefs.setupDone || prefs.roomId.isBlank()) return
        val today = Fmt.today()
        for (session in intArrayOf(1, 2)) {
            try {
                if (!prefs.notifyEnabled(session)) continue
                if (prefs.lastNotified(session) == today) continue
                if (!withinWindow(prefs, session, LATE_WINDOW_MINUTES)) continue
                val request = OneTimeWorkRequestBuilder<DormCheckWorker>()
                    .setInputData(workDataOf("session" to session, "catch_up" to true))
                    .build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    if (session == 1) CATCH_UP_MORNING else CATCH_UP_AFTERNOON,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            } catch (_: Throwable) {
            }
        }
    }

    fun cancelAll(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (manager != null) {
            for (code in intArrayOf(REQUEST_MORNING, REQUEST_AFTERNOON)) {
                try {
                    manager.cancel(alarmIntent(context, 1, code, false))
                } catch (_: Throwable) {
                }
            }
        }
        try {
            WorkManager.getInstance(context).apply {
                cancelUniqueWork(PERIODIC_NAME)
                cancelUniqueWork(CATCH_UP_MORNING)
                cancelUniqueWork(CATCH_UP_AFTERNOON)
                cancelAllWorkByTag(TAG_BACKUP)
            }
        } catch (_: Throwable) {
        }
    }

    private fun schedule(context: Context, hour: Int, minute: Int, session: Int, allowGrace: Boolean) {
        val prefs = Prefs(context)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

        if (!prefs.notifyEnabled(session)) {
            if (manager != null) {
                try {
                    manager.cancel(alarmIntent(context, session, requestCode(session), false))
                } catch (_: Throwable) {
                }
            }
            prefs.setScheduledAt(session, 0L)
            return
        }
        val trigger = nextTrigger(hour, minute, allowGrace)
        if (manager != null) {
            setAlarm(
                context,
                manager,
                trigger.at,
                alarmIntent(context, session, requestCode(session), false)
            )
        }
        prefs.setScheduledAt(session, trigger.at)

        scheduleBackup(context, session, trigger.at)
    }

    private fun setAlarm(
        context: Context,
        manager: AlarmManager,
        triggerAt: Long,
        pending: PendingIntent
    ) {
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        if (canExact) {

            try {
                manager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, null), pending)
                return
            } catch (_: Throwable) {
            }
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
                return
            } catch (_: Throwable) {
            }
        }
        try {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } catch (_: Throwable) {
        }
    }

    private fun scheduleBackup(context: Context, session: Int, triggerAt: Long) {
        val delay = (triggerAt - System.currentTimeMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<DormCheckWorker>()
            .setInputData(workDataOf("session" to session, "backup" to true))
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 5, TimeUnit.MINUTES)
            .addTag(TAG_BACKUP)
            .build()
        try {
            WorkManager.getInstance(context).enqueueUniqueWork(
                backupName(session, triggerAt),
                ExistingWorkPolicy.REPLACE,
                request
            )
        } catch (_: Throwable) {
        }
    }

    fun backupName(session: Int, triggerAt: Long): String {
        val day = SimpleDateFormat("yyyyMMdd", Locale.CHINA).format(Date(triggerAt))
        return "kg_dorm_backup_${session}_$day"
    }

    fun cancelBackup(context: Context, session: Int, triggerAt: Long) {
        try {
            WorkManager.getInstance(context).cancelUniqueWork(backupName(session, triggerAt))
        } catch (_: Throwable) {
        }
    }

    private fun requestCode(session: Int): Int =
        if (session == 1) REQUEST_MORNING else REQUEST_AFTERNOON

    private fun alarmIntent(
        context: Context,
        session: Int,
        requestCode: Int,
        force: Boolean
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM
            putExtra(EXTRA_SESSION, session)
            putExtra(EXTRA_FORCE, force)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun currentSession(prefs: Prefs): Int {
        val now = Calendar.getInstance()
        val minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val morning = prefs.morningHour * 60 + prefs.morningMinute
        val afternoon = prefs.afternoonHour * 60 + prefs.afternoonMinute
        return when {
            morning <= afternoon -> when {
                minutes >= afternoon -> 2
                minutes >= morning -> 1
                else -> 0
            }
            else -> when {
                minutes >= morning -> 1
                minutes >= afternoon -> 2
                else -> 0
            }
        }
    }

    fun minutesSince(prefs: Prefs, session: Int): Int {
        val now = Calendar.getInstance()
        val minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val start = prefs.notifyHour(session) * 60 + prefs.notifyMinute(session)
        return ((minutes - start) % 1440 + 1440) % 1440
    }

    fun withinWindow(prefs: Prefs, session: Int, windowMinutes: Int): Boolean =
        minutesSince(prefs, session) <= windowMinutes

    fun nextTriggerOf(prefs: Prefs, session: Int): Trigger =
        nextTrigger(prefs.notifyHour(session), prefs.notifyMinute(session), false)

    fun todayTriggerAt(prefs: Prefs, session: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, prefs.notifyHour(session))
        cal.set(Calendar.MINUTE, prefs.notifyMinute(session))
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun nextTriggerText(prefs: Prefs, session: Int): String {
        val trigger = nextTriggerOf(prefs, session)
        val hm = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(trigger.at))
        return (if (trigger.today) "今天 " else "明天 ") + hm
    }

    private fun nextTrigger(hour: Int, minute: Int, allowGrace: Boolean): Trigger {
        val now = Calendar.getInstance()
        val target = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = now.timeInMillis
        val targetMs = target.timeInMillis
        if (targetMs > nowMs) return Trigger(targetMs, true)

        if (allowGrace && nowMs - targetMs <= GRACE_MILLIS) {
            return Trigger(nowMs + 5_000L, true)
        }
        target.add(Calendar.DAY_OF_YEAR, 1)
        return Trigger(target.timeInMillis, false)
    }
}
