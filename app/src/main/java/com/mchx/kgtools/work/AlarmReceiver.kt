package com.mchx.kgtools.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val session = intent.getIntExtra(Scheduler.EXTRA_SESSION, 0)
        if (session != 1 && session != 2) return
        val force = intent.getBooleanExtra(Scheduler.EXTRA_FORCE, false)

        // 1) 先入队查寝任务，再排下一次闹钟。
        //    顺序反了的话，scheduleAll 会先算到“今天已过点→明天”，
        //    把今天这份还没执行的备份任务 REPLACE 掉，闹钟和备份同时失效。
        try {
            val request = OneTimeWorkRequestBuilder<DormCheckWorker>()
                .setInputData(workDataOf("session" to session, "force" to force))
                .setBackoffCriteria(BackoffPolicy.LINEAR, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                if (session == 1) "kg_dorm_alarm_morning" else "kg_dorm_alarm_afternoon",
                ExistingWorkPolicy.REPLACE,
                request
            )
        } catch (_: Throwable) {
        }

        // 2) 再排下一次，失败也不能影响本次通知。
        try {
            Scheduler.scheduleAll(context)
        } catch (_: Throwable) {
        }
    }
}
