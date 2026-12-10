package com.eva.lead.capture.ui.fragments.deviceform

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.eva.lead.capture.databinding.FragmentEvaDeviceDetailBinding
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.utils.DeviceInfoUtil
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.showToast
import kotlinx.coroutines.launch

class EvaDeviceDetailFragment :
    BaseFragment<FragmentEvaDeviceDetailBinding, EvaDeviceDetailViewModel>(EvaDeviceDetailViewModel::class.java) {

    private lateinit var mContext: Context
    private var licenseCode: String? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "EvaDeviceDetailFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): FragmentEvaDeviceDetailBinding {
        return FragmentEvaDeviceDetailBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.initBundle()
        this.initView()
        this.initObserver()
        this.initListener()
    }

    private fun initBundle() {
        if (arguments != null) {
            licenseCode = arguments!!.getString("license_code", "")
        }
    }

    private fun initView() {
        val deviceName = DeviceInfoUtil.getDeviceName()
        binding.etDeviceName.setText(deviceName)
    }

    private fun initObserver() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.checkExhibitor(licenseCode!!).collect {
                    if (it != null) {
                        showExhibitorDetailOnUI(it)
                    }
                }
            }
        }
    }

    private fun showExhibitorDetailOnUI(exhibitor: Exhibitor) {
//        binding.etFirstName.isEnabled = exhibitor.firstName.isNullOrEmpty()
//        binding.etLastName.isEnabled = exhibitor.lastName.isNullOrEmpty()
//        binding.etEmail.isEnabled = exhibitor.email.isNullOrEmpty()
        binding.etFirstName.setText(exhibitor.userFirstName)
        binding.etLastName.setText(exhibitor.userLastName)
        binding.etEmail.setText(exhibitor.userEmail)
    }

    private fun initListener() {
        binding.saveButton.setOnClickListener {
            navigateToOtherScreen()
        }
    }

    private fun validateUI(): Boolean {
        val deviceName = binding.etDeviceName.text
        if (deviceName.isNullOrEmpty()) {
            mContext.showToast("Device name is empty", ToastType.ERROR)
            return false
        }
        return true
    }

    private fun navigateToOtherScreen() {
//        exhibitor?.deviceName = binding.etDeviceName.text.toString()
//        viewModel.updateExhibitor(exhibitor) {
            val intent = Intent(mContext, EventHostActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            mContext.startActivity(intent)
            requireActivity().overridePendingTransition(0, 0)
//        }
    }

    companion object {
        fun newInstance() = EvaDeviceDetailFragment()
    }
}