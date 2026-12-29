package com.mchx.kgtools.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.mchx.kgtools.R
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.databinding.ActivityMainBinding
import com.mchx.kgtools.modules.dormscore.ui.DormFragment
import com.mchx.kgtools.modules.classdorm.ui.ClassFragment
import com.mchx.kgtools.modules.classleave.ui.LeaveFragment
import com.mchx.kgtools.modules.profile.ui.ProfileFragment
import com.mchx.kgtools.modules.update.ui.UpdateCenter
import com.mchx.kgtools.work.Scheduler
import io.github.releasekite.ReleaseKite
import kotlinx.coroutines.launch

/** 主界面 */

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Prefs
    private lateinit var updateCenter: UpdateCenter

    private val dormFragment = DormFragment()
    private val classFragment = ClassFragment()
    private val leaveFragment = LeaveFragment()
    private val profileFragment = ProfileFragment()

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) promptNotificationDenied()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        setupFragments()

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_class -> showFragment(TAG_CLASS)
                R.id.nav_leave -> showFragment(TAG_LEAVE)
                R.id.nav_me -> showFragment(TAG_ME)
                else -> showFragment(TAG_DORM)
            }
            true
        }

        val initialTab = intent.getStringExtra(EXTRA_TAB)
        binding.bottomNav.selectedItemId =
            if (initialTab == TAB_LEAVE) R.id.nav_leave else R.id.nav_dorm

        Scheduler.scheduleAll(this)
        Scheduler.ensurePeriodic(this)
        Scheduler.catchUp(this)
        requestNotificationPermission()
        promptExactAlarmIfNeeded()

        updateCenter = UpdateCenter(this)
        updateCenter.attach()
        if (ReleaseKite.isInitialized()) ReleaseKite.manager.onAppEntered()
    }

    override fun onStart() {
        super.onStart()
        if (ReleaseKite.isInitialized()) ReleaseKite.onForeground()
    }

    override fun onStop() {
        super.onStop()
        if (ReleaseKite.isInitialized()) ReleaseKite.onBackground()
    }

    override fun onResume() {
        super.onResume()

        if (ReleaseKite.isInitialized()) ReleaseKite.manager.onAppResumed()
        Scheduler.scheduleAll(this)
        Scheduler.ensurePeriodic(this)
        Scheduler.catchUp(this)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.getStringExtra(EXTRA_TAB) == TAB_LEAVE) {
            binding.bottomNav.selectedItemId = R.id.nav_leave
        } else {
            binding.bottomNav.selectedItemId = R.id.nav_dorm
        }
    }

    private fun setupFragments() {
        val manager = supportFragmentManager
        if (manager.findFragmentByTag(TAG_DORM) != null) {
            showFragment(TAG_DORM)
            return
        }
        manager.beginTransaction()
            .add(R.id.fragmentContainer, profileFragment, TAG_ME)
            .hide(profileFragment)
            .add(R.id.fragmentContainer, classFragment, TAG_CLASS)
            .hide(classFragment)
            .add(R.id.fragmentContainer, leaveFragment, TAG_LEAVE)
            .hide(leaveFragment)
            .add(R.id.fragmentContainer, dormFragment, TAG_DORM)
            .commitNow()
    }

    private fun showFragment(tag: String) {
        val manager = supportFragmentManager
        val target: Fragment = manager.findFragmentByTag(tag) ?: return
        manager.beginTransaction().apply {
            listOf(TAG_DORM, TAG_CLASS, TAG_LEAVE, TAG_ME).forEach { name ->
                val fragment = manager.findFragmentByTag(name) ?: return@forEach
                if (fragment === target) show(fragment) else hide(fragment)
            }
        }.commitAllowingStateLoss()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun promptExactAlarmIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val manager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        if (manager.canScheduleExactAlarms()) return
        if (prefs.exactAlarmPrompted) return
        prefs.exactAlarmPrompted = true
        AlertDialog.Builder(this)
            .setTitle(R.string.exact_alarm_dialog_title)
            .setMessage(R.string.exact_alarm_dialog_message)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.exact_alarm_dialog_open) { _, _ ->
                openExactAlarmSettings()
            }
            .show()
    }

    private fun promptNotificationDenied() {
        if (prefs.notifyDeniedPrompted) return
        prefs.notifyDeniedPrompted = true
        AlertDialog.Builder(this)
            .setTitle(R.string.notify_denied_dialog_title)
            .setMessage(R.string.notify_denied_dialog_message)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.notify_denied_dialog_open) { _, _ ->
                openNotificationSettings()
            }
            .show()
    }

    private fun openExactAlarmSettings() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (_: Exception) {
            openAppSettings()
        }
    }

    private fun openNotificationSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        } catch (_: Exception) {
            openAppSettings()
        }
    }

    private fun openAppSettings() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (_: Exception) {
        }
    }

    companion object {
        const val EXTRA_TAB = "extra_tab"
        const val TAB_DORM = "dorm"
        const val TAB_LEAVE = "leave"

        private const val TAG_DORM = "dorm"
        private const val TAG_CLASS = "class"
        private const val TAG_LEAVE = "leave"
        private const val TAG_ME = "me"
    }
}
