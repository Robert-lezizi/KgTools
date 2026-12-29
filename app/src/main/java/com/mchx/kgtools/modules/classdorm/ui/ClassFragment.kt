package com.mchx.kgtools.modules.classdorm.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.mchx.kgtools.R
import com.mchx.kgtools.data.ClassDormMember
import com.mchx.kgtools.data.ClassDormReport
import com.mchx.kgtools.data.ClassRoomScore
import com.mchx.kgtools.data.DormRecord
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.modules.classdorm.api.ClassDormService
import com.mchx.kgtools.databinding.FragmentClassBinding
import com.mchx.kgtools.databinding.ItemClassRoomBinding
import com.mchx.kgtools.util.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** 全班寝室分数 */

class ClassFragment : Fragment() {

    private var _binding: FragmentClassBinding? = null
    private val binding get() = _binding!!

    private lateinit var prefs: Prefs
    private lateinit var repository: ClassDormService

    private var loading = false
    private var loaded = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentClassBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        repository = ClassDormService(requireContext())

        binding.swipeRefresh.setColorSchemeResources(R.color.primary)
        binding.swipeRefresh.setOnRefreshListener { load(force = true) }
        binding.tvDate.text = Fmt.label(Calendar.getInstance())

        load(force = false)
    }

    private fun load(force: Boolean) {
        if (loading) return
        loading = true
        binding.tvError.visibility = View.GONE
        if (!loaded) binding.layoutLoading.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val report = withContext(Dispatchers.IO) {
                    repository.classDormReport(Fmt.today(), force)
                }
                render(report)
                loaded = true
            } catch (e: Exception) {
                showError(e.message ?: getString(R.string.common_network_error))
            } finally {
                loading = false
                _binding?.let {
                    it.layoutLoading.visibility = View.GONE
                    it.swipeRefresh.isRefreshing = false
                }
            }
        }
    }

    private fun showError(message: String) {
        _binding?.let {
            it.tvError.text = message
            it.tvError.visibility = View.VISIBLE
        }
    }

    private fun render(report: ClassDormReport) {
        if (_binding == null) return
        binding.tvClassName.text = report.className.ifBlank { prefs.className }
        binding.tvClassMeta.text = getString(
            R.string.class_meta_fmt,
            report.assignedCount,
            report.dayStudents.size,
            report.rooms.size
        )

        val container = binding.containerRooms
        container.removeAllViews()
        report.rooms.forEach { room ->
            container.addView(buildRoomCard(room))
        }

        if (report.rooms.isEmpty()) {
            showError(getString(R.string.setup_error_no_dorm))
        }

        if (report.dayStudents.isNotEmpty()) {
            binding.cardDayStudents.visibility = View.VISIBLE
            binding.tvDayTitle.text = getString(R.string.class_day_title_fmt, report.dayStudents.size)
            binding.tvDayNames.text = report.dayStudents.joinToString("、") { member ->
                if (member.studentNo.isBlank()) member.name else "${member.name}(${member.studentNo})"
            }
        } else {
            binding.cardDayStudents.visibility = View.GONE
        }
    }

    private fun buildRoomCard(room: ClassRoomScore): View {
        val item = ItemClassRoomBinding.inflate(layoutInflater, binding.containerRooms, false)
        val context = requireContext()

        item.tvRoom.text = getString(R.string.class_room_fmt, room.roomName)
        item.tvMyBadge.visibility = if (room.mine) View.VISIBLE else View.GONE

        val meta = StringBuilder()
        if (room.buildingName.isNotBlank()) meta.append(room.buildingName)
        if (room.floor.isNotBlank()) meta.append(" ").append(room.floor)
        meta.append(" · ").append(getString(R.string.class_room_meta_count, room.members.size))
        if (room.leaderName.isNotBlank()) {
            meta.append(" · ").append(getString(R.string.class_leader_fmt, room.leaderName))
        }
        item.tvRoomMeta.text = meta.toString()

        bindScore(context, item.tvMorningScore, room.morning)
        bindScore(context, item.tvAfternoonScore, room.afternoon)

        item.chipGroup.removeAllViews()
        val records = listOfNotNull(room.morning, room.afternoon)
        val deductions = records.flatMap { it.deductions }
        if (deductions.isEmpty()) {
            addChip(item.chipGroup, getString(R.string.class_no_deduction), R.color.success)
        } else {
            deductions.forEach { deduction ->
                addChip(
                    item.chipGroup,
                    getString(R.string.class_deduction_fmt, deduction.name, Fmt.score(deduction.score)),
                    R.color.danger
                )
            }
        }

        val remarks = records.map { it.remark.trim() }.filter { it.isNotBlank() }.distinct()
        if (remarks.isEmpty()) {
            item.tvRemark.visibility = View.GONE
        } else {
            item.tvRemark.visibility = View.VISIBLE
            item.tvRemark.text = getString(R.string.dorm_remark_fmt, remarks.joinToString("；"))
        }

        item.tvMembers.text = getString(R.string.class_members_fmt, memberText(room.members))

        item.root.setOnClickListener {
            item.tvMembers.maxLines =
                if (item.tvMembers.maxLines == 1) Int.MAX_VALUE else 1
        }
        return item.root
    }

    private fun memberText(members: List<ClassDormMember>): String =
        members.joinToString("、") { member ->
            val bed = if (member.bed.isBlank()) "" else "${member.bed}床 "
            if (member.leader) "$bed${member.name}(长)" else "$bed${member.name}"
        }

    private fun bindScore(context: Context, view: android.widget.TextView, record: DormRecord?) {
        if (record == null) {
            view.text = getString(R.string.class_no_score)
            view.setTextColor(ContextCompat.getColor(context, R.color.text_muted))
        } else {
            view.text = record.scoreText
            view.setTextColor(ContextCompat.getColor(context, scoreColor(record.score)))
        }
    }

    private fun addChip(group: ChipGroup, text: String, colorRes: Int) {
        val context = requireContext()
        val chip = Chip(context)
        chip.text = text
        chip.isClickable = false
        chip.isCheckable = false
        chip.setTextColor(ContextCompat.getColor(context, colorRes))
        chip.chipStrokeWidth = 0f
        chip.chipBackgroundColor = ContextCompat.getColorStateList(context, R.color.chip_bg)
        chip.textSize = 11f
        group.addView(chip)
    }

    private fun scoreColor(score: Double): Int = when {
        score >= 18.0 -> R.color.success
        score >= 15.0 -> R.color.warning
        else -> R.color.danger
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
