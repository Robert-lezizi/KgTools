package com.mchx.kgtools.modules.dormscore.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.mchx.kgtools.R
import com.mchx.kgtools.data.DormRecord
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.modules.dormscore.api.DormService
import com.mchx.kgtools.databinding.FragmentDormBinding
import com.mchx.kgtools.databinding.ViewSessionBinding
import com.mchx.kgtools.util.Fmt
import com.mchx.kgtools.work.Notifier
import com.mchx.kgtools.work.Scheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 查寝 */

class DormFragment : Fragment() {

    private var _binding: FragmentDormBinding? = null
    private val binding get() = _binding!!

    private lateinit var prefs: Prefs
    private lateinit var repository: DormService

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDormBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        repository = DormService(requireContext())

        binding.tvRoom.text = roomTitle()
        binding.tvClass.text = prefs.className
        binding.swipeRefresh.setColorSchemeResources(R.color.primary)
        binding.swipeRefresh.setOnRefreshListener { load() }
        binding.btnRefresh.setOnClickListener { load() }

        updateNotifyTip()

        binding.cardMorning.tvTitle.text = getString(R.string.dorm_morning)
        binding.cardAfternoon.tvTitle.text = getString(R.string.dorm_afternoon)

        load()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            binding.tvRoom.text = roomTitle()
            binding.tvClass.text = prefs.className
            updateNotifyTip()
        }
    }

    private fun roomTitle(): String =
        if (prefs.roomId.isBlank()) getString(R.string.dorm_day_student)
        else "${prefs.buildingName} ${prefs.roomName}"

    private fun updateNotifyTip() {
        val context = requireContext()
        val tip = binding.tvNotifyTip
        val box = binding.layoutNotifyTip
        when {
            prefs.roomId.isBlank() -> {
                box.visibility = View.VISIBLE
                tip.text = getString(R.string.dorm_day_tip)
                tip.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                tip.isClickable = false
                tip.setOnClickListener(null)
            }
            !Notifier.canNotifyDorm(context) -> {
                box.visibility = View.VISIBLE
                tip.text = getString(R.string.dorm_notify_tip_no_permission)
                tip.setTextColor(ContextCompat.getColor(context, R.color.danger))
                tip.isClickable = true
                tip.setOnClickListener { openNotificationSettings() }
            }
            !exactAlarmAllowed(context) -> {
                box.visibility = View.VISIBLE
                tip.text = getString(R.string.dorm_notify_tip_inexact)
                tip.setTextColor(ContextCompat.getColor(context, R.color.warning))
                tip.isClickable = true
                tip.setOnClickListener { openExactAlarmSettings() }
            }
            else -> {
                box.visibility = View.GONE
                tip.setOnClickListener(null)
            }
        }
    }

    private fun exactAlarmAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return false
        return manager.canScheduleExactAlarms()
    }

    private fun openNotificationSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().packageName)
            )
        } catch (_: Exception) {
            openAppSettings()
        }
    }

    private fun openExactAlarmSettings() {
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
        }
    }

    private fun load() {
        binding.tvError.visibility = View.GONE
        if (!binding.swipeRefresh.isRefreshing) binding.swipeRefresh.isRefreshing = true

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val records = withContext(Dispatchers.IO) { repository.dormRecords() }
                val today = Fmt.today()
                val roomId = prefs.roomId
                val morning = records.firstOrNull {
                    it.roomId == roomId && it.dateOnly == today && it.session == 1
                }
                val afternoon = records.firstOrNull {
                    it.roomId == roomId && it.dateOnly == today && it.session == 2
                }
                bindSession(binding.cardMorning, morning)
                bindSession(binding.cardAfternoon, afternoon)
                binding.tvUpdated.text = getString(
                    R.string.dorm_updated_fmt,
                    Fmt.nowHM(),
                    Scheduler.nextTriggerText(prefs, 1),
                    Scheduler.nextTriggerText(prefs, 2)
                )
            } catch (e: Exception) {

                binding.tvError.text = (e as? ApiException)?.message
                    ?: getString(R.string.common_network_error)
                binding.tvError.visibility = View.VISIBLE
            } finally {
                _binding?.swipeRefresh?.isRefreshing = false
            }
        }
    }

    private fun bindSession(card: ViewSessionBinding, record: DormRecord?) {
        card.chipGroup.removeAllViews()
        if (record == null) {
            card.tvScore.text = "—"
            card.tvScore.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.text_muted)
            )
            card.tvMeta.text = getString(R.string.dorm_empty)
            card.tvRemark.visibility = View.GONE
            return
        }

        card.tvScore.text = record.scoreText
        card.tvScore.setTextColor(scoreColor(record.score))

        val meta = buildString {
            append(record.floor)
            append(' ')
            append(record.roomName)
            if (record.checker.isNotBlank()) {
                append(" · ")
                append(record.checker)
            }
            if (record.createDate.isNotBlank()) {
                append(" · ")
                append(Fmt.hm(record.createDate))
            }
        }
        card.tvMeta.text = meta

        if (record.deductions.isEmpty()) {
            addChip(card.chipGroup, getString(R.string.dorm_no_deduction), R.color.success)
        } else {
            record.deductions.forEach { item ->
                addChip(
                    card.chipGroup,
                    "${item.name} -${Fmt.score(item.score)}",
                    R.color.danger
                )
            }
        }

        if (record.remark.isBlank()) {
            card.tvRemark.visibility = View.GONE
        } else {
            card.tvRemark.visibility = View.VISIBLE
            card.tvRemark.text = getString(R.string.dorm_remark_fmt, record.remark)
        }
    }

    private fun addChip(group: ChipGroup, text: String, colorRes: Int) {
        val chip = Chip(requireContext())
        chip.text = text
        chip.isCheckable = false
        chip.isClickable = false
        chip.textSize = 11f
        chip.chipMinHeight = resources.displayMetrics.density * 28
        chip.setTextColor(ContextCompat.getColor(requireContext(), colorRes))
        chip.chipBackgroundColor = ColorStateList.valueOf(
            ContextCompat.getColor(requireContext(), R.color.chip_bg)
        )
        chip.chipStrokeWidth = 0f
        group.addView(chip)
    }

    private fun scoreColor(score: Double): Int {
        val colorRes = when {
            score >= 18.0 -> R.color.success
            score >= 15.0 -> R.color.warning
            else -> R.color.danger
        }
        return ContextCompat.getColor(requireContext(), colorRes)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
