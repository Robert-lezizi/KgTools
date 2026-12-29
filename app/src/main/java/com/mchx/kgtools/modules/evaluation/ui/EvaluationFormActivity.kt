package com.mchx.kgtools.modules.evaluation.ui

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.RadioButton
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.mchx.kgtools.R
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.core.ModuleRegistry
import com.mchx.kgtools.databinding.ActivityEvalFormBinding
import com.mchx.kgtools.databinding.ItemEvalQuestionBinding
import com.mchx.kgtools.modules.evaluation.api.EvalOption
import com.mchx.kgtools.modules.evaluation.api.EvalQuestion
import com.mchx.kgtools.modules.evaluation.api.EvalTeacher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 教学评价表单：按题目分组展示选项并保存 */
class EvaluationFormActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEvalFormBinding

    private val service by lazy { ModuleRegistry.evaluation }

    private var questions: List<EvalQuestion> = emptyList()

    private val selections = LinkedHashMap<Int, EvalOption>()

    private var teacherId = ""
    private var teacherName = ""
    private var batchId = ""
    private var description = ""
    private var studentId = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEvalFormBinding.inflate(layoutInflater)
        setContentView(binding.root)
        teacherId = intent.getStringExtra(EXTRA_TEACHER_ID).orEmpty()
        teacherName = intent.getStringExtra(EXTRA_TEACHER_NAME).orEmpty()
        batchId = intent.getStringExtra(EXTRA_BATCH_ID).orEmpty()
        description = intent.getStringExtra(EXTRA_DESCRIPTION).orEmpty()
        studentId = intent.getStringExtra(EXTRA_STUDENT_ID).orEmpty()

        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.title = getString(R.string.eval_form_title_of, teacherName)
        binding.btnSave.setOnClickListener { save() }
        bindSteps(2)
        load()
    }

    /** 加载教师问卷 */
    private fun load() {
        binding.tvError.isVisible = false
        binding.btnSave.isEnabled = false
        lifecycleScope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    service.questions(teacherId, batchId)
                }
                questions = data
                render(data)
            } catch (e: ApiException) {
                showError(e.info)
            } catch (e: Exception) {
                showError(getString(R.string.common_network_error))
            } finally {
                binding.btnSave.isEnabled = true
            }
        }
    }

    /** 渲染题目与选项 */
    private fun render(data: List<EvalQuestion>) {
        binding.questionContainer.removeAllViews()
        binding.tvEmpty.isVisible = data.isEmpty()
        binding.etComment.setText(description)

        data.forEachIndexed { index, question ->
            val item = ItemEvalQuestionBinding.inflate(
                LayoutInflater.from(this),
                binding.questionContainer,
                false
            )
            item.tvQuestion.text = getString(R.string.eval_question_index, index + 1, question.title)
            val tint = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.primary)
            )
            question.options.forEachIndexed { optionIndex, option ->
                val radio = RadioButton(this).apply {
                    id = View.generateViewId()
                    text = getString(
                        R.string.eval_option_fmt,
                        ('A' + optionIndex).toString(),
                        option.label
                    )
                    textSize = 14f
                    setTextColor(ContextCompat.getColor(this@EvaluationFormActivity, R.color.text_secondary))
                    buttonTintList = tint
                    gravity = Gravity.CENTER_VERTICAL
                    minHeight = 44
                    isChecked = option.selected
                    setPadding(0, 8, 0, 8)
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) selections[index] = option
                    }
                }
                if (option.selected) selections[index] = option
                item.rgOptions.addView(radio)
            }
            binding.questionContainer.addView(item.root)
        }
    }

    /** 校验并保存评价 */
    private fun save() {
        if (questions.isEmpty()) {
            toast(getString(R.string.eval_question_empty))
            return
        }
        val missing = questions.indices.count { selections[it] == null }
        if (missing > 0) {
            toast(getString(R.string.eval_question_missing, missing))
            return
        }
        val ordered = questions.mapIndexedNotNull { index, question ->
            selections[index]?.let { question to it }
        }
        val teacher = EvalTeacher(
            id = teacherId,
            name = teacherName,
            batchId = batchId,
            submitted = false,
            finished = false,
            description = description,
            note = ""
        )
        binding.btnSave.isEnabled = false
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    service.save(
                        teacher = teacher,
                        studentId = studentId,
                        description = binding.etComment.text?.toString()?.trim().orEmpty(),
                        selections = ordered
                    )
                }
                toast(getString(R.string.eval_save_done))
                finish()
            } catch (e: ApiException) {
                toast(e.info)
            } catch (e: Exception) {
                toast(getString(R.string.common_network_error))
            } finally {
                binding.btnSave.isEnabled = true
            }
        }
    }

    /** 绑定步骤条，当前处于第 2 步 */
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

    companion object {
        const val EXTRA_TEACHER_ID = "extra_teacher_id"
        const val EXTRA_TEACHER_NAME = "extra_teacher_name"
        const val EXTRA_BATCH_ID = "extra_batch_id"
        const val EXTRA_DESCRIPTION = "extra_description"
        const val EXTRA_STUDENT_ID = "extra_student_id"
    }
}
