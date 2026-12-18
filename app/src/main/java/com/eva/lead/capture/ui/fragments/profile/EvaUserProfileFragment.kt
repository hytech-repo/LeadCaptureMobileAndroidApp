package com.eva.lead.capture.ui.fragments.profile

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.databinding.FragmentEvaUserProfileBinding
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.worker.EvaLeadUploadWorker
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.ui.dialog.EvaConfirmationDialog
import com.eva.lead.capture.ui.dialog.EvaPendingDataDialog
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.changeDrawableBgAndStroke
import com.eva.lead.capture.utils.hasInternet
import com.eva.lead.capture.utils.observe
import com.eva.lead.capture.utils.showToast
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class EvaUserProfileFragment :
    BaseFragment<FragmentEvaUserProfileBinding, EvaUserProfileViewModel>(EvaUserProfileViewModel::class.java) {

    private lateinit var mContext: Context
    private var exhibitorData: Exhibitor? = null
    private var isForceSignOut = false

    private val adapter: ProfileOptionsAdapter by lazy {
        ProfileOptionsAdapter(mContext)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        mContext = context
        TAG = "EvaUserProfileFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): FragmentEvaUserProfileBinding {
        return FragmentEvaUserProfileBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        (requireActivity() as EventHostActivity).showHideBottomNavBar(false)
        this.initRepo()
        this.initView()
        this.setupToolbar()
        this.setupRecyclerView()
        this.setupInfoCard()
        this.setupListeners()
        this.initObservers()
        this.fetchExhibitorFromDb()
    }

    private fun initRepo() {
        val token = prefManager.get(AppConstants.USER_TOKEN, "")
        RetrofitClient.setAuthTokenProvider { token }
        viewModel.initRepo(AuthRepositoryImpl(RetrofitClient.apiService))
    }

    private fun initObservers() {
        viewModel.apply {
            observe(logout) {
                hideProgressDialog()
                isForceSignOut = false
                clearLoginUserData()
            }
            observe(failure) {
                hideProgressDialog()
                if (isForceSignOut && it.serviceName == "logout") {
                    isForceSignOut = false
                    clearLoginUserData()
                } else {
                    mContext.showToast(it.exception.message ?: "Something went wrong", ToastType.ERROR)
                }
            }
        }
    }

    private fun initView() {
        val color = ContextCompat.getColor(mContext, R.color.primary_color)
        val alphaColor = ColorUtils.setAlphaComponent(color, 15)
        binding.incUserInfo.profileImageCard.backgroundTintList = ColorStateList.valueOf(alphaColor)
    }

    private fun setupToolbar() {
        binding.incToolbar.apply {
            tvTitle.text = "Profile"
            llcbtn.visibility = View.GONE
            ivBack.setOnClickListener {
                findNavController().popBackStack()
            }
        }
    }

    private fun setupRecyclerView() {
        binding.recyclerViewOptions.layoutManager = LinearLayoutManager(mContext)
        binding.recyclerViewOptions.adapter = adapter

        val options = listOf(
//            ProfileOption("Device", R.drawable.ic_phone),
//            ProfileOption("My Appointment", R.drawable.ic_add_calender),
//            ProfileOption("Questions", R.drawable.ic_question),
            ProfileOption("Recording", R.drawable.ic_mic),
            ProfileOption("Need Help", R.drawable.ic_help),
//            ProfileOption("Sync Data", R.drawable.ic_sync),
            ProfileOption("Privacy Policy", R.drawable.ic_privacy_policy),
            ProfileOption("Sign out", R.drawable.ic_sign_out)
        )

        adapter.updateProfileOption(options)
    }

    private fun setupInfoCard() {
        binding.incLeads.apply {
            tvType.text = "Leads"
            tvCount.setTextColor(ContextCompat.getColor(mContext, R.color.toast_success_bg))
            llcLeads.background = mContext.changeDrawableBgAndStroke(
                R.drawable.bg_rounded_status,
                R.color.toast_success_bg,
                2,
                15
            )
        }

        binding.incAppointments.apply {
            tvType.text = "Appointments"
            tvCount.setTextColor(ContextCompat.getColor(mContext, R.color.color_purple))
            ivIcon.setImageResource(R.drawable.ic_add_calender)
            llcLeads.background = mContext.changeDrawableBgAndStroke(
                R.drawable.bg_rounded_status,
                R.color.color_purple,
                2,
                15
            )
        }
    }

    private fun setupListeners() {
        adapter.onItemClick = { option, position ->
            if (option.label == "Questions") {
                findNavController().navigate(R.id.action_evaUserProfileFragment_to_evaQuestionsFragment)
            } else if (option.label == "Need Help") {
                findNavController().navigate(R.id.action_evaUserProfileFragment_to_evaHelpFragment)
            } else if (option.label == "Device") {
                findNavController().navigate(R.id.action_evaUserProfileFragment_to_evaDeviceListFragment)
            } else if (option.label == "Recording") {
                findNavController().navigate(R.id.action_evaUserProfileFragment_to_evaRecordingListFragment)
            } else if (option.label == "Privacy Policy") {
                openPrivacyPolicyFragment()
            } else if (option.label == "Sign out") {
                handleSignOutClick()
            }
        }
        binding.incUserInfo.tvEdit.setOnClickListener {
            exhibitorData?.let { exhibitor ->
                val bundle = Bundle().apply {
//                    putString("lead_code", exhibitor.leadCode)
//                    putString("first_name", exhibitor.firstName)
//                    putString("last_name", exhibitor.lastName)
//                    putString("email", exhibitor.email)
//                    putString("device", exhibitor.deviceName)
//                    putString("user_id", exhibitor.userId)
                }
                findNavController().navigate(
                    R.id.action_evaUserProfileFragment_to_evaEditProfileFragment,
                    bundle
                )
            }
        }

        binding.incToolbar.ivBack.setOnClickListener {
            findNavController().popBackStack()
        }
    }

    private fun openPrivacyPolicyFragment() {
        if (mContext.hasInternet()) {
            val bundle = Bundle()
            bundle.putString("web_view_url", "https://www.evareg.com/privacy-policy/")
            bundle.putString("page_title", "Privacy Policy")
            findNavController().navigate(R.id.action_evaUserProfileFragment_to_evaWebviewPageFragment, bundle)
        } else {
            mContext.showToast(R.string.internet_not_available, ToastType.ERROR)
        }
    }

    private fun handleSignOutClick() {
        viewLifecycleOwner.lifecycleScope.launch {
            val (unsyncedLeads, unsyncedAppointments) = viewModel.getOfflineDataCounts()
            if (!isAdded) return@launch
            if (unsyncedLeads > 0 || unsyncedAppointments > 0) {
                showPendingDataDialog(unsyncedLeads, unsyncedAppointments)
            } else {
                showConfirmationDialog()
            }
        }
    }

    private fun showPendingDataDialog(unsyncedLeads: Int, unsyncedAppointments: Int) {
        val summary = formatOfflineDataSummary(unsyncedLeads, unsyncedAppointments)
        val pendingDataDialog = EvaPendingDataDialog()
        pendingDataDialog.arguments = Bundle().apply {
            putString("heading", mContext.getString(R.string.offline_data_sign_out_header))
            putString("sub_heading", mContext.getString(R.string.offline_data_sign_out_subheading, summary))
        }
        pendingDataDialog.isCancelable = false
        pendingDataDialog.apply {
            onActionListener = { action ->
                dismiss()
                when (action) {
                    EvaPendingDataDialog.Action.UPLOAD_NOW -> {
                        if (mContext.hasInternet()) {
                            uploadPendingOfflineData()
                        } else {
                            mContext.showToast(R.string.internet_not_available, ToastType.INFO)
                        }
                    }
                    EvaPendingDataDialog.Action.SIGNOUT_ANYWAY -> {
                        forceSignOut()
                    }
                    EvaPendingDataDialog.Action.CANCEL -> Unit
                }
            }
        }.show(requireActivity().supportFragmentManager, "EvaPendingDataDialog")
    }

    private fun forceSignOut() {
        if (mContext.hasInternet()) {
            isForceSignOut = true
            showProgressDialog(false)
            viewModel.logoutAttendee()
        } else {
            clearLoginUserData()
        }
    }

    private fun uploadPendingOfflineData() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val uploadRequest = OneTimeWorkRequestBuilder<EvaLeadUploadWorker>()
            .setConstraints(constraints)
            .build()

        val workManager = WorkManager.getInstance(mContext.applicationContext)
        workManager.enqueueUniqueWork(
            "offline_lead_upload",
            ExistingWorkPolicy.REPLACE,
            uploadRequest
        )

        showProgressDialog(false)
        workManager.getWorkInfoByIdLiveData(uploadRequest.id).observe(viewLifecycleOwner) { workInfo ->
            if (workInfo == null) return@observe
            when {
                workInfo.state == WorkInfo.State.SUCCEEDED -> {
                    hideProgressDialog()
                    mContext.showToast("Offline data uploaded successfully", ToastType.SUCCESS)
                }
                workInfo.state == WorkInfo.State.FAILED ||
                    workInfo.state == WorkInfo.State.CANCELLED ||
                    (workInfo.state == WorkInfo.State.ENQUEUED && workInfo.runAttemptCount > 0) -> {
                    hideProgressDialog()
                    mContext.showToast("Failed to upload offline data. Please try again.", ToastType.ERROR)
                }
            }
        }
    }

    private fun showConfirmationDialog() {
        val confirmationDialog = EvaConfirmationDialog()
        val bundle = Bundle()
        bundle.putString("heading", mContext.getString(R.string.sign_out_header))
        bundle.putString("sub_heading", mContext.getString(R.string.sign_out_subheading))
        bundle.putString("primary_btn_text", mContext.getString(R.string.cancel))
        bundle.putString("seconday_btn_text", mContext.getString(R.string.eva_sign_out))
        bundle.putInt("ivIcon", R.drawable.ic_signout_upward)
        bundle.putInt("icon_bgcolor", R.color.toast_error_bg)
        confirmationDialog.arguments = bundle
        confirmationDialog.apply {
            onConfirmationListener = { isPrimaryBtnClicked ->
                if (!isPrimaryBtnClicked) {
                    performLogout()
                }
                dismiss()
            }
        }.show(requireActivity().supportFragmentManager, "EvaSignOutDialog")
    }

    private fun performLogout() {
        if (!mContext.hasInternet()) {
            mContext.showToast(R.string.internet_not_available, ToastType.ERROR)
            return
        }
        showProgressDialog(false)
        viewModel.logoutAttendee()
    }

    private fun clearLoginUserData() {
        prefManager.remove(AppConstants.LICENSE_CODE)
        prefManager.remove(AppConstants.LICENSE_ACTIVATED)
        prefManager.remove(AppConstants.USER_TOKEN)
        prefManager.remove(AppConstants.USER_NAME)
        prefManager.remove(AppConstants.REFRESH_TOKEN)
        prefManager.remove(AppConstants.TOKEN_EXPIRY)
        clearDataAndMoveToLoginScreen()
    }

    private fun fetchExhibitorFromDb() {
        lifecycleScope.launch {
            val leadCode = prefManager.get(AppConstants.LICENSE_CODE, "")
            val exhibitor = viewModel.checkExhibitor(leadCode).firstOrNull()
            exhibitor?.let { showDetailOnUI(it) }
            val leadCount = viewModel.getLeadCount().firstOrNull() ?: 0
            showLeadDetailOnUI(leadCount)
        }
    }

    private fun showLeadDetailOnUI(size: Int) {
//        val colorRes = if (size != 0) R.color.color_lime_green else R.color.status_yellow
//        val color = ContextCompat.getColor(mContext, colorRes)
//        val bgColor = ColorUtils.setAlphaComponent(color, 15)
//        binding.incLeads.ivIcon.imageTintList = ColorStateList.valueOf(color)
//        binding.incLeads.ivIcon.backgroundTintList = ColorStateList.valueOf(bgColor)
//        binding.incLeads.tvCount.setTextColor(color)
        if (size != 0) {
            binding.incLeads.tvCount.text = "$size"
        } else {
            binding.incLeads.tvCount.text = "0"
        }
    }

    private fun showDetailOnUI(exhibitor: Exhibitor) {
        exhibitorData = exhibitor

        binding.incUserInfo.apply {
            val fLetter = exhibitor.userFirstName?.firstOrNull()?.uppercaseChar()?.toString()?: ""
            val lLetter = exhibitor.userLastName?.firstOrNull()?.uppercaseChar()?.toString()?: ""
            tvProfile.text = "$fLetter$lLetter"
            tvUserName.text = "${exhibitor.userFirstName.orEmpty()} ${exhibitor.userLastName.orEmpty()}"
            tvEmail.text = exhibitor.userEmail
            tvDeviceDetail.text = "${Build.MANUFACTURER} \u2022   License  \u2022\u2022${exhibitor.licenseLast4}"
        }
    }

    companion object {
        fun newInstance() = EvaUserProfileFragment()

        internal fun formatOfflineDataSummary(unsyncedLeads: Int, unsyncedAppointments: Int): String {
            val parts = mutableListOf<String>()
            if (unsyncedLeads > 0) {
                parts.add("$unsyncedLeads ${if (unsyncedLeads == 1) "lead" else "leads"}")
            }
            if (unsyncedAppointments > 0) {
                parts.add("$unsyncedAppointments ${if (unsyncedAppointments == 1) "appointment" else "appointments"}")
            }
            return parts.joinToString(" and ")
        }
    }
}
