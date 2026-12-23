package com.mchx.kgtools.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mchx.kgtools.data.Prefs

/** 开机恢复 */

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

        Scheduler.catchUp(context)
    }
}
