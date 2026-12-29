package com.mchx.kgtools.modules.calendar.ui

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.mchx.kgtools.R
import com.mchx.kgtools.core.school.CalendarState
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.modules.calendar.api.CalendarService
import com.mchx.kgtools.core.school.Term
import com.mchx.kgtools.databinding.ActivityCalendarBinding
import com.mchx.kgtools.util.Dates
import com.mchx.kgtools.util.Ymd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 校历 */

class CalendarActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCalendarBinding
    private lateinit var repository: CalendarService
    private var terms: List<Term> = emptyList()
    private var selectedTermId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCalendarBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.swipeRefresh.setColorSchemeResources(R.color.primary)
        binding.swipeRefresh.setOnRefreshListener {
            repository.invalidate()
            load()
        }
        binding.cardTermSwitch.setOnClickListener { showTermPicker() }
        repository = CalendarService(this)
        load()
    }

    private fun load() {
        binding.tvError.visibility = View.GONE
        if (!binding.swipeRefresh.isRefreshing) binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            try {
                val pair = withContext(Dispatchers.IO) {
                    repository.terms() to repository.calendar(selectedTermId)
                }
                terms = pair.first
                render(pair.second)
            } catch (e: Exception) {
                binding.tvError.text = (e as? ApiException)?.message
                    ?: getString(R.string.common_network_error)
                binding.tvError.visibility = View.VISIBLE
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun render(state: CalendarState) {
        binding.tvCountdown.visibility = View.GONE
        binding.tvNextTerm.visibility = View.GONE
        binding.tvEmpty.visibility = View.GONE
        binding.calendarBox.removeAllViews()

        when (state) {
            is CalendarState.In -> {
                binding.tvTermName.text = state.term.name
                binding.tvTermSelected.text = state.term.name
                binding.tvTermRange.text = getString(
                    R.string.calendar_term_range,
                    Dates.full(state.term.start),
                    Dates.full(state.term.end)
                )
                if (state.week != null) {
                    val base = getString(R.string.calendar_week_fmt, state.week, state.total)
                    val start = state.weekStart
                    val end = state.weekEnd
                    binding.tvWeekInfo.text = if (start != null && end != null) {
                        base + " · " + getString(
                            R.string.calendar_week_range,
                            Dates.md(start),
                            Dates.md(end)
                        )
                    } else {
                        base
                    }
                } else {
                    binding.tvWeekInfo.text = getString(R.string.calendar_week_none, state.total)
                }
                if (state.daysToEnd >= 0) {
                    binding.tvCountdown.text =
                        getString(R.string.calendar_countdown_end, state.daysToEnd)
                    binding.tvCountdown.visibility = View.VISIBLE
                }
                val nextStart = state.nextStart
                val daysToNext = state.daysToNext
                if (nextStart != null && daysToNext != null && daysToNext >= 0) {
                    binding.tvNextTerm.text =
                        getString(R.string.calendar_next_term, Dates.full(nextStart), daysToNext)
                    binding.tvNextTerm.visibility = View.VISIBLE
                }
                renderGrid(state)
            }

            is CalendarState.Before -> {
                binding.tvTermName.text = state.term.name
                binding.tvTermSelected.text = state.term.name
                binding.tvWeekInfo.text = getString(R.string.calendar_not_started)
                binding.tvTermRange.text = getString(
                    R.string.calendar_term_range,
                    Dates.full(state.term.start),
                    Dates.full(state.term.end)
                )
                binding.tvCountdown.text = getString(R.string.calendar_countdown_start, state.days)
                binding.tvCountdown.visibility = View.VISIBLE
                showEmpty(getString(R.string.calendar_before_hint))
            }

            is CalendarState.Between -> {
                binding.tvTermName.text = state.next.name
                binding.tvTermSelected.text = state.next.name
                binding.tvWeekInfo.text = getString(R.string.calendar_holiday)
                binding.tvTermRange.text = getString(
                    R.string.calendar_term_range,
                    Dates.full(state.next.start),
                    Dates.full(state.next.end)
                )
                binding.tvCountdown.text = getString(
                    R.string.calendar_countdown_between,
                    state.prev.name,
                    Dates.full(state.prev.end),
                    state.days
                )
                binding.tvCountdown.visibility = View.VISIBLE
                showEmpty(getString(R.string.calendar_between_hint))
            }

            is CalendarState.After -> {
                binding.tvTermName.text = state.term.name
                binding.tvTermSelected.text = state.term.name
                binding.tvWeekInfo.text = getString(R.string.calendar_finished)
                binding.tvTermRange.text = getString(
                    R.string.calendar_term_range,
                    Dates.full(state.term.start),
                    Dates.full(state.term.end)
                )
                binding.tvCountdown.text = getString(R.string.calendar_countdown_after, state.days)
                binding.tvCountdown.visibility = View.VISIBLE
                showEmpty(getString(R.string.calendar_after_hint))
            }

            CalendarState.NoTerm -> {
                binding.tvTermName.text = getString(R.string.schedule_no_term)
                binding.tvTermSelected.text = ""
                binding.tvWeekInfo.text = ""
                binding.tvTermRange.text = ""
                showEmpty(getString(R.string.schedule_no_term))
            }
        }
    }

    private fun showEmpty(text: String) {
        binding.tvEmpty.text = text
        binding.tvEmpty.visibility = View.VISIBLE
    }

    private fun showTermPicker() {
        if (terms.isEmpty()) return
        val names = terms.map { it.name }.toTypedArray()
        var checked = terms.indexOfFirst { it.id == selectedTermId }
        if (checked < 0) checked = 0
        AlertDialog.Builder(this)
            .setTitle(R.string.calendar_switch_term)
            .setSingleChoiceItems(names, checked) { dialog, which ->
                selectedTermId = terms[which].id
                dialog.dismiss()
                load()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun renderGrid(state: CalendarState.In) {
        val calendar = state.calendar
        if (calendar.isEmpty()) {
            showEmpty(getString(R.string.calendar_empty))
            return
        }
        val today = Dates.today()
        val cellHeight = dp(34)
        val firstMonday = Dates.plusDays(
            state.term.start,
            -(Dates.apiWeekday(state.term.start) - 1)
        )

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        header.addView(spaceView(dp(34), cellHeight))
        listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
            header.addView(headCell(label, cellHeight))
        }
        binding.calendarBox.addView(header)

        calendar.weeks.keys.sorted().forEach { week ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(3) }
            }
            row.addView(weekCell(week, cellHeight))
            val range = calendar.range(week)
            val monday = if (range != null) {
                Dates.plusDays(range.start, -(Dates.apiWeekday(range.start) - 1))
            } else {
                Dates.plusDays(firstMonday, (week - 1) * 7)
            }
            for (index in 0 until 7) {
                val date = Dates.plusDays(monday, index)
                row.addView(
                    dayCell(
                        date = date,
                        hasData = calendar.cell(date) != null,
                        isToday = date == today,
                        height = cellHeight
                    )
                )
            }
            binding.calendarBox.addView(row)
        }
    }

    private fun spaceView(width: Int, height: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(width, height)
    }

    private fun headCell(label: String, height: Int): TextView = TextView(this).apply {
        text = label
        textSize = 11f
        gravity = Gravity.CENTER
        setTextColor(ContextCompat.getColor(this@CalendarActivity, R.color.text_muted))
        layoutParams = LinearLayout.LayoutParams(0, height, 1f)
    }

    private fun weekCell(week: Int, height: Int): TextView = TextView(this).apply {
        text = week.toString()
        textSize = 11f
        gravity = Gravity.CENTER
        setTextColor(ContextCompat.getColor(this@CalendarActivity, R.color.text_muted))
        layoutParams = LinearLayout.LayoutParams(dp(34), height)
    }

    private fun dayCell(date: Ymd, hasData: Boolean, isToday: Boolean, height: Int): TextView =
        TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, height, 1f).apply {
                leftMargin = dp(2)
                rightMargin = dp(2)
            }
            gravity = Gravity.CENTER
            textSize = 12f
            text = date.d.toString()
            val weekend = Dates.apiWeekday(date) >= 6
            when {
                isToday -> {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(
                            ContextCompat.getColor(this@CalendarActivity, R.color.primary)
                        )
                    }
                    setTextColor(ContextCompat.getColor(this@CalendarActivity, R.color.white))
                    setTypeface(typeface, Typeface.BOLD)
                }

                hasData && !weekend -> {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(ContextCompat.getColor(this@CalendarActivity, R.color.surface))
                    }
                    setTextColor(
                        ContextCompat.getColor(this@CalendarActivity, R.color.text_primary)
                    )
                }

                else -> {
                    setTextColor(ContextCompat.getColor(this@CalendarActivity, R.color.text_muted))
                }
            }
        }
}
