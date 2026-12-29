package com.mchx.kgtools.modules.classleave.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.mchx.kgtools.R
import com.mchx.kgtools.data.LeaveDetail
import com.mchx.kgtools.databinding.ItemLeaveBinding
import com.mchx.kgtools.util.Fmt

/** 请假记录 */

class LeaveAdapter : RecyclerView.Adapter<LeaveAdapter.Holder>() {

    private val items = ArrayList<LeaveDetail>()

    fun submit(list: List<LeaveDetail>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemLeaveBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return Holder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    class Holder(private val binding: ItemLeaveBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: LeaveDetail) {
            val context = binding.root.context
            binding.tvName.text = item.name.ifBlank { item.studentNo }

            val label = when (item.status) {
                "1" -> context.getString(R.string.leave_status_1)
                "0" -> context.getString(R.string.leave_status_0)
                "2" -> context.getString(R.string.leave_status_2)
                else -> context.getString(R.string.leave_status_unknown)
            }
            val colorRes = when (item.status) {
                "1" -> R.color.success
                "0" -> R.color.warning
                "2" -> R.color.danger
                else -> R.color.text_secondary
            }
            val color = ContextCompat.getColor(context, colorRes)
            binding.tvStatus.text = label
            binding.tvStatus.setTextColor(color)
            ViewCompat.setBackgroundTintList(
                binding.tvStatus,
                ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.chip_bg)
                )
            )

            val out = context.getString(
                if (item.isOut == 1) R.string.leave_out else R.string.leave_in
            )
            val meta = buildString {
                if (item.studentNo.isNotBlank()) {
                    append(item.studentNo)
                    append(" · ")
                }
                append(out)
                if (item.className.isNotBlank()) {
                    append(" · ")
                    append(item.className)
                }
            }
            binding.tvMeta.text = meta

            if (item.startDate.isBlank() && item.endDate.isBlank()) {
                binding.tvTime.visibility = View.GONE
            } else {
                binding.tvTime.visibility = View.VISIBLE
                binding.tvTime.text = context.getString(
                    R.string.leave_time,
                    Fmt.shortDateTime(item.startDate),
                    Fmt.shortDateTime(item.endDate)
                )
            }
        }
    }
}
