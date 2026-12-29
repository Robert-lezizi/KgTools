package com.mchx.kgtools.modules.schedule.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.mchx.kgtools.R
import com.mchx.kgtools.core.school.Course
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.core.school.ScheduleState
import com.mchx.kgtools.modules.schedule.api.ScheduleService
import com.mchx.kgtools.databinding.ActivityScheduleBinding
import com.mchx.kgtools.databinding.ItemCourseBinding
import com.mchx.kgtools.util.Dates
import com.mchx.kgtools.util.Ymd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 课程表 */

class ScheduleActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScheduleBinding
    private lateinit var repository: ScheduleService
    private var date: Ymd = Dates.today()
    private var earliest: Ymd? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScheduleBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.swipeRefresh.setColorSchemeResources(R.color.primary)
        binding.swipeRefresh.setOnRefreshListener {
            repository.invalidate()
            load()
        }
        binding.btnPrevDay.setOnClickListener { shift(-1) }
        binding.btnNextDay.setOnClickListener { shift(1) }
        repository = ScheduleService(this)
        savedInstanceState?.getString(KEY_DATE)?.let { saved ->
            Dates.parse(saved)?.let { if (it <= Dates.today()) date = it }
        }
        updateNav()
        load()
        loadEarliest()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_DATE, Dates.key(date))
    }

    private fun loadEarliest() {
        lifecycleScope.launch {
            earliest = withContext(Dispatchers.IO) {
                runCatching { repository.terms().firstOrNull()?.start }.getOrNull()
            }
            updateNav()
        }
    }

    private fun shift(delta: Int) {
        val next = Dates.plusDays(date, delta)
        if (next > Dates.today()) return
        earliest?.let { if (next < it) return }
        date = next
        updateNav()
        load()
    }

    private fun updateNav() {
        val atToday = date >= Dates.today()
        binding.btnNextDay.isEnabled = !atToday
        binding.btnNextDay.alpha = if (atToday) 0.35f else 1f
        val atStart = earliest?.let { date <= it } ?: false
        binding.btnPrevDay.isEnabled = !atStart
        binding.btnPrevDay.alpha = if (atStart) 0.35f else 1f
    }

    private fun load() {
        binding.tvError.visibility = View.GONE
        if (!binding.swipeRefresh.isRefreshing) binding.swipeRefresh.isRefreshing = true
        val target = date
        lifecycleScope.launch {
            try {
                val state = withContext(Dispatchers.IO) { repository.schedule(target) }
                if (date == target) render(state)
            } catch (e: Exception) {
                if (date == target) {
                    binding.tvError.text = (e as? ApiException)?.message
                        ?: getString(R.string.common_network_error)
                    binding.tvError.visibility = View.VISIBLE
                }
            } finally {
                if (date == target) binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun dateText(day: Ymd): String =
        getString(R.string.schedule_date_fmt, Dates.short(day), Dates.weekdayCn(day))

    private fun render(state: ScheduleState) {
        binding.courseList.removeAllViews()
        binding.tvEmpty.visibility = View.GONE
        binding.tvHint.visibility = View.GONE
        binding.tvSource.visibility = View.VISIBLE

        when (state) {
            is ScheduleState.Ready -> {
                binding.tvDate.text = dateText(state.today)
                binding.tvMeta.text = getString(
                    R.string.schedule_meta_fmt,
                    state.term.name,
                    state.week
                )
                binding.tvSource.text = getString(R.string.schedule_source_class)
                if (state.courses.isEmpty()) {
                    showEmpty(
                        getString(R.string.schedule_empty),
                        getString(R.string.schedule_empty_hint)
                    )
                } else {
                    state.courses.forEach { addCourse(it) }
                }
            }

            is ScheduleState.Weekend -> {
                binding.tvDate.text = dateText(state.today)
                binding.tvMeta.text = getString(
                    R.string.schedule_meta_fmt,
                    state.term.name,
                    state.week
                )
                binding.tvSource.visibility = View.GONE
                showEmpty(getString(R.string.schedule_weekend), null)
            }

            is ScheduleState.Before -> {
                binding.tvDate.text = dateText(date)
                binding.tvMeta.text = getString(
                    R.string.schedule_term_range,
                    Dates.full(state.term.start),
                    Dates.full(state.term.end)
                )
                binding.tvSource.visibility = View.GONE
                showEmpty(getString(R.string.schedule_before_fmt, state.days), null)
            }

            is ScheduleState.Between -> {
                binding.tvDate.text = dateText(date)
                binding.tvMeta.text = getString(
                    R.string.schedule_term_range,
                    Dates.full(state.next.start),
                    Dates.full(state.next.end)
                )
                binding.tvSource.visibility = View.GONE
                showEmpty(getString(R.string.schedule_between_fmt, state.next.name, state.days), null)
            }

            is ScheduleState.After -> {
                binding.tvDate.text = dateText(date)
                binding.tvMeta.text = getString(
                    R.string.schedule_term_range,
                    Dates.full(state.term.start),
                    Dates.full(state.term.end)
                )
                binding.tvSource.visibility = View.GONE
                showEmpty(getString(R.string.schedule_after_fmt, state.term.name, state.days), null)
            }

            is ScheduleState.NoCalendar -> {
                binding.tvDate.text = dateText(date)
                binding.tvMeta.text = getString(
                    R.string.schedule_term_range,
                    Dates.full(state.term.start),
                    Dates.full(state.term.end)
                )
                binding.tvSource.visibility = View.GONE
                showEmpty(getString(R.string.schedule_no_calendar), null)
            }

            is ScheduleState.NoClass -> {
                binding.tvDate.text = dateText(date)
                binding.tvMeta.text = getString(R.string.schedule_no_class)
                binding.tvSource.visibility = View.GONE
                showEmpty(getString(R.string.schedule_no_class), null)
            }

            ScheduleState.NoTerm -> {
                binding.tvDate.text = dateText(date)
                binding.tvMeta.text = ""
                binding.tvSource.visibility = View.GONE
                showEmpty(getString(R.string.schedule_no_term), null)
            }
        }
    }

    private fun showEmpty(text: String, hint: String?) {
        binding.tvEmpty.text = text
        binding.tvEmpty.visibility = View.VISIBLE
        if (!hint.isNullOrBlank()) {
            binding.tvHint.text = hint
            binding.tvHint.visibility = View.VISIBLE
        }
    }

    private fun addCourse(course: Course) {
        val item = ItemCourseBinding.inflate(LayoutInflater.from(this), binding.courseList, false)
        item.tvName.text = getString(R.string.course_name_fmt, course.name)
        item.tvTeacher.text = getString(
            R.string.course_teacher_fmt,
            course.teacher.ifBlank { getString(R.string.schedule_no_teacher) }
        )
        item.tvSection.text = getString(R.string.course_section_fmt, sectionText(course))
        binding.courseList.addView(item.root)
    }

    private fun sectionText(course: Course): String {
        val raw = course.section.trim()
        if (raw.isEmpty()) return getString(R.string.course_section_fallback, course.slot.toString())
        if (raw.contains("节")) return raw
        return getString(R.string.course_section_fallback, raw)
    }

    private companion object {
        const val KEY_DATE = "schedule_date"
    }
}
