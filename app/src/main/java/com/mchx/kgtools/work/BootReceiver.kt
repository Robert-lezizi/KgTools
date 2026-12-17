package com.mchx.kgtools.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mchx.kgtools.data.Prefs

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) return

        val prefs = Prefs(context)
        if (!prefs.setupDone) return
        Notifier.ensureChannels(context)
        Scheduler.scheduleAll(context)
        Scheduler.ensurePeriodic(context)
        // 开机/更新/改时间时如果已经错过今天的通知时间，顺手补发一次。
        Scheduler.catchUp(context)
    }
}
