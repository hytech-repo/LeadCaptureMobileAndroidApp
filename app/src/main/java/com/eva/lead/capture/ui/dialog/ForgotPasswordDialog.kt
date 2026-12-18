package com.eva.lead.capture.ui.dialog

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.databinding.ForgotDialogBinding
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.showToast

class ForgotPasswordDialog : AdaptiveDialogFragment<ForgotDialogBinding>() {
    private var mContext: Context? = null
    private val emailRegex = Regex(AppConstants.EMAIL_REGEX)
    var onDialogConfirmationListener: (status: Boolean, email: String) -> Unit =
        { status, email -> }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): ForgotDialogBinding {
        return ForgotDialogBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.initListener()
    }

    private fun initListener() {
        binding.btnSent.setOnClickListener {
            if (validateForgotField()) {
                val email = binding.etEmailAddress.text.toString().trim()
                onDialogConfirmationListener.invoke(true, email)
            }
        }
    }

    private fun validateForgotField(): Boolean {
        val email = binding.etEmailAddress.text?.toString()?.trim().orEmpty()
        if (email.isEmpty() || !emailRegex.matches(email)) {
            mContext?.showToast(R.string.invalid_email_msg, ToastType.ERROR)
            return false
        }
        return true
    }
}