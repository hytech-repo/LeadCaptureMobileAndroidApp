package com.eva.lead.capture.ui.fragments.appointment

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.eva.lead.capture.R
import com.eva.lead.capture.databinding.ItemAppointmentBinding
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.utils.addBackgroundDrawable
import com.eva.lead.capture.utils.changeDrawableBgAndStroke
import com.eva.lead.capture.utils.convertIntoDate
import java.util.concurrent.TimeUnit

class EvaAppointmentAdapter(val mContext: Context) :
    RecyclerView.Adapter<EvaAppointmentAdapter.EvaAppointmentVH>() {

    private var appointmentList: List<EvaLeadAppointment> = emptyList()

    var onItemClickListener: (model: EvaLeadAppointment, view: View, position: Int) -> Unit =
        { _, _, _ -> }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): EvaAppointmentVH {
        val binding = ItemAppointmentBinding.inflate(LayoutInflater.from(mContext), parent, false)
        return EvaAppointmentVH(binding)
    }

    override fun onBindViewHolder(
        holder: EvaAppointmentVH,
        position: Int,
    ) {
        holder.bind(appointmentList[position], position)
    }

    override fun onViewAttachedToWindow(holder: EvaAppointmentVH) {
        super.onViewAttachedToWindow(holder)
        holder.startTimer()
    }

    override fun onViewDetachedFromWindow(holder: EvaAppointmentVH) {
        holder.stopTimer()
        super.onViewDetachedFromWindow(holder)
    }

    override fun onViewRecycled(holder: EvaAppointmentVH) {
        holder.stopTimer()
        super.onViewRecycled(holder)
    }

    override fun getItemCount(): Int = appointmentList.size

    fun setAppointmentList(list: List<EvaLeadAppointment>) {
        this.appointmentList = list
        notifyDataSetChanged()
    }

    inner class EvaAppointmentVH(val binding: ItemAppointmentBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var targetTimestamp: Long = 0L

        private val timerRunnable = object : Runnable {
            override fun run() {
                if (updateCountdownUI()) {
                    binding.countdownTimer.postDelayed(this, 1000L)
                }
            }
        }

        fun bind(model: EvaLeadAppointment, position: Int) {
            stopTimer()
            targetTimestamp = model.timestamp ?: 0L

            binding.userName.text = model.userName.orEmpty()
            binding.countdownTimer.addBackgroundDrawable(
                R.drawable.bg_rounded_status,
                R.color.color_lime_green,
                2,
                15
            )
            binding.avatarText.text = extractInitials(model.userName)

            val venueText = if (model.appointmentMode == "virtual") {
                model.meetingLink?.takeIf { it.isNotBlank() } ?: model.meetingResource
            } else {
                model.location
            }
            binding.locationOrMeeting.visibility = if (venueText.isNullOrBlank()) View.GONE else View.VISIBLE
            binding.locationOrMeeting.text = venueText.orEmpty()

            binding.appointmentDate.text = model.timestamp?.convertIntoDate("dd MMM yyyy").orEmpty()
            binding.appointmentTime.text = model.timestamp?.convertIntoDate("hh:mm a").orEmpty()
            binding.organizationName.text = model.companyName.orEmpty()
            binding.tvSyncStatus.visibility = if (model.isSync == 0) View.VISIBLE else View.GONE

            updateCountdownUI()
            if (binding.root.isAttachedToWindow) {
                startTimer()
            }

            binding.ivOptions.setOnClickListener {
                onItemClickListener.invoke(model, it, position)
            }
            binding.cvAppointment.setOnClickListener {
                onItemClickListener.invoke(model, it, position)
            }
        }

        fun startTimer() {
            stopTimer()
            if (updateCountdownUI()) {
                binding.countdownTimer.postDelayed(timerRunnable, 1000L)
            }
        }

        fun stopTimer() {
            binding.countdownTimer.removeCallbacks(timerRunnable)
        }

        private fun updateCountdownUI(): Boolean {
            val diffMillis = targetTimestamp - System.currentTimeMillis()
            val isUpcoming = diffMillis > 0L

            binding.ivOptions.visibility = if (isUpcoming) View.VISIBLE else View.GONE
            return if (isUpcoming) {
                binding.countdownTimer.visibility = View.VISIBLE
                binding.countdownTimer.text = formatRemainingTime(diffMillis)
                true
            } else {
                binding.countdownTimer.visibility = View.VISIBLE
                binding.countdownTimer.text = "Meeting ended"
                false
            }
        }

        private fun extractInitials(name: String?): String {
            val parts = name?.trim()?.split(" ")?.filter { it.isNotEmpty() }.orEmpty()
            return when {
                parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
                parts.size == 1 -> parts[0].first().uppercaseChar().toString()
                else -> ""
            }
        }

        private fun formatRemainingTime(diffMillis: Long): String {
            val days = TimeUnit.MILLISECONDS.toDays(diffMillis)
            val hours = TimeUnit.MILLISECONDS.toHours(diffMillis) % 24
            val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMillis) % 60
            val seconds = TimeUnit.MILLISECONDS.toSeconds(diffMillis) % 60

            return buildString {
                append("Starts in ")
                if (days > 0) {
                    append("${days}d ${hours}h ${minutes}m")
                } else {
                    if (hours > 0) append("${hours}h ")
                    append("${minutes}m ${seconds}s")
                }
            }
        }
    }
}