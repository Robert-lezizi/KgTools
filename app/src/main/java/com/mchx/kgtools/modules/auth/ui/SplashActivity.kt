package com.mchx.kgtools.modules.auth.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.modules.setup.ui.SetupActivity
import com.mchx.kgtools.ui.MainActivity

/** 启动页 */

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Handler(Looper.getMainLooper()).postDelayed({
            val prefs = Prefs(this)
            val next = when {
                !prefs.hasLogin -> LoginActivity::class.java
                !prefs.setupDone || prefs.roomId.isBlank() -> SetupActivity::class.java
                else -> MainActivity::class.java
            }
            startActivity(Intent(this, next))
            finish()
        }, 350L)
    }
}
