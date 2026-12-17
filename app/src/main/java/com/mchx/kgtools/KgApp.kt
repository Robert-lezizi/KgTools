package com.mchx.kgtools

import android.app.Application
import com.mchx.kgtools.work.Notifier

class KgApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannels(this)
    }
}
