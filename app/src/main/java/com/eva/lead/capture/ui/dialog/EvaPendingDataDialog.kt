package com.eva.lead.capture.ui.dialog

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.eva.lead.capture.R
import com.eva.lead.capture.databinding.DialogPendingDataBinding

class EvaPendingDataDialog : AdaptiveDialogFragment<DialogPendingDataBinding>() {

    enum class Action {
        UPLOAD_NOW,
        SIGNOUT_ANYWAY,
        CANCEL
    }

    private lateinit var mContext: Context
    private var heading: String = ""
    private var subHeading: String = ""

    var onActionListener: (Action) -> Unit = {}

    override fun onAttach(context: Context) {
        super.onAttach(context)
        mContext = context
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): DialogPendingDataBinding {
        return DialogPendingDataBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        initBundle()
        initView()
        initListener()
    }

    private fun initBundle() {
        arguments?.let { args ->
            heading = args.getString("heading", mContext.getString(R.string.offline_data_sign_out_header))
            subHeading = args.getString("sub_heading", "")
        }
    }

    private fun initView() {
        binding.tvHeading.text = heading
        binding.tvSubHeading.text = subHeading

        val color = ContextCompat.getColor(mContext, R.color.toast_error_bg)
        val alphaBgColor = ColorUtils.setAlphaComponent(color, 15)
        binding.ivIcon.backgroundTintList = ColorStateList.valueOf(color)
        binding.vbg.backgroundTintList = ColorStateList.valueOf(alphaBgColor)
    }

    private fun initListener() {
        binding.tvUploadNowBtn.setOnClickListener {
            onActionListener.invoke(Action.UPLOAD_NOW)
        }
        binding.tvSignoutAnywayBtn.setOnClickListener {
            onActionListener.invoke(Action.SIGNOUT_ANYWAY)
        }
        binding.tvCancelBtn.setOnClickListener {
            onActionListener.invoke(Action.CANCEL)
        }
    }
}
