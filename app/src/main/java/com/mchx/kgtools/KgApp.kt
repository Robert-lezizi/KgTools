package com.mchx.kgtools

import android.app.Application
import com.mchx.kgtools.work.Notifier

/** 应用入口 */

class KgApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannels(this)
    }
}
