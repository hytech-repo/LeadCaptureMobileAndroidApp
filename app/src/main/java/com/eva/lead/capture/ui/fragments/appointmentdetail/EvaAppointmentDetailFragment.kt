package com.eva.lead.capture.ui.fragments.appointmentdetail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.databinding.FragmentEvaAppointmentDetailBinding
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.convertIntoDate
import com.eva.lead.capture.utils.showToast
import kotlinx.coroutines.launch

class EvaAppointmentDetailFragment :
    BaseFragment<FragmentEvaAppointmentDetailBinding, EvaAppointmentDetailViewModel>(
        EvaAppointmentDetailViewModel::class.java
    ) {

    companion object {
        fun newInstance() = EvaAppointmentDetailFragment()
    }

    private lateinit var mContext: Context
    private var appointmentLocalId: String = ""
    private var appointment: EvaLeadAppointment? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): FragmentEvaAppointmentDetailBinding {
        return FragmentEvaAppointmentDetailBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.initBundle()
        this.initToolbar()
        this.initListener()
        this.initObserver()
    }

    private fun initBundle() {
        appointmentLocalId = arguments?.getString("appointment_local_id").orEmpty()
    }

    private fun initToolbar() {
        binding.incToolbar.apply {
            tvTitle.text = "Appointment Detail"
            ivOptions.visibility = View.GONE

            val userName = prefManager.get(AppConstants.USER_NAME, "")
            if (userName.isNotEmpty()) {
                val uName = userName.trim().split(" ").filter { it.isNotEmpty() }
                val fLetter = uName.getOrNull(0)?.firstOrNull()?.uppercaseChar()?.toString().orEmpty()
                val lLetter = uName.getOrNull(1)?.firstOrNull()?.uppercaseChar()?.toString().orEmpty()
                tvProfile.text = "$fLetter$lLetter"
            }

            val color = ContextCompat.getColor(mContext, R.color.primary_color)
            val alphaColor = ColorUtils.setAlphaComponent(color, 15)
            profileImageCard.backgroundTintList = ColorStateList.valueOf(alphaColor)
        }
    }

    private fun initObserver() {
        if (appointmentLocalId.isBlank()) return
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.getAppointmentByLocalId(appointmentLocalId).collect { item ->
                    appointment = item
                    if (item != null) {
                        bindAppointmentDetails(item)
                    }
                }
            }
        }
    }

    private fun bindAppointmentDetails(item: EvaLeadAppointment) {
        binding.tvSubDesc.text = item.subject?.takeIf { it.isNotBlank() }
            ?: item.title.orEmpty()
        binding.tvDate.text = item.timestamp?.convertIntoDate("dd MMM yyyy").orEmpty()
        binding.tvTime.text = item.timestamp?.convertIntoDate("hh:mm a").orEmpty()
        binding.lead.text = item.userName.orEmpty()
        binding.leadEmail.text = item.userEmail.orEmpty()
        binding.leadCompany.isVisible = !item.companyName.isNullOrEmpty()
        binding.leadCompany.text = item.companyName.orEmpty()

        val isUpcoming = (item.timestamp ?: 0L) > System.currentTimeMillis()
        binding.incToolbar.ivOptions.visibility = if (isUpcoming) View.VISIBLE else View.GONE

        bindVenueSection(item, isUpcoming)
    }

    private fun bindVenueSection(item: EvaLeadAppointment, isUpcoming: Boolean) {
        if (item.appointmentMode == "virtual") {
            binding.llcZoomMeeting.visibility = View.VISIBLE
            binding.llcLocation.visibility = View.GONE

            val resourceLabel = item.meetingResource?.takeIf { it.isNotBlank() }
            binding.zoomLabel.text = if (resourceLabel != null) "Join $resourceLabel" else "Join Meeting"

            val link = item.meetingLink.orEmpty().trim()
            binding.zoomLink.text = link
            binding.zoomLink.visibility = if (link.isNotEmpty()) View.VISIBLE else View.GONE
            binding.joinMeetingButton.visibility =
                if (isUpcoming && link.isNotEmpty()) View.VISIBLE else View.GONE
        } else {
            binding.llcZoomMeeting.visibility = View.GONE
            binding.llcLocation.visibility = View.VISIBLE
            binding.tvLocation.text = item.location.orEmpty()
        }
    }

    private fun initListener() {
        binding.incToolbar.ivBack.setOnClickListener {
            findNavController().popBackStack()
        }
        binding.incToolbar.ivOptions.setOnClickListener {
            showPopupMenu(it)
        }
        binding.joinMeetingButton.setOnClickListener {
            openMeetingLink()
        }
        binding.zoomLink.setOnClickListener {
            openMeetingLink()
        }
    }

    private fun openMeetingLink() {
        val rawUrl = appointment?.meetingLink?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val normalizedUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalizedUrl)))
        } catch (_: ActivityNotFoundException) {
            mContext.showToast("Unable to open meeting link", ToastType.ERROR)
        }
    }

    private fun showPopupMenu(view: View) {
        val current = appointment ?: return
        val popupMenu = PopupMenu(mContext, view)
        val inflater: MenuInflater = popupMenu.menuInflater
        inflater.inflate(R.menu.appointment_popup, popupMenu.menu)

        popupMenu.menu.findItem(R.id.menu_view).isVisible = false
        popupMenu.menu.findItem(R.id.menu_addcalendar).isVisible = false
        popupMenu.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.menu_reschedule -> {
                    val bundle = Bundle().apply {
                        putParcelable("appointment_detail", current)
                        putString("appointment_mode", "reschedule")
                    }
                    findNavController().navigate(R.id.evaBookAppointmentFragment, bundle)
                    true
                }
                R.id.menu_cancel -> {
                    viewModel.cancelAppointment(current) {
                        findNavController().popBackStack()
                    }
                    true
                }
                else -> false
            }
        }
        popupMenu.show()
    }
}