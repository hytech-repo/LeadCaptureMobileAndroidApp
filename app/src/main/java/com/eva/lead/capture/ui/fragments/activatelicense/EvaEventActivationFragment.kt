package com.eva.lead.capture.ui.fragments.activatelicense

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.constraintlayout.motion.widget.MotionLayout
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.databinding.FragmentEvaEventActivationBinding
import com.eva.lead.capture.domain.model.LicenseActivateRequest
import com.eva.lead.capture.domain.model.LicenseActivationData
import com.eva.lead.capture.domain.model.LicenseVerificationData
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.utils.DeviceInfoUtil
import com.eva.lead.capture.utils.EvaFileDownloader
import com.eva.lead.capture.utils.correctMalformedUrl
import com.eva.lead.capture.utils.getExternalFolderPath
import com.eva.lead.capture.utils.handleFailure
import com.eva.lead.capture.utils.loadImageFromFile
import com.eva.lead.capture.utils.loadImageFromUrl
import com.eva.lead.capture.utils.observe

private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [EvaEventActivationFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class EvaEventActivationFragment :
    BaseFragment<FragmentEvaEventActivationBinding, EvaActivateLicenseViewModel>(
        EvaActivateLicenseViewModel::class.java
    ) {
    private lateinit var mContext: Context
    private var licenseData: LicenseVerificationData? = null
    private val fileDownloader: EvaFileDownloader by lazy {
        EvaFileDownloader(mContext)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "ActivateLicenseFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): FragmentEvaEventActivationBinding {
        return FragmentEvaEventActivationBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.initBundle()
        this.initRepo()
        this.initView()
        this.initObserver()
        this.initListener()
    }

    private fun initBundle() {
        if (arguments != null) {
            licenseData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requireArguments().getParcelable(
                    "license_detail",
                    LicenseVerificationData::class.java
                )
            } else {
                requireArguments().getParcelable("license_detail")
            }
        }
    }

    private fun initRepo() {
        val repository = AuthRepositoryImpl(RetrofitClient.apiService)
        viewModel.initRepository(repository)
    }

    private fun initView() {
        licenseData?.let {
            val staff = it.staff
            if (staff != null) {
                val firstName = staff.firstName
                val lastName = staff.lastName
                binding.tvUserName.text = "$firstName $lastName"
                binding.tvEventTitle.text = "${it.exhibitor?.exhibitorTitle}"
            }

            val exhibitorLogo = it.exhibitor?.logo
            if (!exhibitorLogo.isNullOrEmpty()) {
                val fileName = exhibitorLogo.substring(exhibitorLogo.lastIndexOf("/"))
                fileDownloader.downloadFile(exhibitorLogo, "images", fileName) { file ->
                    binding.ivLogo.loadImageFromFile(file, R.drawable.ic_logo_orange)
                }
            }

            val eventLogo = it.event?.logo
            if (!eventLogo.isNullOrEmpty()) {
                val fileName = eventLogo.substring(eventLogo.lastIndexOf("/"))
                fileDownloader.downloadFile(eventLogo, "images", fileName) { file ->
                    if (exhibitorLogo.isNullOrEmpty()) {
                        binding.ivLogo.loadImageFromFile(file, R.drawable.ic_logo_orange)
                    }
                }
            }

            binding.tvNotice.text = it.notice
        }
    }

    private fun initObserver() {
        viewModel.apply {
            observe(activateLicense) {
                saveLicenseDetailAndMoveToNext(it)
            }
            observe(failure) {
                handleFailure(it.exception)
                if (it.serviceName == "license_activate") {
                    findNavController().popBackStack()
                }
            }
        }
    }

    private fun saveLicenseDetailAndMoveToNext(license: LicenseActivationData) {
        this.saveDetailIntoDb(license)
        this.navigateToOtherScreen(license.license?.uniqueCode)
    }

    private fun saveDetailIntoDb(license: LicenseActivationData) {
        val session = license.session
        val userName = "${license.staff?.firstName.orEmpty()} ${license.staff?.lastName.orEmpty()}"
        prefManager.put(AppConstants.LICENSE_CODE, license.license?.uniqueCode)
        prefManager.put(AppConstants.LICENSE_ACTIVATED, true)
        prefManager.put(AppConstants.USER_TOKEN, session?.accessToken)
        prefManager.put(AppConstants.USER_NAME, userName)
        prefManager.put(AppConstants.TOKEN_EXPIRY, session?.expiresIn)
        prefManager.put(AppConstants.REFRESH_TOKEN, session?.refreshToken)
        RetrofitClient.setAuthTokenProvider { session?.accessToken }
        downloadImageAtBackground(license)
        viewModel.insertLicenseDetailIntoDB(license)
    }

    private fun downloadImageAtBackground(license: LicenseActivationData) {
        val boothLogo = license.booth?.logo
        if (!boothLogo.isNullOrEmpty()) {
            val fileName = boothLogo.substring(boothLogo.lastIndexOf("/"))
            fileDownloader.downloadFile(boothLogo, "images", fileName) {
                log.d(TAG, "booth logo image downloaded")
            }
        }

        val boothBanner = license.booth?.banner
        if (!boothBanner.isNullOrEmpty()) {
            val fileName = boothBanner.substring(boothBanner.lastIndexOf("/"))
            fileDownloader.downloadFile(boothBanner, "images", fileName) {
                log.d(TAG, "booth banner image downloaded")
            }
        }
        val eventBanner = license.event?.bannerImage
        if (!eventBanner.isNullOrEmpty()) {
            val fileName = eventBanner.substring(eventBanner.lastIndexOf("/"))
            fileDownloader.downloadFile(eventBanner, "images", fileName) {
                log.d(TAG, "event banner image downloaded")
            }
        }
    }

    private fun initListener() {
        val slideBtn = binding.btnActivate.slideLayout
        slideBtn.setTransitionListener(object : MotionLayout.TransitionListener {
            override fun onTransitionStarted(
                motionLayout: MotionLayout?,
                startId: Int,
                endId: Int
            ) {
            }

            override fun onTransitionChange(
                motionLayout: MotionLayout?, startId: Int, endId: Int, progress: Float
            ) {
//                val percent = (progress * 100).toInt()
//                progressBar.progress = percent
            }

            override fun onTransitionCompleted(motionLayout: MotionLayout?, currentId: Int) {
                if (currentId == R.id.end) {
                    callApiForActivateLicense()
                }
            }

            override fun onTransitionTrigger(
                motionLayout: MotionLayout?, triggerId: Int, positive: Boolean, progress: Float
            ) {
            }
        })
    }

    private fun callApiForActivateLicense() {
        binding.btnActivate.slideLayout.isInteractionEnabled = false
        prefManager.put(AppConstants.LICENSE_ACTIVATED, true)
        val deviceId = DeviceInfoUtil.getDeviceId(mContext)
        val deviceName = DeviceInfoUtil.getDeviceName()
        val deviceInfo = DeviceInfoUtil.getDeviceInfoString(mContext)
        val request =
            LicenseActivateRequest(licenseData?.activationTicket, deviceId, deviceName, deviceInfo)
        viewModel.callLicenseActivateApi(request)
    }

    private fun navigateToOtherScreen(licenseCode: String?) {
        val bundle = Bundle()
        bundle.putString("license_code", licenseCode)
        findNavController().navigate(
            R.id.action_eventActivationFragment_to_evaDeviceDetailFragment,
            bundle
        )
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment EvaEventActivationFragment.
         */
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            EvaEventActivationFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}