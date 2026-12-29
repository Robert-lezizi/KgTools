package com.mchx.kgtools.modules.leaveapply.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.mchx.kgtools.R
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.core.ModuleRegistry
import com.mchx.kgtools.databinding.ActivityLeaveApplyBinding
import com.mchx.kgtools.modules.leaveapply.api.LeaveCalc
import com.mchx.kgtools.modules.leaveapply.api.LeaveForm
import com.mchx.kgtools.modules.leaveapply.api.LeaveType
import com.mchx.kgtools.modules.leaveapply.api.LeaveUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** 请假申请表单：填写并提交请假 */
class LeaveApplyActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLeaveApplyBinding

    private val service by lazy { ModuleRegistry.leave }

    private var types: List<LeaveType> = emptyList()

    private var selectedType: LeaveType? = null

    private var startMillis = 0L

    private var endMillis = 0L

    private var user: LeaveUser? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLeaveApplyBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.rgParentAudit.check(R.id.rbParentYes)
        binding.rgOut.check(R.id.rbOutYes)
        binding.rgOut.setOnCheckedChangeListener { _, _ -> updateDuration() }

        binding.rowType.setOnClickListener { chooseType() }
        binding.rowStart.setOnClickListener {
            pickTime(startMillis.takeIf { it > 0L } ?: LeaveCalc.now()) { picked ->
                startMillis = picked
                if (endMillis <= startMillis) endMillis = startMillis + 3600000L
                renderTime()
            }
        }
        binding.rowEnd.setOnClickListener {
            pickTime(endMillis.takeIf { it > 0L } ?: (startMillis + 3600000L).takeIf { startMillis > 0L } ?: LeaveCalc.now()) { picked ->
                endMillis = picked
                renderTime()
            }
        }
        binding.btnSubmit.setOnClickListener { submit() }

        load()
    }

    /** 加载请假类型与请假人信息 */
    private fun load() {
        lifecycleScope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    service.types() to service.user()
                }
                types = data.first
                user = data.second
                binding.tvName.text = data.second.name.ifBlank { "—" }
                binding.tvStudentNo.text = data.second.studentNo.ifBlank { "—" }
                if (data.second.studentId.isBlank()) {
                    toast(getString(R.string.apply_no_student))
                }
            } catch (e: ApiException) {
                toast(e.info)
            } catch (e: Exception) {
                toast(getString(R.string.common_network_error))
            }
        }
    }

    /** 选择请假类型 */
    private fun chooseType() {
        if (types.isEmpty()) {
            toast(getString(R.string.apply_type_loading))
            return
        }
        val names = types.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.apply_type)
            .setItems(names) { _, which ->
                selectedType = types[which]
                binding.tvTypeValue.text = types[which].name
                binding.tvTypeValue.setTextColor(getColor(R.color.text_primary))
            }
            .show()
    }

    /** 依次选择日期与时间 */
    private fun pickTime(current: Long, onPicked: (Long) -> Unit) {
        val calendar = Calendar.getInstance().apply { timeInMillis = current }
        DatePickerDialog(
            this,
            { _, year, month, day ->
                TimePickerDialog(
                    this,
                    { _, hour, minute ->
                        val picked = Calendar.getInstance().apply {
                            set(Calendar.YEAR, year)
                            set(Calendar.MONTH, month)
                            set(Calendar.DAY_OF_MONTH, day)
                            set(Calendar.HOUR_OF_DAY, hour)
                            set(Calendar.MINUTE, minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        onPicked(picked.timeInMillis)
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    true
                ).show()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    /** 刷新时间与时长展示 */
    private fun renderTime() {
        binding.tvStartValue.text = if (startMillis > 0L) LeaveCalc.format(startMillis) else getString(R.string.apply_please_choose)
        binding.tvEndValue.text = if (endMillis > 0L) LeaveCalc.format(endMillis) else getString(R.string.apply_please_choose)
        binding.tvStartValue.setTextColor(getColor(if (startMillis > 0L) R.color.text_primary else R.color.text_muted))
        binding.tvEndValue.setTextColor(getColor(if (endMillis > 0L) R.color.text_primary else R.color.text_muted))
        updateDuration()
    }

    /** 刷新请假时长 */
    private fun updateDuration() {
        val hours = LeaveCalc.hours(startMillis, endMillis)
        binding.tvDuration.text = if (hours > 0.0) {
            LeaveCalc.durationText(hours)
        } else {
            getString(R.string.apply_duration_none)
        }
    }

    /** 校验并提交请假 */
    private fun submit() {
        val type = selectedType ?: run {
            toast(getString(R.string.apply_please_choose) + getString(R.string.apply_type))
            return
        }
        val out = binding.rgOut.checkedRadioButtonId == R.id.rbOutYes
        val address = binding.etAddress.text?.toString()?.trim().orEmpty()
        val remark = binding.etRemark.text?.toString()?.trim().orEmpty()
        val issues = LeaveCalc.validate(type.value, startMillis, endMillis, out, address, remark)
        if (issues.isNotEmpty()) {
            toast(issues.first().text)
            return
        }
        val data = user
        if (data == null || data.studentId.isBlank()) {
            toast(getString(R.string.apply_no_student))
            return
        }
        val form = LeaveForm(
            type = type.value,
            start = startMillis,
            end = endMillis,
            parentAudit = binding.rgParentAudit.checkedRadioButtonId == R.id.rbParentYes,
            out = out,
            address = if (out) address else "",
            remark = remark
        )
        binding.btnSubmit.isEnabled = false
        binding.btnSubmit.text = getString(R.string.apply_submitting)
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { service.submit(form, data) }
                toast(getString(R.string.apply_submit_done))
                finish()
            } catch (e: ApiException) {
                toast(e.info)
            } catch (e: Exception) {
                toast(getString(R.string.apply_submit_failed))
            } finally {
                binding.btnSubmit.isEnabled = true
                binding.btnSubmit.text = getString(R.string.apply_submit)
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
