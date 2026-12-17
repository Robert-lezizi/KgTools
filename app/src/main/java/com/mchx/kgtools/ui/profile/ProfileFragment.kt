package com.mchx.kgtools.ui.profile

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.mchx.kgtools.BuildConfig
import com.mchx.kgtools.R
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.databinding.FragmentProfileBinding
import com.mchx.kgtools.ui.AboutActivity
import com.mchx.kgtools.ui.LoginActivity
import com.mchx.kgtools.ui.SetupActivity
import com.mchx.kgtools.util.KeepAlive
import com.mchx.kgtools.work.Notifier
import com.mchx.kgtools.work.Scheduler
import java.util.Locale

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var prefs: Prefs

    private val twoDigit = object : NumberPicker.Formatter {
        override fun format(value: Int): String = String.format(Locale.CHINA, "%02d", value)
    }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (_binding != null) {
                refreshStatus()
                if (!granted) {
                    toast(getString(R.string.me_permission_off))
                }
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())

        binding.tvVersion.text = "v" + BuildConfig.VERSION_NAME

        bindNotifySwitches()

        binding.rowMorningTime.setOnClickListener { showTimePicker(1) }
        binding.rowAfternoonTime.setOnClickListener { showTimePicker(2) }
        binding.rowPermission.setOnClickListener { onPermissionClicked() }
        binding.rowExactAlarm.setOnClickListener { openExactAlarmSettings() }
        binding.rowBackgroundRun.setOnClickListener { openBackgroundRun() }
        binding.rowAutoStart.setOnClickListener { openAutoStart() }
        binding.rowBatteryWhitelist.setOnClickListener { requestBatteryWhitelist() }
        binding.rowLockBackground.setOnClickListener { showLockBackgroundDialog() }
        binding.rowReselect.setOnClickListener {
            startActivity(
                Intent(requireContext(), SetupActivity::class.java)
                    .putExtra(SetupActivity.EXTRA_FROM_PROFILE, true)
            )
        }
        binding.rowAbout.setOnClickListener {
            startActivity(Intent(requireContext(), AboutActivity::class.java))
        }
        binding.btnLogout.setOnClickListener { confirmLogout() }

        refreshStatus()
        bindProfile()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            refreshStatus()
            bindProfile()
        }
    }

    private fun bindProfile() {
        val displayName = prefs.realName.ifBlank { prefs.account }
        binding.tvName.text = displayName
        binding.tvAvatar.text = displayName.take(1)
        binding.tvAccount.text = buildString {
            append(prefs.account)
            if (prefs.className.isNotBlank()) {
                append(" · ")
                append(prefs.className)
            }
        }
        binding.tvClass.text = prefs.className
        binding.tvRoom.text = if (prefs.roomId.isBlank()) {
            getString(R.string.dorm_day_student)
        } else {
            "${prefs.buildingName} ${prefs.roomName}".trim()
        }
    }

    // ---------------------------------------------------------------- 通知开关

    private fun bindNotifySwitches() {
        binding.switchMorning.setOnCheckedChangeListener(null)
        binding.switchAfternoon.setOnCheckedChangeListener(null)

        binding.switchMorning.isChecked = prefs.notifyMorning
        binding.switchAfternoon.isChecked = prefs.notifyAfternoon

        binding.switchMorning.setOnCheckedChangeListener { _, _ ->
            prefs.notifyMorning = binding.switchMorning.isChecked
            onNotifySettingChanged()
        }
        binding.switchAfternoon.setOnCheckedChangeListener { _, _ ->
            prefs.notifyAfternoon = binding.switchAfternoon.isChecked
            onNotifySettingChanged()
        }

        applyTimeRowState()
    }

    private fun onNotifySettingChanged() {
        bindNotifySwitches()
        Scheduler.scheduleAll(requireContext())
        refreshStatus()
    }

    /** 某个时段关闭时，把对应的时间行置灰且不可点击。 */
    private fun applyTimeRowState() {
        applyTimeRow(binding.rowMorningTime, prefs.notifyMorning)
        applyTimeRow(binding.rowAfternoonTime, prefs.notifyAfternoon)
    }

    private fun applyTimeRow(row: View, enabled: Boolean) {
        row.isEnabled = enabled
        row.alpha = if (enabled) 1f else 0.4f
    }

    // ---------------------------------------------------------------- 状态刷新

    private fun refreshStatus() {
        val context = requireContext()
        val notifyOn = Notifier.canNotifyDorm(context)
        binding.tvPermissionStatus.text = getString(
            if (notifyOn) R.string.me_permission_on else R.string.me_permission_off
        )
        binding.tvPermissionStatus.setTextColor(
            ContextCompat.getColor(
                context,
                if (notifyOn) R.color.success else R.color.danger
            )
        )

        binding.tvNextTrigger.text = getString(
            R.string.me_next_trigger_prefix,
            nextTriggerItem(1),
            nextTriggerItem(2)
        )

        val lastCheck = prefs.lastCheck
        binding.tvLastCheck.text = if (lastCheck.isBlank()) {
            getString(R.string.me_last_check_empty)
        } else {
            getString(R.string.me_last_check, lastCheck)
        }

        binding.tvMorningTime.text = prefs.notifyTimeText(1)
        binding.tvAfternoonTime.text = prefs.notifyTimeText(2)

        val backgroundRun = KeepAlive.isBackgroundRunAllowed(context)
        binding.tvBackgroundRunStatus.text = getString(
            if (backgroundRun == true) R.string.me_status_on else R.string.me_status_go_settings
        )
        binding.tvBackgroundRunStatus.setTextColor(
            ContextCompat.getColor(
                context,
                if (backgroundRun == true) R.color.success else R.color.warning
            )
        )

        val whitelisted = KeepAlive.isIgnoringBatteryOptimizations(context)
        binding.tvBatteryStatus.text = getString(
            if (whitelisted) R.string.me_battery_whitelist_on
            else R.string.me_battery_whitelist_off
        )
        binding.tvBatteryStatus.setTextColor(
            ContextCompat.getColor(
                context,
                if (whitelisted) R.color.success else R.color.warning
            )
        )

        val exact = exactAlarmAllowed(context)
        binding.tvExactStatus.text = getString(
            if (exact) R.string.me_exact_alarm_on else R.string.me_exact_alarm_off
        )
        binding.tvExactStatus.setTextColor(
            ContextCompat.getColor(
                context,
                if (exact) R.color.success else R.color.warning
            )
        )
    }

    // ---------------------------------------------------------------- 权限与系统设置

    private fun onPermissionClicked() {
        val context = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        try {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        } catch (_: Exception) {
            openAppSettings()
        }
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            toast(getString(R.string.me_exact_alarm_on))
            return
        }
        if (exactAlarmAllowed(requireContext())) {
            toast(getString(R.string.me_exact_alarm_on))
            return
        }
        try {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:${requireContext().packageName}")
                )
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
                    Uri.parse("package:${requireContext().packageName}")
                )
            )
        } catch (_: Exception) {
            toast(getString(R.string.common_unknown_error))
        }
    }

    // ---------------------------------------------------------------- 时间滚轮

    private fun showTimePicker(session: Int) {
        val context = requireContext()
        val view = layoutInflater.inflate(R.layout.dialog_time_picker, null)
        val npHour = view.findViewById<NumberPicker>(R.id.npHour)
        val npMinute = view.findViewById<NumberPicker>(R.id.npMinute)
        val tvPeriod = view.findViewById<TextView>(R.id.tvPeriod)

        npHour.minValue = 1
        npHour.maxValue = 12
        npHour.wrapSelectorWheel = true
        npHour.setFormatter(twoDigit)

        npMinute.minValue = 0
        npMinute.maxValue = 59
        npMinute.wrapSelectorWheel = true
        npMinute.setFormatter(twoDigit)

        val hour24 = prefs.notifyHour(session)
        var amPm = if (hour24 < 12) 0 else 1
        npHour.value = toHour12(hour24)
        npMinute.value = prefs.notifyMinute(session)

        fun renderPeriod() {
            tvPeriod.text = getString(if (amPm == 0) R.string.me_time_am else R.string.me_time_pm)
        }
        renderPeriod()

        // 小时轮盘是 1~12 循环：从 12 滚到 1 或从 1 滚回 12 时，自动切换上午/下午。
        npHour.setOnValueChangedListener { _, oldValue, newValue ->
            if ((oldValue == 12 && newValue == 1) || (oldValue == 1 && newValue == 12)) {
                amPm = 1 - amPm
                renderPeriod()
            }
        }
        // 也可以直接点「上午 / 下午」手动切换。
        tvPeriod.setOnClickListener {
            amPm = 1 - amPm
            renderPeriod()
        }

        val label = getString(
            if (session == 1) R.string.me_notify_time_morning else R.string.me_notify_time_afternoon
        )

        AlertDialog.Builder(context)
            .setTitle(getString(R.string.me_notify_time_title, label))
            .setView(view)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.common_confirm) { _, _ ->
                prefs.setNotifyTime(session, toHour24(amPm, npHour.value), npMinute.value)
                // 允许“刚刚/一分钟内”的时间立即触发一次，方便自测。
                Scheduler.scheduleAll(context, allowGrace = true)
                if (_binding != null) {
                    applyTimeRowState()
                    refreshStatus()
                }
                toast(getString(R.string.me_notify_time_saved))
            }
            .show()
    }

    /** 单个时段的「下次自动获取」描述。 */
    private fun nextTriggerItem(session: Int): String {
        val label = getString(if (session == 1) R.string.me_time_am else R.string.me_time_pm)
        val value = if (prefs.notifyEnabled(session)) {
            Scheduler.nextTriggerText(prefs, session)
        } else {
            getString(R.string.me_next_trigger_closed)
        }
        return getString(R.string.me_next_trigger_item, label, value)
    }

    /** 24 小时制 -> 12 小时制（0 点显示为 12）。 */
    private fun toHour12(hour24: Int): Int = when {
        hour24 == 0 -> 12
        hour24 <= 12 -> hour24
        else -> hour24 - 12
    }

    /** 12 小时制 + 上午/下午 -> 24 小时制。 */
    private fun toHour24(amPm: Int, hour12: Int): Int = if (amPm == 0) {
        if (hour12 == 12) 0 else hour12
    } else {
        if (hour12 == 12) 12 else hour12 + 12
    }

    // ---------------------------------------------------------------- 保活

    private fun openBackgroundRun() {
        val context = requireContext()
        if (KeepAlive.isBackgroundRunAllowed(context) == true) {
            toast(getString(R.string.me_status_on))
            return
        }
        if (KeepAlive.openBackgroundRunSettings(context)) return
        toast(getString(R.string.me_keepalive_no_page))
        KeepAlive.openAppDetails(context)
    }

    private fun openAutoStart() {
        if (KeepAlive.openAutoStart(requireContext())) return
        toast(getString(R.string.me_keepalive_no_page))
        KeepAlive.openAppDetails(requireContext())
    }

    private fun requestBatteryWhitelist() {
        val context = requireContext()
        if (KeepAlive.isIgnoringBatteryOptimizations(context)) {
            toast(getString(R.string.me_battery_whitelist_on))
            return
        }
        if (KeepAlive.requestIgnoreBatteryOptimizations(context)) return
        toast(getString(R.string.me_keepalive_no_page))
        KeepAlive.openAppDetails(context)
    }

    private fun showLockBackgroundDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.me_lock_background)
            .setMessage(R.string.me_lock_background_dialog)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.me_lock_background_open) { _, _ ->
                if (KeepAlive.openBackgroundManager(requireContext())) return@setPositiveButton
                toast(getString(R.string.me_keepalive_no_page))
                KeepAlive.openAppDetails(requireContext())
            }
            .show()
    }

    // ---------------------------------------------------------------- 退出登录

    private fun confirmLogout() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.me_logout_title)
            .setMessage(R.string.me_logout_confirm)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.me_logout) { _, _ ->
                val context = requireContext()
                Scheduler.cancelAll(context)
                prefs.clear()
                startActivity(
                    Intent(context, LoginActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
                requireActivity().finish()
            }
            .show()
    }

    private fun exactAlarmAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return false
        return manager.canScheduleExactAlarms()
    }

    private fun toast(message: String) {
        if (_binding == null) return
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
