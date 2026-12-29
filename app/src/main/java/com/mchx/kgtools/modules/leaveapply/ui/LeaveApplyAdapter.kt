package com.mchx.kgtools.modules.leaveapply.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.mchx.kgtools.R
import com.mchx.kgtools.databinding.ItemLeaveRecordBinding
import com.mchx.kgtools.modules.leaveapply.api.LeaveRecord

/** 请假记录列表适配器 */
class LeaveApplyAdapter(
    private val onDetail: (LeaveRecord) -> Unit
) : RecyclerView.Adapter<LeaveApplyAdapter.Holder>() {

    private val items = ArrayList<LeaveRecord>()

    /** 刷新数据 */
    fun submit(list: List<LeaveRecord>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemLeaveRecordBinding.inflate(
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

    /** 单条请假记录 */
    inner class Holder(private val binding: ItemLeaveRecordBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(record: LeaveRecord) {
            val context = binding.root.context
            binding.tvApplicant.text = context.getString(R.string.apply_record_person) + "：" + record.applicant
            binding.tvStatus.text = record.statusText
            binding.tvStatus.setTextColor(
                ContextCompat.getColor(
                    context,
                    when (record.status) {
                        1 -> R.color.success
                        2 -> R.color.danger
                        else -> R.color.warning
                    }
                )
            )
            binding.tvType.text = record.typeName.ifBlank { "—" }
            binding.tvStart.text = record.start.ifBlank { "—" }
            binding.tvEnd.text = record.end.ifBlank { "—" }
            binding.tvHours.text = if (record.hoursText == "—") {
                "—"
            } else {
                context.getString(R.string.apply_record_hours_unit, record.hoursText)
            }
            binding.tvRemark.text = record.remark.ifBlank { "—" }
            binding.btnDetail.setOnClickListener { onDetail(record) }
        }
    }
}
