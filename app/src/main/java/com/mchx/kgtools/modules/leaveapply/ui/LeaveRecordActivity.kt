package com.mchx.kgtools.modules.leaveapply.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.mchx.kgtools.R
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.core.ModuleRegistry
import com.mchx.kgtools.databinding.ActivityLeaveRecordBinding
import com.mchx.kgtools.modules.leaveapply.api.LeaveRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 请假申请：我的请假记录列表 */
class LeaveRecordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLeaveRecordBinding

    private val service by lazy { ModuleRegistry.leave }

    private val adapter = LeaveApplyAdapter { record -> showDetail(record) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLeaveRecordBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.recyclerRecords.layoutManager = LinearLayoutManager(this)
        binding.recyclerRecords.adapter = adapter
        binding.swipeRefresh.setColorSchemeResources(R.color.primary)
        binding.swipeRefresh.setOnRefreshListener { load() }
        binding.btnNew.setOnClickListener {
            startActivity(Intent(this, LeaveApplyActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) load()
    }

    /** 拉取我的请假记录 */
    private fun load() {
        binding.tvError.isVisible = false
        if (!binding.swipeRefresh.isRefreshing) binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            try {
                val records = withContext(Dispatchers.IO) { service.records() }
                adapter.submit(records)
                binding.tvEmpty.isVisible = records.isEmpty()
                binding.recyclerRecords.isVisible = records.isNotEmpty()
            } catch (e: ApiException) {
                showError(e.info)
            } catch (e: Exception) {
                showError(getString(R.string.apply_records_failed))
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    /** 查看请假详情 */
    private fun showDetail(record: LeaveRecord) {
        val message = buildString {
            append(getString(R.string.apply_record_person)).append("：").append(record.applicant).append('\n')
            append(getString(R.string.apply_type)).append("：").append(record.typeName).append('\n')
            append(getString(R.string.apply_start)).append("：").append(record.start).append('\n')
            append(getString(R.string.apply_end)).append("：").append(record.end).append('\n')
            append(getString(R.string.apply_duration)).append("：")
                .append(record.hoursText).append(" 小时").append('\n')
            if (record.address.isNotBlank()) {
                append(getString(R.string.apply_address)).append("：").append(record.address).append('\n')
            }
            append(getString(R.string.apply_remark)).append("：").append(record.remark).append('\n')
            append("审核状态：").append(record.statusText)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.apply_record_title)
            .setMessage(message)
            .setPositiveButton(R.string.common_confirm, null)
            .show()
    }

    private fun showError(message: String) {
        binding.tvError.text = message.ifBlank { getString(R.string.apply_records_failed) }
        binding.tvError.isVisible = true
    }
}
