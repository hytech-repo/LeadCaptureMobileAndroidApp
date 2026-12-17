package com.eva.lead.capture.ui.fragments.addlead

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.IBinder
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.databinding.FragmentEvaAddLeadBinding
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.EvaLeadForm
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.services.EvaRecordAudioService
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.ui.dialog.EvaConfirmationDialog
import com.eva.lead.capture.ui.dialog.EvaLeadAudioSelectionDialog
import com.eva.lead.capture.utils.FileUtils
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.io.File

class EvaAddLeadFragment :
    BaseFragment<FragmentEvaAddLeadBinding, EvaAddLeadViewModel>(EvaAddLeadViewModel::class.java) {
    private lateinit var mContext: Context
    private var recordService: EvaRecordAudioService? = null
    private var isBound = false
    private var leadListName: ArrayList<String> = arrayListOf()
    private var leadList: ArrayList<EvaLeadData>? = arrayListOf()
    private var licenseCode: String? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "EvaAddLeadFragment"
    }

    override fun onStart() {
        super.onStart()
        val intent = Intent(mContext, EvaRecordAudioService::class.java)
//        mContext.startService(intent)
        mContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): FragmentEvaAddLeadBinding {
        return FragmentEvaAddLeadBinding.inflate(inflater, container, false)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as EvaRecordAudioService.AudioBinder
            recordService = binder.getService()
            checkRecordingStatus()
            isBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            recordService = null
        }
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        (requireActivity() as EventHostActivity).showHideBottomNavBar(true)
        this.initView()
        this.initListener()
        this.initObserver()
//        this.fetchLeadList()
    }

    fun checkRecordingStatus() {
        this.checkAudioRecording()
    }

    private fun fetchLeadList() {
        lifecycleScope.launch {
            val leads = viewModel.getLeadList().firstOrNull()
            if (leads != null) {
                leadList = leads as ArrayList
                val leadsName = leads.map { "${it.firstName} ${it.lastName}" }
                leadListName = leadsName as ArrayList<String>
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkAudioRecording()
    }

    private fun checkAudioRecording() {
        if (recordService?.isRecordingInProgress() == true) {
            binding.clRecording.visibility = View.VISIBLE
            binding.btnRecord.visibility = View.GONE
            checkAudioPermission()
            updatePlayPauseButton()
        } else {
            binding.clRecording.visibility = View.GONE
            binding.btnRecord.visibility = View.VISIBLE
        }
    }

    private fun initView() {
        binding.incToolbar.tvTitle.text = "Add Lead"
        licenseCode = prefManager.get(AppConstants.LICENSE_CODE, "")

        binding.incToolbar.apply {
            val userName = prefManager.get(AppConstants.USER_NAME, "")
            if (userName.isNotEmpty()) {
                val uName = userName.split(" ")
                val fLetter = uName[0].firstOrNull()?.uppercaseChar()?.toString()?: ""
                val lLetter = uName[1].firstOrNull()?.uppercaseChar()?.toString()?: ""
                tvProfile.text = "$fLetter$lLetter"
            }

            val color = ContextCompat.getColor(mContext, R.color.primary_color)
            val alphaColor = ColorUtils.setAlphaComponent(color, 15)
            profileImageCard.backgroundTintList = ColorStateList.valueOf(alphaColor)
        }
    }

    private fun initListener() {
        binding.cvAddManual.setOnClickListener {
            findNavController().navigate(R.id.action_evaAddLeadFragment_to_evaAddManualLead)
        }
        binding.cvQrCode.setOnClickListener {
            val bundle = Bundle()
            bundle.putString("mode", "qr")
            bundle.putBoolean("send_fragment_result", false)
            findNavController().navigate(
                R.id.action_evaAddLeadFragment_to_evaCameraFragment,
                bundle
            )
        }
        binding.cvBusinessCard.setOnClickListener {
            val bundle = Bundle()
            bundle.putString("mode", "card")
            bundle.putBoolean("send_fragment_result", false)
            findNavController().navigate(
                R.id.action_evaAddLeadFragment_to_evaCameraFragment,
                bundle
            )
        }
        binding.btnRecord.setOnClickListener {
            checkAudioPermission()
        }
        binding.ivStopRecording.setOnClickListener {
            showSavedRecordingFile()
        }

        binding.ivPlayPauseRecording.setOnClickListener {
            when {
                recordService?.isRecordingPaused() == true -> {
                    recordService?.resumeRecording()
                }

                recordService?.isRecordingInProgress() == true -> {
                    recordService?.pauseRecording()
                }

                else -> {
                    recordService?.startRecording()
                }
            }
            updatePlayPauseButton()
        }

        binding.incToolbar.profileImageCard.setOnClickListener {
            findNavController().navigate(R.id.action_evaAddLeadFragment_to_evaUserProfileFragment)
        }
    }

    private fun initObserver() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.checkExhibitor(licenseCode!!).collect {
                        if (it != null) {
                            showExhibitorDetail(it)
                        }
                    }
                }
                launch {
                    viewModel.getLeadList().collect {
                        leadList = it as ArrayList
                    }
                }
                launch {
                    viewModel.getLeadForm().collect {
                        if (it != null) {
                            showOptionsAsPerForm(it)
                        }
                    }
                }
            }
        }
    }

    private fun showOptionsAsPerForm(leadForm: EvaLeadForm) {
        val captureMethods = leadForm.leadForm?.captureMethods
        if (captureMethods.isNullOrEmpty()) return

        val parent = binding.llcLeadActionBtn

        binding.cvQrCode.visibility = View.GONE
        binding.cvBusinessCard.visibility = View.GONE
        binding.cvAddManual.visibility = View.GONE

        parent.removeView(binding.cvQrCode)
        parent.removeView(binding.cvBusinessCard)
        parent.removeView(binding.cvAddManual)

        val sortedMethods = captureMethods
            .filter { it.enabled == true }
            .sortedBy { it.order ?: 0 }

        var index = 0
        for (method in sortedMethods) {
            when (method.key) {
                "qr" -> {
                    binding.cvQrCode.visibility = View.VISIBLE
                    parent.addView(binding.cvQrCode, index++)
                }
                "business_card" -> {
                    binding.cvBusinessCard.visibility = View.VISIBLE
                    parent.addView(binding.cvBusinessCard, index++)
                }
                "manual" -> {
                    binding.cvAddManual.visibility = View.VISIBLE
                    parent.addView(binding.cvAddManual, index++)
                }
            }
        }
    }

    private fun showExhibitorDetail(exhibitor: Exhibitor) {
        binding.incToolbar.apply {
            tvEventName.text = exhibitor.eventName
            tvEventLocation.text = exhibitor.exhibitorTitle
        }
    }

    private fun updatePlayPauseButton() {
        when {
            recordService?.isRecordingPaused() == true -> {
                binding.ivPlayPauseRecording.setImageResource(R.drawable.ic_play)
            }

            recordService?.isRecordingInProgress() == true -> {
                binding.ivPlayPauseRecording.setImageResource(R.drawable.ic_pause)
            }

            else -> {
//                binding.ivPlayPauseRecording.setImageResource(R.drawable.ic_pause)
            }
        }
    }

    private fun showSavedRecordingFile() {
        showConfirmationDialog()
    }

    private fun showConfirmationDialog() {
        val confirmationDialog = EvaConfirmationDialog()
        val bundle = Bundle()
        bundle.putString("heading", mContext.getString(R.string.eva_stop_recording))
        bundle.putString("sub_heading", mContext.getString(R.string.eva_stop_record_msg))
        bundle.putString("primary_btn_text", mContext.getString(R.string.eva_save))
        bundle.putString("seconday_btn_text", mContext.getString(R.string.eva_discard))
        bundle.putInt("icon_bgcolor", R.color.color_lime_green)
        bundle.putInt("ivIcon", R.drawable.ic_mic_white)
        confirmationDialog.arguments = bundle
        confirmationDialog.isCancelable = false
        confirmationDialog.apply {
            onConfirmationListener = { isPrimaryBtnClicked ->
                recordService?.removeProgressCallback()
                val file = recordService?.stopRecording()
                binding.waveRecording.addAmplitude(0)
                binding.btnRecord.visibility = View.VISIBLE
                binding.clRecording.visibility = View.GONE
                file?.let {
                    if (isPrimaryBtnClicked) {
                        showAudioSelectionDialog(it)
                    } else {
                        deleteRecordingFile(it)
                    }
                }
                dismiss()
            }
        }.show(requireActivity().supportFragmentManager, "EvaConfirmationAudioDialog")
    }

    fun showAudioSelectionDialog(audioFile: File) {
        val leadSelectionDialog = EvaLeadAudioSelectionDialog()
        val bundle = Bundle()
        bundle.putParcelableArrayList("lead_list", leadList)
        leadSelectionDialog.arguments = bundle
        leadSelectionDialog.isCancelable = false
        leadSelectionDialog.apply {
            onItemClickListener = { action, leadName ->
                when (action) {
                    "dismiss" -> deleteRecordingFile(audioFile)
                    "save_only" -> {
                        recordService?.saveRecordingIntoDb(audioFile, "personal")
                    }

                    "save" -> {
                        saveRecordingWithLeadDetail(leadName, audioFile)
                    }
                }
                dismiss()
            }
        }.show(requireActivity().supportFragmentManager, "EvaSaveLeadRecordingDialog")
    }

    fun saveRecordingWithLeadDetail(leadName: EvaLeadData?, audioFile: File) {
        if (leadName != null && leadName.leadLocalId.isNotBlank()) {
            val movedAudio = FileUtils.moveFileToLeadFolder(mContext, audioFile, leadName.leadLocalId)
            recordService?.saveRecordingIntoDb(movedAudio, "lead")
            leadName.audioFilePath = movedAudio.name
            viewModel.updateLeadData(leadName)
        } else {
            recordService?.saveRecordingIntoDb(audioFile, "lead")
            if (leadName != null) {
                leadName.audioFilePath = audioFile.name
                viewModel.updateLeadData(leadName)
            }
        }
    }

    fun deleteRecordingFile(audioFile: File) {
        if (audioFile.exists()) {
            if (audioFile.delete()) {
                log.d(TAG, "audio discarded and deleted file ${audioFile.absolutePath}")
            }
        }

    }

    private fun startRecordingAtBackground() {
        recordService?.setOnProgressListener { progress, amplifiy ->
            binding.clRecording.visibility = View.VISIBLE
            binding.ivPlayPauseRecording.setImageResource(R.drawable.ic_pause)
            binding.btnRecord.visibility = View.GONE
            log.d("Recording", "progress ${progress}, amp: $amplifiy")

            val hrs = progress / 3600
            val mins = (progress % 3600) / 60
            val secs = progress % 60
            val duration = if (hrs > 0) {
                String.format("%02d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format("%02d:%02d", mins, secs)
            }
            binding.tvDuration.text = duration
            binding.waveRecording.addAmplitude(amplifiy)
        }
        recordService?.startRecording()
    }

    private fun checkAudioPermission() {
        if (checkPermissions()) {
            startRecordingAtBackground()
        } else {
            requestPermissions()
        }
    }

    private fun checkPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(
            mContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermissions() {
        ActivityCompat.requestPermissions(
            requireActivity(),
            arrayOf(Manifest.permission.RECORD_AUDIO),
            REQUEST_PERMISSION_CODE
        )
    }

    override fun onPermissionResult(permission: Map<String, Boolean>, requestCode: Int) {
        if (permission[Manifest.permission.RECORD_AUDIO] == true) {
            startRecordingAtBackground()
        }
    }

    companion object {
        fun newInstance() = EvaAddLeadFragment()
        private const val REQUEST_PERMISSION_CODE = 1001
    }
}