package com.mchx.kgtools.modules.evaluation.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.mchx.kgtools.R
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.core.ModuleRegistry
import com.mchx.kgtools.databinding.ActivityEvaluationBinding
import com.mchx.kgtools.databinding.ItemEvalTeacherBinding
import com.mchx.kgtools.modules.evaluation.api.EvalPage
import com.mchx.kgtools.modules.evaluation.api.EvalTeacher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 教学评价：教师列表与一键提交 */
class EvaluationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEvaluationBinding

    private val service by lazy { ModuleRegistry.evaluation }

    private var page: EvalPage? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEvaluationBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.swipeRefresh.setColorSchemeResources(R.color.primary)
        binding.swipeRefresh.setOnRefreshListener { load() }
        binding.btnSubmitAll.setOnClickListener { confirmSubmitAll() }
        bindSteps(1)
        load()
    }

    override fun onResume() {
        super.onResume()
        if (page != null) load()
    }

    /** 加载评教首页 */
    private fun load() {
        binding.tvError.isVisible = false
        if (!binding.swipeRefresh.isRefreshing) binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            try {
                val data = withContext(Dispatchers.IO) { service.load() }
                page = data
                render(data)
            } catch (e: ApiException) {
                showError(e.info)
            } catch (e: Exception) {
                showError(getString(R.string.common_network_error))
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    /** 渲染教师列表 */
    private fun render(data: EvalPage) {
        binding.tvBatch.text = data.batch.name.ifBlank { getString(R.string.eval_batch_default) }
        binding.tvBatchRange.isVisible = data.batch.range.isNotBlank()
        binding.tvBatchRange.text = data.batch.range
        binding.tvTodo.text = getString(R.string.eval_todo_count, data.todoCount)
        binding.tvEmpty.isVisible = data.teachers.isEmpty()
        binding.teacherList.isVisible = data.teachers.isNotEmpty()

        binding.teacherList.removeAllViews()
        data.teachers.forEachIndexed { index, teacher ->
            val item = ItemEvalTeacherBinding.inflate(
                LayoutInflater.from(this),
                binding.teacherList,
                false
            )
            item.tvName.text = getString(R.string.eval_teacher_role, teacher.name, teacher.roleText)
            item.tvStatus.text = if (teacher.done) {
                getString(R.string.eval_status_done)
            } else {
                getString(R.string.eval_status_todo)
            }
            item.tvStatus.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (teacher.done) R.color.primary else R.color.text_muted
                )
            )
            item.divider.isVisible = index < data.teachers.lastIndex
            item.rowContent.setOnClickListener { openForm(data, teacher) }
            binding.teacherList.addView(item.root)
        }

        binding.btnSubmitAll.isVisible = data.allDone
        bindSteps(1)
    }

    /** 打开单个教师的问卷 */
    private fun openForm(data: EvalPage, teacher: EvalTeacher) {
        startActivity(
            Intent(this, EvaluationFormActivity::class.java)
                .putExtra(EvaluationFormActivity.EXTRA_TEACHER_ID, teacher.id)
                .putExtra(EvaluationFormActivity.EXTRA_TEACHER_NAME, teacher.name)
                .putExtra(EvaluationFormActivity.EXTRA_BATCH_ID, teacher.batchId)
                .putExtra(EvaluationFormActivity.EXTRA_DESCRIPTION, teacher.description)
                .putExtra(EvaluationFormActivity.EXTRA_STUDENT_ID, data.student.id)
        )
    }

    /** 一键提交整批评教 */
    private fun confirmSubmitAll() {
        val data = page ?: return
        if (!data.allDone) {
            toast(getString(R.string.eval_submit_need_all, data.todoCount))
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.eval_submit_all)
            .setMessage(R.string.eval_submit_all_confirm)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.common_confirm) { _, _ -> submitAll(data) }
            .show()
    }

    private fun submitAll(data: EvalPage) {
        binding.btnSubmitAll.isEnabled = false
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    service.submitAll(data.batchId, data.student.id)
                }
                toast(getString(R.string.eval_submit_all_done))
                load()
            } catch (e: ApiException) {
                toast(e.info)
            } catch (e: Exception) {
                toast(getString(R.string.common_network_error))
            } finally {
                binding.btnSubmitAll.isEnabled = true
            }
        }
    }

    /** 绑定步骤条，1 评教信息 2 评教问题 3 完成评教 */
    private fun bindSteps(active: Int) {
        val steps = binding.steps
        val circles = listOf(steps.step1Circle, steps.step2Circle, steps.step3Circle)
        val labels = listOf(steps.step1Label, steps.step2Label, steps.step3Label)
        circles.forEachIndexed { index, circle ->
            val current = index + 1 == active
            circle.setBackgroundResource(
                if (current) R.drawable.bg_step_active else R.drawable.bg_step_inactive
            )
            circle.setTextColor(
                ContextCompat.getColor(this, if (current) R.color.white else R.color.text_muted)
            )
            labels[index].setTextColor(
                ContextCompat.getColor(this, if (current) R.color.primary else R.color.text_muted)
            )
        }
    }

    private fun showError(message: String) {
        binding.tvError.text = message.ifBlank { getString(R.string.common_network_error) }
        binding.tvError.isVisible = true
    }

    private fun toast(message: String) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()
    }
}
