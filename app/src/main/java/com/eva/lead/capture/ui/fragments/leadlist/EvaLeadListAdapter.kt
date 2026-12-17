package com.eva.lead.capture.ui.fragments.leadlist

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.eva.lead.capture.R
import com.eva.lead.capture.databinding.ItemLeadBinding
import com.eva.lead.capture.domain.model.LeadSummary
import com.eva.lead.capture.utils.convertIntoDate
import com.eva.lead.capture.utils.getDrawableStatus
import com.eva.lead.capture.utils.getStatusColor
import java.util.Locale

class EvaLeadListAdapter(private val mContext: Context) :
    ListAdapter<LeadSummary, EvaLeadListAdapter.EvaLeadListVH>(LeadDiffCallback) {

    var onItemClickListener: (data: LeadSummary, position: Int) -> Unit = { _, _ -> }

    private val colorResArray = intArrayOf(
        R.color.color_lime_green,
        R.color.status_yellow,
        R.color.color_light_blue,
        R.color.color_purple,
        R.color.color_pinkish_red
    )

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): EvaLeadListVH {
        val binding = ItemLeadBinding.inflate(LayoutInflater.from(mContext), parent, false)
        return EvaLeadListVH(binding)
    }

    override fun onBindViewHolder(
        holder: EvaLeadListVH,
        position: Int
    ) {
        holder.bind(getItem(position), position)
    }

    fun setLeadDataList(list: List<LeadSummary>?) {
        submitList(list.orEmpty())
    }

    private object LeadDiffCallback : DiffUtil.ItemCallback<LeadSummary>() {
        override fun areItemsTheSame(oldItem: LeadSummary, newItem: LeadSummary): Boolean {
            return oldItem.leadLocalId == newItem.leadLocalId
        }

        override fun areContentsTheSame(oldItem: LeadSummary, newItem: LeadSummary): Boolean {
            return oldItem == newItem
        }
    }

    inner class EvaLeadListVH(private val binding: ItemLeadBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(model: LeadSummary, position: Int) {
            val color = ContextCompat.getColor(mContext, colorResArray[position % colorResArray.size])
            val bgColor = ColorUtils.setAlphaComponent(color, 15)
            val firstNameChar = model.firstName?.firstOrNull()?.uppercaseChar()?.toString().orEmpty()

            binding.avatarText.text = firstNameChar
            binding.avatarText.setTextColor(color)
            binding.avatarText.backgroundTintList = ColorStateList.valueOf(bgColor)
            binding.nameText.text = "${model.firstName.orEmpty()} ${model.lastName.orEmpty()}".trim()
            binding.roleText.text = model.designation?.takeIf { it.isNotEmpty() }
                ?: model.companyName.orEmpty()

            val tag = model.tag.orEmpty()
            val imageRes = when (tag.lowercase(Locale.ENGLISH)) {
                "hot" -> R.drawable.ic_thunder
                "medium" -> R.drawable.ic_fire
                else -> R.drawable.ic_cold
            }
            val textColor = ContextCompat.getColor(mContext, tag.getStatusColor())
            binding.llcHotLabel.background = mContext.getDrawableStatus(tag)
            binding.hotLabel.setTextColor(textColor)
            binding.icTag.setImageResource(imageRes)
            binding.hotLabel.text = tag.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString()
            }

            binding.dateText.text = model.timestamp?.convertIntoDate("dd MMM yyyy").orEmpty()
            binding.timeText.text = model.timestamp?.convertIntoDate("hh:mm a").orEmpty()
            binding.tvSyncStatus.isVisible = model.isSync == 0

            binding.clMain.setOnClickListener {
                onItemClickListener.invoke(model, position)
            }
        }
    }
}