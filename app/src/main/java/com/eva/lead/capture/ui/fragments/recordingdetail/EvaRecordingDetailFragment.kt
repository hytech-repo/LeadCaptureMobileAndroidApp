package com.eva.lead.capture.ui.fragments.recordingdetail

import android.Manifest
import android.content.Context
import android.media.MediaPlayer
import android.media.audiofx.Visualizer
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.eva.lead.capture.R
import com.eva.lead.capture.databinding.FragmentEvaRecordingDetailBinding
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.utils.FileUtils
import com.eva.lead.capture.utils.LocalAudioTranscriber
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.convertIntoDate
import com.eva.lead.capture.utils.getExternalFolderPath
import com.eva.lead.capture.utils.showToast
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.io.File
import java.util.TimeZone

class EvaRecordingDetailFragment :
    BaseFragment<FragmentEvaRecordingDetailBinding, EvaRecordingDetailViewModel>(
        EvaRecordingDetailViewModel::class.java
    ) {
    private lateinit var mContext: Context
    private lateinit var recordingName: String
    private lateinit var recordingType: String
    private var recordingPath: String = ""
    private var mediaPlayer: MediaPlayer? = null
    private var isPlayingAudio = false
    private var audioFile: File? = null
    private var visualizer: Visualizer? = null
    private val audioPermission = arrayOf(Manifest.permission.RECORD_AUDIO)
    private var leadList: ArrayList<EvaLeadData> = arrayListOf()
    private var currentTranscript: String = ""
    private var currentSummary: String = ""

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "EvaRecordingDetailFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): FragmentEvaRecordingDetailBinding {
        return FragmentEvaRecordingDetailBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.initBundle()
        this.initView()
        this.initListener()
        this.fetchLeadListDb()
        this.prepareMediaPlayer()
        this.loadOrGenerateTranscript()
    }

    private fun initBundle() {
        if (arguments != null) {
            recordingName = arguments!!.getString("recording_name", "")
            recordingType = arguments!!.getString("recording_type", "")
            recordingPath = arguments!!.getString("recording_path", "")
        }
    }

    private fun initAdapter() {
        val leadsName = leadList.map { "${it.firstName.orEmpty()} ${it.lastName.orEmpty()}".trim() }
        val leadAdapter = ArrayAdapter<String>(
            mContext,
            R.layout.dropdown_text_item,
            leadsName.toMutableList()
        )
        val currentFileName = audioFile?.name ?: recordingName
        val assignedIndex = leadList.indexOfFirst { lead ->
            !lead.audioFilePath.isNullOrBlank() &&
                (lead.audioFilePath == currentFileName || lead.audioFilePath == recordingName)
        }
        binding.actvLeadDropDown.apply {
            setAdapter(leadAdapter)
            if (assignedIndex in leadsName.indices) {
                setText(leadsName[assignedIndex], false)
            }
            setOnItemClickListener { _, _, position, _ ->
                onItemSelected(leadList[position])
            }
        }
    }

    private fun onItemSelected(data: EvaLeadData) {
        val currentFile = audioFile
        val currentFileName = currentFile?.name ?: recordingName
        val nowUtc = System.currentTimeMillis().convertIntoDate(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            TimeZone.getTimeZone("UTC")
        )

        // Detach this audio recording from any previous lead that held it
        leadList.forEach { existingLead ->
            if (existingLead.leadLocalId != data.leadLocalId &&
                !existingLead.audioFilePath.isNullOrBlank() &&
                (existingLead.audioFilePath == currentFileName || existingLead.audioFilePath == recordingName)
            ) {
                existingLead.audioFilePath = null
                existingLead.updatedAt = nowUtc
                existingLead.isSync = 0
                viewModel.updateLeadData(existingLead)
            }
        }

        if (currentFile != null && currentFile.exists() && data.leadLocalId.isNotBlank()) {
            val oldPath = currentFile.absolutePath
            val movedFile = FileUtils.moveFileToLeadFolder(mContext, currentFile, data.leadLocalId)
            audioFile = movedFile
            recordingPath = movedFile.absolutePath
            recordingName = movedFile.name
            recordingType = "lead"
            data.audioFilePath = movedFile.name
            viewModel.updateRecordingAssignment(oldPath, movedFile.absolutePath, "lead")
            if (currentTranscript.isNotBlank() && oldPath != movedFile.absolutePath) {
                lifecycleScope.launch {
                    viewModel.saveTranscript(movedFile.absolutePath, currentTranscript, currentSummary)
                }
            }
        } else {
            data.audioFilePath = recordingName
        }

        data.updatedAt = nowUtc
        data.isSync = 0
        viewModel.updateLeadData(data)

        binding.tvLeadRecord.text = "Change Lead Record"
        val leadName = "${data.firstName.orEmpty()} ${data.lastName.orEmpty()}".trim().ifEmpty { "lead" }
        mContext.showToast("Audio recording updated for $leadName", ToastType.SUCCESS)
    }

    private fun fetchLeadListDb() {
        lifecycleScope.launch {
            val leads = viewModel.getLeadList().firstOrNull()
            if (leads != null) {
                leadList = leads as ArrayList
                initAdapter()
            }
        }
    }

    private fun prepareMediaPlayer() {
        val file = audioFile
        if (file == null || !file.exists()) {
            mContext.showToast("Audio file not found", ToastType.ERROR)
            return
        }
        mediaPlayer = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            prepare()
            setOnCompletionListener {
                isPlayingAudio = false
                updatePlayPauseButton()
                setVisualizerEnabled(false)
                binding.waveRecording.clearWaveform()
            }
        }
        checkAudioPermissionAndSetupVisualizer()
    }

    private fun checkAudioPermissionAndSetupVisualizer() {
        if (hasPermission(audioPermission)) {
            setupVisualizer()
        } else {
            requestPermission(audioPermission, REQUEST_AUDIO_PERMISSION)
        }
    }

    override fun onPermissionResult(permission: Map<String, Boolean>, requestCode: Int) {
        if (requestCode == REQUEST_AUDIO_PERMISSION &&
            permission[Manifest.permission.RECORD_AUDIO] == true
        ) {
            setupVisualizer()
        }
    }

    private fun setupVisualizer() {
        if (!hasPermission(audioPermission)) return
        val sessionId = mediaPlayer?.audioSessionId ?: return
        if (sessionId <= 0) return

        releaseVisualizer()
        try {
            visualizer = Visualizer(sessionId).apply {
                val captureRange = Visualizer.getCaptureSizeRange()
                if (captureRange.size >= 2) {
                    captureSize = captureRange[1]
                }
                setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (!isAdded || view == null) return
                        waveform?.forEach { b ->
                            binding.waveRecording.addAmplitude(b.toInt() * 75)
                        }
                    }

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {
                    }
                }, Visualizer.getMaxCaptureRate() / 2, true, false)

                enabled = isPlayingAudio
            }
        } catch (e: Exception) {
            log.e(TAG, "Failed to initialize Visualizer: ${e.message}")
            releaseVisualizer()
        }
    }

    private fun setVisualizerEnabled(isEnabled: Boolean) {
        try {
            visualizer?.enabled = isEnabled
        } catch (e: Exception) {
            log.e(TAG, "Failed to update Visualizer state: ${e.message}")
        }
    }

    private fun releaseVisualizer() {
        try {
            visualizer?.setDataCaptureListener(null, 0, false, false)
            visualizer?.enabled = false
            visualizer?.release()
        } catch (e: Exception) {
            log.e(TAG, "Failed to release Visualizer: ${e.message}")
        } finally {
            visualizer = null
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        releaseVisualizer()
        mediaPlayer?.release()
        mediaPlayer = null
    }

    private fun initListener() {
        binding.incToolbar.ivBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.ivPlayPause.setOnClickListener {
            if (isPlayingAudio) {
                pauseAudio()
            } else {
                playAudio()
            }
        }

        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                renderSelectedTabContent(tab?.position ?: 0)
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })
    }

    private fun initView() {
        binding.incToolbar.tvTitle.text = "Recordings"
        binding.incToolbar.llcbtn.visibility = View.GONE

        val pathFile = if (recordingPath.isNotEmpty()) File(recordingPath) else null
        audioFile = if (pathFile != null && pathFile.exists()) {
            pathFile
        } else {
            val audioDir = mContext.getExternalFolderPath("recording")
            File(audioDir, recordingName)
        }
        binding.tvLeadRecord.visibility = View.VISIBLE
        binding.tilLeadDropDown.visibility = View.VISIBLE
        binding.tvLeadRecord.text = if (recordingType == "lead") {
            "Change Lead Record"
        } else {
            "Add to Lead Record"
        }
    }

    private fun playAudio() {
        try {
            mediaPlayer?.start()
            isPlayingAudio = true
            updatePlayPauseButton()
            setVisualizerEnabled(true)
        } catch (e: Exception) {
            e.printStackTrace()
            mContext.showToast("Error playing audio", ToastType.ERROR)
        }
    }

    private fun pauseAudio() {
        mediaPlayer?.pause()
        isPlayingAudio = false
        updatePlayPauseButton()
        setVisualizerEnabled(false)
        binding.waveRecording.clearWaveform()
    }

    private fun updatePlayPauseButton() {
        if (isPlayingAudio) {
            binding.ivPlayPause.setImageResource(R.drawable.ic_pause)
        } else {
            binding.ivPlayPause.setImageResource(R.drawable.ic_play)
        }
    }

    private fun loadOrGenerateTranscript() {
        val file = audioFile
        if (file == null || !file.exists()) return

        showTranscriptStatus("Checking audio transcript...")
        viewLifecycleOwner.lifecycleScope.launch {
            val cached = viewModel.getRecordingByFilePath(file.absolutePath)
            val cachedTranscript = cached?.transcript?.trim().orEmpty()
            if (cachedTranscript.isNotEmpty()) {
                currentTranscript = cachedTranscript
                currentSummary = cached?.summary?.takeIf { it.isNotBlank() }
                    ?: LocalAudioTranscriber.buildLocalSummary(cachedTranscript)
                renderSelectedTabContent(binding.tabLayout.selectedTabPosition)
                return@launch
            }

            val result = LocalAudioTranscriber.transcribe(mContext, file) { status ->
                if (isAdded) {
                    showTranscriptStatus(status)
                }
            }
            when (result) {
                is LocalAudioTranscriber.Result.Success -> {
                    currentTranscript = result.transcript.ifBlank { "No speech detected in audio." }
                    currentSummary = result.summary.ifBlank { currentTranscript }
                    if (result.transcript.isNotBlank()) {
                        viewModel.saveTranscript(file.absolutePath, currentTranscript, currentSummary)
                    }
                    renderSelectedTabContent(binding.tabLayout.selectedTabPosition)
                }
                is LocalAudioTranscriber.Result.Error -> {
                    showTranscriptStatus(result.message)
                }
            }
        }
    }

    private fun showTranscriptStatus(message: String) {
        binding.llTranscriptContainer.visibility = View.VISIBLE
        binding.tvTranscriptContent.text = message
    }

    private fun renderSelectedTabContent(tabPosition: Int) {
        binding.llTranscriptContainer.visibility = View.VISIBLE
        binding.tvTranscriptContent.text = if (tabPosition == 1) {
            currentSummary.ifBlank { currentTranscript }
        } else {
            currentTranscript
        }
    }

    companion object {
        private const val REQUEST_AUDIO_PERMISSION = 1002
        fun newInstance() = EvaRecordingDetailFragment()
    }

}


