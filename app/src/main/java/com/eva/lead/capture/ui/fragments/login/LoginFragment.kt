package com.eva.lead.capture.ui.fragments.login

/**
 *
 * Created by Laxmi Kant Joshi on 05/09/2025
 *
 * */

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.databinding.FragmentLoginBinding
import com.eva.lead.capture.domain.model.AppConfigResponse
import com.eva.lead.capture.domain.model.LicenseVerificationData
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.ui.dialog.ForgotPasswordDialog
import com.eva.lead.capture.ui.dialog.LicenseCodeSentDialog
import com.eva.lead.capture.utils.ResultWrapper
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.handleFailure
import com.eva.lead.capture.utils.hasInternet
import com.eva.lead.capture.utils.observe
import com.eva.lead.capture.utils.sendEmailSMTP
import com.eva.lead.capture.utils.showToast
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [LoginFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class LoginFragment :
    BaseFragment<FragmentLoginBinding, LoginViewModel>(LoginViewModel::class.java) {

    private lateinit var mContext: Context
    private var emailAddress: String = ""

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "LoginFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): FragmentLoginBinding {
        return FragmentLoginBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        log.d(TAG, "Startworking -: initialise view")
        this.init()
        this.initListener()
    }

    private fun init() {
        log.d(TAG, "init AuthRepositoryImpl & Observer")
        this.setTheme()
        this.initRepo()
        this.initObserver()
        this.fetchConfig()
    }

    private fun setTheme() {
    }

    private fun initRepo() {
        val repository = AuthRepositoryImpl(RetrofitClient.apiService)
        viewModel.initRepository(repository)
    }

    private fun initObserver() {
        viewModel.apply {
            observe(loading) { showLoader(it) }
            observe(login) { handleUserLogin(it) }
            observe(config) {
                updateUIAsPerAppConfig(it)
            }
            observe(recoverLicense) {
                hideProgressDialog()
                showLicenseCodeSentDialog()
            }
            observe(failure) {
                handleFailure(it.exception)
            }
        }
    }

    private fun fetchConfig() {
        viewModel.fetchConfigFromServer()
    }

    private fun showLoader(show: Boolean) {
        if (show) showProgressDialog(false) else hideProgressDialog()
    }

    private fun handleUserLogin(response: LicenseVerificationData) {
        val bundle = Bundle()
        bundle.putParcelable("license_detail", response)
        hideProgressDialog()
        findNavController().navigate(R.id.action_loginFragment_to_eventActivationFragment, bundle)
    }

    private fun updateUIAsPerAppConfig(config: AppConfigResponse) {
        val loginConfig = config.features

        val isCodeActivationEnabled = loginConfig?.codeActivation == true
        val isQrActivationEnabled = loginConfig?.qrActivation == true
        val isLicenseRecoveryEnabled = loginConfig?.licenseRecovery == true

        val isLoginAvailable = isCodeActivationEnabled || isQrActivationEnabled

        // Email input
        binding.etEmail.isEnabled = isCodeActivationEnabled
        binding.etEmail.setHint(
            if (isCodeActivationEnabled) R.string.license_code
            else R.string.eva_code_entry_disable
        )
        binding.emailInputLayout.alpha = if (isCodeActivationEnabled) 1f else 0.6f

        // Login button
        binding.loginBtn.isEnabled = isLoginAvailable && isCodeActivationEnabled

        // QR activation
        binding.tvAccessQr.isVisible = isLoginAvailable && isQrActivationEnabled

        // License recovery
        binding.tvLicenseCode.isVisible = isLicenseRecoveryEnabled

        // Description
        when {
            !isLoginAvailable -> {
                binding.tvDescription.setText(R.string.eva_login_unavailable_msg)
                binding.tvDescription.setTextColor(
                    ContextCompat.getColor(mContext, R.color.toast_error_bg)
                )
            }

            !isCodeActivationEnabled && isQrActivationEnabled -> {
                binding.tvDescription.setText(R.string.eva_code_scan_qr)
            }
        }

        binding.tvFooterMsg.text = config.branding?.footerText
    }

    private fun initListener() {
        binding.loginBtn.setOnClickListener {
            if (validateLoginField()) {
                callLoginUserApi()
            }
        }
        binding.tvAccessQr.setOnClickListener {
            findNavController().navigate(R.id.action_loginFragment_to_evaScanQRFragment)
        }
        binding.tvLicenseCode.setOnClickListener {
            showForgotPasswordDialog()
        }
    }

    private fun callLoginUserApi() {
        val code = binding.etEmail.text.toString().trim()
        viewModel.verifyLicenseCode(code)
    }

    private fun validateLoginField(): Boolean {
        if (binding.etEmail.text.isNullOrEmpty()) {
            mContext.showToast(R.string.empty_license_code_field, ToastType.ERROR)
            return false
        }
        if (!mContext.hasInternet()) {
            mContext.showToast(R.string.internet_not_available, ToastType.ERROR)
            return false
        }
        return true
    }

    private fun showForgotPasswordDialog() {
        log.d(TAG, "forget password clicked")
        val dialog = ForgotPasswordDialog()
        dialog.onDialogConfirmationListener = { status, email ->
            if (status) {
                if (!mContext.hasInternet()) {
                    mContext.showToast(R.string.internet_not_available, ToastType.ERROR)
                } else {
                    this.emailAddress = email
                    dialog.dismiss()
                    viewModel.recoverLicenseCode(email)
                }
            } else {
                dialog.dismiss()
            }
        }
        dialog.show(requireActivity().supportFragmentManager, "EvaForgotPasswordDialog")
    }

    private fun showLicenseCodeSentDialog() {
        val dialog = LicenseCodeSentDialog()
        dialog.show(requireActivity().supportFragmentManager, "EvaLicenseCodeDialog")
    }

    override fun connectionAvailable(isInternetAvailable: Boolean) {
        if (!isInternetAvailable) {
            mContext.showToast(R.string.internet_not_available, ToastType.ERROR)
        }
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment LoginFragment.
         */
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            LoginFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}