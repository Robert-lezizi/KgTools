package com.mchx.kgtools.modules.classleave.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.datepicker.MaterialDatePicker
import com.mchx.kgtools.R
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.modules.classleave.api.ClassLeaveService
import com.mchx.kgtools.databinding.FragmentLeaveBinding
import com.mchx.kgtools.util.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

/** 请假 */

class LeaveFragment : Fragment() {

    private var _binding: FragmentLeaveBinding? = null
    private val binding get() = _binding!!

    private lateinit var prefs: Prefs
    private lateinit var repository: ClassLeaveService
    private val adapter = LeaveAdapter()

    private val selected: Calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private var loadJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLeaveBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        repository = ClassLeaveService(requireContext())

        binding.tvClassName.text = prefs.className
        binding.rvLeaves.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLeaves.adapter = adapter

        binding.btnPrevDay.setOnClickListener { shiftDay(-1) }
        binding.btnNextDay.setOnClickListener { shiftDay(1) }
        binding.tvDate.setOnClickListener { pickDate() }

        updateDateLabel()
        load()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            binding.tvClassName.text = prefs.className
        }
    }

    private fun updateDateLabel() {
        binding.tvDate.text = Fmt.label(selected)
        val today = Calendar.getInstance()
        binding.btnNextDay.alpha =
            if (Fmt.isSameDay(selected, today)) 0.35f else 1f
        binding.btnNextDay.isEnabled = !Fmt.isSameDay(selected, today)
    }

    private fun shiftDay(delta: Int) {
        val target = (selected.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, delta)
        }
        if (target.after(Calendar.getInstance())) return
        selected.timeInMillis = target.timeInMillis
        updateDateLabel()
        load()
    }

    private fun pickDate() {
        val utcSelection = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                selected.get(Calendar.YEAR),
                selected.get(Calendar.MONTH),
                selected.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("选择日期")
            .setSelection(utcSelection)
            .build()
        picker.addOnPositiveButtonClickListener { millis ->
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = millis
            }
            val local = Calendar.getInstance().apply {
                set(
                    utc.get(Calendar.YEAR),
                    utc.get(Calendar.MONTH),
                    utc.get(Calendar.DAY_OF_MONTH),
                    0,
                    0,
                    0
                )
                set(Calendar.MILLISECOND, 0)
            }
            if (local.after(Calendar.getInstance())) return@addOnPositiveButtonClickListener
            selected.timeInMillis = local.timeInMillis
            updateDateLabel()
            load()
        }
        picker.show(parentFragmentManager, "leave_date")
    }

    private fun load() {
        loadJob?.cancel()
        binding.progress.visibility = View.VISIBLE
        binding.tvEmpty.visibility = View.GONE

        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val date = Fmt.date(selected)
                val result = withContext(Dispatchers.IO) {
                    val summary = repository.leaveSummary(date)
                    val details = repository.leaveDetails(date)
                    summary to details
                }
                _binding ?: return@launch
                val summary = result.first
                val details = result.second
                val count = summary?.leaveCount ?: details.size
                binding.tvCount.text = count.toString()
                adapter.submit(details)
                binding.tvEmpty.visibility =
                    if (details.isEmpty()) View.VISIBLE else View.GONE
                val today = Calendar.getInstance()
                binding.tvHint.text = if (Fmt.isSameDay(selected, today)) {
                    getString(R.string.leave_hint_today, Fmt.nowHM())
                } else {
                    getString(R.string.leave_hint_history)
                }
            } catch (e: Exception) {
                _binding ?: return@launch
                Toast.makeText(
                    requireContext(),
                    e.message ?: getString(R.string.common_network_error),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                _binding?.progress?.visibility = View.GONE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        loadJob?.cancel()
        _binding = null
    }
}
