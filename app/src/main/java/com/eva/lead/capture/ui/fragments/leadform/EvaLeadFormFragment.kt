package com.eva.lead.capture.ui.fragments.leadform

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.databinding.FragmentEvaLeadFormBinding
import com.eva.lead.capture.domain.model.LeadFormField
import com.eva.lead.capture.domain.model.LeadQuestion
import com.eva.lead.capture.domain.model.LeadQuickNote
import com.eva.lead.capture.domain.model.LeadTag
import com.eva.lead.capture.domain.model.QuickNote
import com.eva.lead.capture.domain.model.SavedQuestionAnswer
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.EvaLeadForm
import com.eva.lead.capture.domain.model.entity.QuestionInfo
import com.eva.lead.capture.services.EvaRecordAudioService
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.ui.dialog.EvaConfirmationDialog
import com.eva.lead.capture.ui.fragments.camera.CapturedBusinessCardData
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.convertIntoDate
import com.eva.lead.capture.utils.formatDuration
import com.eva.lead.capture.utils.getDrawableStatus
import com.eva.lead.capture.utils.getExternalFolderPath
import com.eva.lead.capture.utils.observe
import com.eva.lead.capture.utils.showToast
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.io.File
import java.util.TimeZone
import java.util.UUID

class EvaLeadFormFragment :
    BaseFragment<FragmentEvaLeadFormBinding, EvaLeadFormViewModel>(EvaLeadFormViewModel::class.java) {

    private lateinit var mContext: Context
    private var isRecording = false
    private var startTime: Long = 0
    private lateinit var handler: Handler
    private lateinit var updateTimeRunnable: Runnable
    private var fileName: String = ""
    private lateinit var mediaRecorder: MediaRecorder
    private var recordService: EvaRecordAudioService? = null
    private var isBound = false
    private var userInfo: CapturedBusinessCardData? = null
    private var leadDetail: EvaLeadData? = null
    private var leadLocalId: String? = null
    private val emailRegex = Regex(AppConstants.EMAIL_REGEX)
    private val phoneRegex = Regex(AppConstants.PHONE_REGEX)
    private val audioPermission = arrayOf(Manifest.permission.RECORD_AUDIO)
    private val selectedSlots = arrayOfNulls<String>(2)
    private var clickedImageSlot: Int = -1
    private var isBundleInitialized = false
    private var mediaPlayer: MediaPlayer? = null
    private var isMuted = false
    private var leadMode: String = "manual"

    private val mediaAdapter: EvaAttachedMediaAdapter by lazy {
        EvaAttachedMediaAdapter(mContext)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "EvaAddManuallyFragment"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        parentFragmentManager.setFragmentResultListener("scan_result", this) { _, bundle ->
            val scanData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                bundle.getParcelable("user_info", CapturedBusinessCardData::class.java)
            } else {
                bundle.getParcelable<CapturedBusinessCardData>("user_info")
            }

            scanData?.let { data ->
                if (data.qrCodes.isNotEmpty() || data.businessCardInfo.isNotEmpty()) {
                    userInfo = data
                    randerInfo(data)
                }
                val targetSlot = when {
                    clickedImageSlot in selectedSlots.indices -> clickedImageSlot
                    else -> selectedSlots.indexOfFirst { it.isNullOrEmpty() }.takeIf { it != -1 } ?: 0
                }
                selectedSlots[targetSlot] = data.imagePath
                clickedImageSlot = -1
                mediaAdapter.setList(selectedSlots.toList())
            }
        }
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): FragmentEvaLeadFormBinding {
        return FragmentEvaLeadFormBinding.inflate(inflater, container, false)
    }

    override fun onStart() {
        super.onStart()
        val intent = Intent(mContext, EvaRecordAudioService::class.java)
//        mContext.startService(intent)
        mContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        if (recordService != null) {
            checkAudioPermission()
        }
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.initBundle()
        this.init()
        this.initObserver()
        this.initListener()
        this.randerLeadDetail()
    }

    private fun initBundle() {
        if (arguments != null && !isBundleInitialized) {
            isBundleInitialized = true
            this.checkUserBundle()
            this.checkLeadDetail()
        }
    }

    private fun checkUserBundle() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            userInfo = arguments!!.getParcelable("user_info", CapturedBusinessCardData::class.java)
        } else {
            userInfo = arguments!!.getParcelable<CapturedBusinessCardData>("user_info")
        }
        leadMode = arguments!!.getString("lead_mode", "manual")
        if (userInfo != null) {
            selectedSlots[0] = userInfo!!.imagePath
        }
    }

    private fun checkLeadDetail() {
        leadLocalId = arguments?.getString("lead_local_id")
    }

    private fun isEditMode(): Boolean = !leadLocalId.isNullOrBlank()

    private fun showLeadDetailOnUI(leadDetail: EvaLeadData) {
        binding.btnSave.text = "Update Lead"
        val savedFieldMap = parseSavedFieldDetail(leadDetail.fieldDetail)
        dynamicEditTexts.forEach { (key, editText) ->
            val value = savedFieldMap[key] ?: legacyFieldValue(leadDetail, key)
            editText.setText(value.orEmpty())
        }

        binding.incToolbar.tvRecording.visibility = View.GONE

        val idToSelect = dynamicTags.entries.firstOrNull {
            it.value.equals(leadDetail.tag, ignoreCase = true)
        }?.key
        if (idToSelect != null) {
            binding.rgLeads.check(idToSelect)
        }

        if (leadDetail.audioFilePath != null) {
            binding.incAudio.audioPlayerContainer.visibility = View.VISIBLE
            loadAudioPlayer(leadDetail.audioFilePath!!)
        }
    }

    private fun legacyFieldValue(leadDetail: EvaLeadData, key: String): String? {
        return when (key.lowercase()) {
            "first_name" -> leadDetail.firstName
            "last_name" -> leadDetail.lastName
            "email" -> leadDetail.email
            "phone_number", "phone" -> leadDetail.phone
            "company_name", "company" -> leadDetail.companyName
            "job_title", "designation" -> leadDetail.designation
            "notes" -> leadDetail.notes
            else -> null
        }
    }

    private fun loadAudioPlayer(audioFile: String) {
        mediaPlayer?.release()
        val dir = mContext.getExternalFolderPath("recording")
        val file = File(dir, audioFile)
        mediaPlayer = MediaPlayer.create(mContext, Uri.fromFile(file))
        binding.incAudio.seekBar.max = mediaPlayer?.duration ?: 0
        val total = mediaPlayer?.duration?.toLong()?.formatDuration() ?: 0
        binding.incAudio.tvTime.text = "00:00 / $total"
        mediaPlayer?.setOnCompletionListener {
            binding.incAudio.btnPlayPause.setImageResource(R.drawable.ic_play)
        }
    }

    private fun toggleMute() {
        if (isMuted) {
            // Unmute
            mediaPlayer?.setVolume(1f, 1f)
            binding.incAudio.btnVolume.setImageResource(R.drawable.ic_speaker)
        } else {
            // Mute
            mediaPlayer?.setVolume(0f, 0f)
            binding.incAudio.btnVolume.setImageResource(R.drawable.ic_speaker_off)
        }
        isMuted = !isMuted
    }

    private fun updateSeekBar() {
        handler = Handler(Looper.getMainLooper())
        mediaPlayer?.let {
            binding.incAudio.seekBar.progress = it.currentPosition
            val current = it.currentPosition.toLong().formatDuration()
            val total = it.duration.toLong().formatDuration()
            binding.incAudio.tvTime.text = "$current / $total"

            if (mediaPlayer?.isPlaying == true) handler.postDelayed({ updateSeekBar() }, 500)
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as EvaRecordAudioService.AudioBinder
            recordService = binder.getService()
            isBound = true
            checkAudioPermission()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            recordService = null
        }
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as EventHostActivity).showHideBottomNavBar(false)
    }

    private fun init() {
        val editMode = isEditMode()
        val title = if (editMode) "Lead Details" else "Add Manually"
        binding.incToolbar.tvTitle.text = title
        binding.incToolbar.llcbtn.visibility = View.GONE
        binding.incToolbar.tvRecording.visibility = if (editMode) View.GONE else View.VISIBLE

        userInfo?.let { this.randerInfo(it) }

        this.initMediaRecyclerView()
    }

    private fun randerInfo(data: CapturedBusinessCardData) {
        if (data.qrCodes.isNotEmpty()) {
            val text = data.qrCodes.toString()
            dynamicEditTexts["additional_info"]?.setText(text)
        }
        if (data.businessCardInfo.isNotEmpty()) {
            val name = data.businessCardInfo["name"]?.split(" ")
            if (name != null && name.isNotEmpty()) {
                if (name.size == 2) {
                    dynamicEditTexts["first_name"]?.setText(name[0])
                    dynamicEditTexts["last_name"]?.setText(name[1])
                } else {
                    dynamicEditTexts["first_name"]?.setText(name[0])
                }
            }
            val email = data.businessCardInfo["email"]
            if (!email.isNullOrEmpty()) {
                dynamicEditTexts["email"]?.setText(email)
            }
            val phone = data.businessCardInfo["phone"]
            if (!phone.isNullOrEmpty()) {
                (dynamicEditTexts["phone_number"] ?: dynamicEditTexts["phone"])?.setText(phone)
            }
            val companyName = data.businessCardInfo["company"]
            if (!companyName.isNullOrEmpty()) {
                (dynamicEditTexts["company_name"] ?: dynamicEditTexts["company"])?.setText(
                    companyName
                )
            }
            val jobTitle =
                data.businessCardInfo["job_title"] ?: data.businessCardInfo["designation"]
            if (!jobTitle.isNullOrEmpty()) {
                dynamicEditTexts["job_title"]?.setText(jobTitle)
            }
            mediaAdapter.setList(selectedSlots.toList())
        }
    }

    private fun initMediaRecyclerView() {
        binding.rvUploadMedia.apply {
            layoutManager = LinearLayoutManager(mContext, LinearLayoutManager.HORIZONTAL, false)
            adapter = mediaAdapter
        }
        mediaAdapter.setList(selectedSlots.toList())
    }

    private fun initListener() {
        mediaAdapter.onItemClickListener = { _, action, position ->
            if (action == "add") {
                clickedImageSlot = position
                openCameraForClickedImage()
            } else if (action == "remove") {
                if (position in selectedSlots.indices) {
                    val image = selectedSlots[position]
                    val file = File(image)
                    if (file.exists()) {
                        file.delete()
                    }
                    selectedSlots[position] = null
                    mediaAdapter.setList(selectedSlots.toList())
                }
            }
        }
        binding.incAudio.btnPlayPause.setOnClickListener {
            playPauseAudioFile()
        }
        binding.incAudio.btnVolume.setOnClickListener {
            toggleMute()
        }
        binding.incAudio.seekBar.setOnSeekBarChangeListener(object :
            SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) mediaPlayer?.seekTo(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        binding.incToolbar.ivBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.btnSave.setOnClickListener {
            if (validateLoginField()) {
                takeConfirmationFromUser()
            }
        }

        binding.rgLeads.setOnCheckedChangeListener { group, checkedId ->
            for (i in 0 until group.childCount) {
                val child = group.getChildAt(i) as? RadioButton ?: continue
                child.background =
                    ContextCompat.getDrawable(mContext, R.drawable.bg_rounded_stroke_16)
            }
            val selectedRb = group.findViewById<RadioButton>(checkedId)
            val tagKey = dynamicTags[checkedId] ?: ""
            selectedRb?.background = mContext.getDrawableStatus(tagKey)
        }
    }

    private fun randerLeadDetail() {
        lifecycleScope.launch {
            if (!leadLocalId.isNullOrEmpty()) {
                leadDetail = viewModel.getLeadByLocalId(leadLocalId!!).firstOrNull()
                if (leadDetail != null) {
                    showLeadDetailOnUI(leadDetail!!)
                }
            }
        }
    }

    private fun playPauseAudioFile() {
        mediaPlayer?.let {
            if (it.isPlaying) {
                mediaPlayer?.pause()
                binding.incAudio.btnPlayPause.setImageResource(R.drawable.ic_play)
            } else {
                mediaPlayer?.start()
                binding.incAudio.btnPlayPause.setImageResource(R.drawable.ic_pause)
                updateSeekBar()
            }
        }
    }

    private fun displayQuickNoteModel(
        quickNotes: List<QuickNote>,
        savedQuickNotes: List<LeadQuickNote> = emptyList(),
    ) {
        val sortedQuickNotes = quickNotes.sortedBy { it.order ?: Int.MAX_VALUE }
        val typeRegular = ResourcesCompat.getFont(mContext, R.font.sf_pro_regular)
        val typeMedium = ResourcesCompat.getFont(mContext, R.font.sf_pro_medium)

        val questionBlock = LinearLayoutCompat(mContext).apply {
            orientation = LinearLayoutCompat.VERTICAL
            setPadding(16, 8, 16, 16)
        }

        val questionTextView = TextView(mContext).apply {
            text = "Quick Note"
            textSize = 16f
            setTypeface(typeMedium, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
            setPadding(0, 16, 0, 16)
        }
        questionBlock.addView(questionTextView)

        val optionsGroup = LinearLayoutCompat(mContext).apply {
            orientation = LinearLayoutCompat.VERTICAL
            setPadding(0, 16, 0, 16)
        }

        sortedQuickNotes.forEach { quickNote ->
            val shouldCheck = savedQuickNotes.any { saved ->
                (!saved.id.isNullOrEmpty() && saved.id == quickNote.id) ||
                        (!saved.label.isNullOrEmpty() && saved.label.equals(
                            quickNote.label,
                            ignoreCase = true
                        ))
            }
            val checkBox = CheckBox(mContext).apply {
                tag = quickNote.id
                text = quickNote.label ?: ""
                textSize = 14f
                isChecked = shouldCheck
                setTypeface(typeRegular, Typeface.NORMAL)
                buttonTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(
                        mContext,
                        R.color.subheading_text_color
                    )
                )
                setTextColor(
                    ContextCompat.getColor(
                        mContext,
                        R.color.subheading_text_color
                    )
                )
                setPadding(0, 16, 0, 16)
            }
            optionsGroup.addView(checkBox)
        }
        questionBlock.addView(optionsGroup)
        binding.llcQuickNote.addView(questionBlock)
    }

    private fun displayFormQuestions(
        questions: List<LeadQuestion>,
        savedAnswers: List<SavedQuestionAnswer> = emptyList(),
    ) {
        val sortedQuestions = questions
            .filter { it.enabled != false }
            .sortedBy { it.order ?: Int.MAX_VALUE }
        val typeRegular = ResourcesCompat.getFont(mContext, R.font.sf_pro_regular)
        val typeMedium = ResourcesCompat.getFont(mContext, R.font.sf_pro_medium)

        sortedQuestions.forEach { questionInfo ->
            val matchedSaved = savedAnswers.firstOrNull { saved ->
                (!saved.questionId.isNullOrEmpty() && saved.questionId == questionInfo.id) ||
                        (!saved.question.isNullOrEmpty() && saved.question.equals(
                            questionInfo.text,
                            ignoreCase = true
                        ))
            }
            val selectedOptions = matchedSaved?.answer.orEmpty()

            val questionBlock = LinearLayoutCompat(mContext).apply {
                tag = questionInfo
                orientation = LinearLayoutCompat.VERTICAL
                setPadding(16, 8, 16, 16)
            }

            val questionTextView = TextView(mContext).apply {
                text = if (questionInfo.required == true) {
                    "${questionInfo.text.orEmpty()}*"
                } else {
                    questionInfo.text.orEmpty()
                }
                textSize = 16f
                setTypeface(typeMedium, Typeface.BOLD)
                setPadding(0, 16, 0, 16)
                setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
            }
            questionBlock.addView(questionTextView)

            when (questionInfo.type?.lowercase()) {
                "radio" -> {
                    val radioGroup = RadioGroup(mContext).apply {
                        orientation = RadioGroup.VERTICAL
                        setPadding(0, 16, 0, 16)
                    }
                    var idToCheck: Int? = null
                    questionInfo.options.orEmpty().forEach { option ->
                        val optionLabel = option.label.orEmpty()
                        val rbId = View.generateViewId()
                        val radioButton = RadioButton(mContext).apply {
                            id = rbId
                            tag = option.id
                            text = optionLabel
                            textSize = 14f
                            buttonDrawable =
                                ContextCompat.getDrawable(mContext, R.drawable.radio_btn_selector_2)
                            setTextColor(
                                ContextCompat.getColor(
                                    mContext,
                                    R.color.subheading_text_color
                                )
                            )
                            setTypeface(typeRegular, Typeface.NORMAL)
                            setPadding(0, 20, 0, 20)
                        }
                        radioGroup.addView(radioButton)
                        if (idToCheck == null && selectedOptions.any {
                                it.equals(
                                    optionLabel,
                                    ignoreCase = true
                                )
                            }) {
                            idToCheck = rbId
                        }
                    }
                    if (idToCheck != null) {
                        radioGroup.check(idToCheck)
                    }
                    questionBlock.addView(radioGroup)
                }

                "checkbox" -> {
                    val optionsContainer = LinearLayoutCompat(mContext).apply {
                        orientation = LinearLayoutCompat.VERTICAL
                        setPadding(0, 16, 0, 16)
                    }
                    questionInfo.options.orEmpty().forEach { option ->
                        val optionLabel = option.label.orEmpty()
                        val checkBox = CheckBox(mContext).apply {
                            tag = option.id
                            text = optionLabel
                            textSize = 14f
                            isChecked =
                                selectedOptions.any { it.contains(optionLabel, ignoreCase = true) }
                            setTypeface(typeRegular, Typeface.NORMAL)
                            buttonTintList = ColorStateList.valueOf(
                                ContextCompat.getColor(
                                    mContext,
                                    R.color.subheading_text_color
                                )
                            )
                            setTextColor(
                                ContextCompat.getColor(
                                    mContext,
                                    R.color.subheading_text_color
                                )
                            )
                            setPadding(0, 20, 0, 20)
                        }
                        optionsContainer.addView(checkBox)
                    }
                    questionBlock.addView(optionsContainer)
                }

                else -> {
                    val editText = EditText(mContext).apply {
                        background =
                            ContextCompat.getDrawable(mContext, R.drawable.bg_rounded_stroke_16)
                        hint = questionInfo.text ?: ""
                        setText(selectedOptions.firstOrNull().orEmpty())
                        textSize = 14f
                        setTypeface(typeRegular, Typeface.NORMAL)
                        setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
                        val pad = 16.dpToPx(mContext)
                        setPadding(pad, pad, pad, pad)
                    }
                    questionBlock.addView(editText)
                }
            }
            binding.llcQuestionContainer.addView(questionBlock)
        }
    }

    private fun displayQuestions(questions: List<QuestionInfo>) {
        val typeRegular = ResourcesCompat.getFont(mContext, R.font.sf_pro_regular)
        val typeMedium = ResourcesCompat.getFont(mContext, R.font.sf_pro_medium)

        val savedQuestionAnswer = HashMap<String, String>()
        if (leadDetail != null) {
//            if (!leadDetail!!.questionAnswer.isNullOrEmpty()) {
//                val dbQuestionAnswer = leadDetail!!.questionAnswer?.split("::")
//                if (!dbQuestionAnswer.isNullOrEmpty()) {
//                    for (quesAns in dbQuestionAnswer) {
//                        val arr = quesAns.split("=")
//                        if (!arr.isNullOrEmpty() && arr.size == 2) {
//                            savedQuestionAnswer.put(arr[0], arr[1])
//                        }
//                    }
//                }
//            }
        }

        questions.forEach { questionInfo ->
            // Create a TextView for the question

            val questionBlock = LinearLayoutCompat(mContext).apply {
                orientation = LinearLayoutCompat.VERTICAL
                setPadding(16, 8, 16, 16)
            }

            // Add question text to the question block
            val questionTextView = TextView(mContext).apply {
                text = questionInfo.question
                textSize = 16f
                setTypeface(typeMedium, Typeface.BOLD)
                setPadding(0, 16, 0, 16)
                setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
            }
            questionBlock.addView(questionTextView)

            val selectedOption = arrayListOf<String>()
            val options = savedQuestionAnswer[questionInfo.question]?.split("|||")
            if (!options.isNullOrEmpty()) {
                selectedOption.addAll(options)
            }

            // Showing options
            if (questionInfo.isMultipleChoice == false) {
                val radioGroup = RadioGroup(mContext).apply {
                    orientation = RadioGroup.VERTICAL
                    setPadding(0, 16, 0, 16)
                }

                // Add RadioButton for each option in the options list
                questionInfo.options?.forEach { option ->
                    val radioButton = RadioButton(mContext).apply {
                        text = option
                        textSize = 14f
                        if (selectedOption.contains(option)) {
                            isChecked = true
                        }
                        buttonDrawable =
                            ContextCompat.getDrawable(mContext, R.drawable.radio_btn_selector_2)
                        setTextColor(
                            ContextCompat.getColor(
                                mContext,
                                R.color.subheading_text_color
                            )
                        )
                        setTypeface(typeRegular, Typeface.NORMAL)
                        setPadding(0, 20, 0, 20)
                    }
                    radioGroup.addView(radioButton)
                }
                questionBlock.addView(radioGroup)
            } else {
                val radioGroup = LinearLayoutCompat(mContext).apply {
                    orientation = LinearLayoutCompat.VERTICAL
                    setPadding(0, 16, 0, 16)
                }
                questionInfo.options?.forEach { option ->
                    val checkBox = CheckBox(mContext).apply {
                        text = option
                        textSize = 14f
                        if (selectedOption.contains(option)) {
                            isChecked = true
                        }
                        setTypeface(typeRegular, Typeface.NORMAL)
                        buttonTintList = ColorStateList.valueOf(
                            ContextCompat.getColor(
                                mContext,
                                R.color.subheading_text_color
                            )
                        )
                        setTextColor(
                            ContextCompat.getColor(
                                mContext,
                                R.color.subheading_text_color
                            )
                        )
                        setPadding(0, 20, 0, 20)
                    }
                    radioGroup.addView(checkBox)
                }
                questionBlock.addView(radioGroup)
            }
            binding.llcQuestionContainer.addView(questionBlock)
        }
    }

    private fun takeConfirmationFromUser() {
        val confirmationDialog = EvaConfirmationDialog()
        val bundle = Bundle()
        bundle.putString("heading", mContext.getString(R.string.book_appointment_heading))
        bundle.putString("sub_heading", mContext.getString(R.string.eva_schedule_appointment_msg))
        bundle.putString("primary_btn_text", mContext.getString(R.string.eva_book_appointment))
        bundle.putString("seconday_btn_text", mContext.getString(R.string.save_lead))
        bundle.putInt("icon_bgcolor", R.color.status_blue)
        bundle.putInt("ivIcon", R.drawable.ic_appointment)
        confirmationDialog.arguments = bundle
        confirmationDialog.isCancelable = false
        confirmationDialog.apply {
            onConfirmationListener = { isPrimaryBtnClicked ->
                saveLeadData(isPrimaryBtnClicked)
//                if (isPrimaryBtnClicked) {
//                } else {
//                    saveLeadData()
//                }
                dismiss()
            }
        }.show(requireActivity().supportFragmentManager, "EvaConfirmationAudioDialog")
    }

    private fun openCameraForClickedImage() {
        val bundle = Bundle()
        bundle.putString("mode", "manual")
        bundle.putBoolean("send_fragment_result", true)
        findNavController().navigate(R.id.action_evaAddManualLead_to_evaCameraFragment, bundle)
    }

    private fun showProgressOfAudio() {
        recordService?.setOnProgressListener { progress, ampl ->
            val hrs = progress / 3600
            val mins = (progress % 3600) / 60
            val secs = progress % 60
            val duration = if (hrs > 0) {
                String.format("%02d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format("%02d:%02d", mins, secs)
            }
            log.d("Recording", "progress: $progress, ampl $ampl")
            binding.incToolbar.tvRecording.text = duration
        }
        if (!isEditMode()) {
            recordService?.startRecording()
            if (recordService?.isRecordingPaused() == true) {
                recordService?.resumeRecording()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (mediaPlayer?.isPlaying == true) {
            mediaPlayer?.stop()
        }
        recordService?.removeProgressCallback()
    }


//    private var questionList: List<QuestionInfo> = emptyList()
//    private var localQuestionList: List<QuestionInfo> = emptyList()
//    private var quickNoteList: List<QuickNote> = emptyList()
    private var currentLeadForm: EvaLeadForm? = null

    private val gson = Gson()
    private val dynamicEditTexts = mutableMapOf<String, EditText>()
    private val dynamicTags = mutableMapOf<Int, String>()

    private fun Int.dpToPx(context: Context): Int =
        (this * context.resources.displayMetrics.density).toInt()

    private fun initObserver() {
        viewModel.apply {
            observe(loader) { showLoader() }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                launch {
                    if (!leadLocalId.isNullOrBlank() && leadDetail == null) {
                        leadDetail = viewModel.getLeadByLocalId(leadLocalId!!).firstOrNull()
                    }
                    viewModel.fetchFormField().collect {
                        currentLeadForm = it
                        updateFormUI()
                    }
                }
            }
        }
    }

    private fun updateFormUI() {
        val isInitialBuild = dynamicEditTexts.isEmpty()
        val previousFieldValues = dynamicEditTexts.mapValues { it.value.text?.toString().orEmpty() }
        val previousSelectedTagKey = dynamicTags[binding.rgLeads.checkedRadioButtonId]
        val previousQuickNotes = if (isInitialBuild) {
            parseSavedQuickNotes(leadDetail?.quickNoteJson)
        } else {
            collectSelectedQuickNotes()
        }
        val previousAnswers = if (isInitialBuild) {
            parseSavedAnswers(leadDetail?.answerJson)
        } else {
            collectSelectedAnswers()
        }

        binding.llcDynamicFields.removeAllViews()
        dynamicEditTexts.clear()
        binding.llcQuickNote.removeAllViews()
        binding.llcQuestionContainer.removeAllViews()

        val leadForm = currentLeadForm?.leadForm

        if (leadForm != null) {
            // 1. Dynamically render tags in RadioGroup at the top
            renderTags(leadForm.tags, previousSelectedTagKey)

            // 2. Dynamically add form fields grouped by section
            renderDynamicFields(leadForm.fields, previousFieldValues)

            // 3. Render Quick Notes sorted by order
            val sortedQuickNotes = leadForm.quickNotes
                ?.sortedBy { it.order ?: Int.MAX_VALUE }
                .orEmpty()
            if (sortedQuickNotes.isNotEmpty()) {
                binding.llcQuickNote.visibility = View.VISIBLE
                displayQuickNoteModel(sortedQuickNotes, previousQuickNotes)
            } else {
                binding.llcQuickNote.visibility = View.GONE
            }

            // 4. Render enabled Questions sorted by order
            val sortedQuestions = leadForm.questions
                ?.filter { it.enabled != false }
                ?.sortedBy { it.order ?: Int.MAX_VALUE }
                .orEmpty()
            if (sortedQuestions.isNotEmpty()) {
                binding.tvQuestions.visibility = View.VISIBLE
                binding.llcQuestionContainer.visibility = View.VISIBLE
                displayFormQuestions(sortedQuestions, previousAnswers)
            } else {
                binding.tvQuestions.visibility = View.GONE
                binding.llcQuestionContainer.visibility = View.GONE
            }

            if (isInitialBuild) {
                userInfo?.let { randerInfo(it) }
                leadDetail?.let { showLeadDetailOnUI(it) }
            }
        } else {
            binding.tvTag.visibility = View.GONE
            binding.rgLeads.visibility = View.GONE
            binding.llcDynamicFields.visibility = View.GONE
            binding.llcQuickNote.visibility = View.GONE
            binding.tvQuestions.visibility = View.GONE
            binding.llcQuestionContainer.visibility = View.GONE
        }
    }

    private fun renderTags(tags: List<LeadTag>?, previousSelectedTagKey: String?) {
        binding.rgLeads.removeAllViews()
        dynamicTags.clear()

        if (tags.isNullOrEmpty()) {
            binding.tvTag.visibility = View.GONE
            binding.rgLeads.visibility = View.GONE
            return
        }

        binding.tvTag.visibility = View.VISIBLE
        binding.rgLeads.visibility = View.VISIBLE

        val typeRegular = ResourcesCompat.getFont(mContext, R.font.sf_pro_regular)
        val targetTagKey = previousSelectedTagKey ?: leadDetail?.tag
        var idToCheck: Int? = null

        tags.forEachIndexed { index, tag ->
            val rbId = View.generateViewId()
            val tagKey = tag.key.orEmpty()
            dynamicTags[rbId] = tagKey

            val iconRes = when (tagKey.lowercase()) {
                "hot" -> R.drawable.ic_thunder
                "medium", "warm" -> R.drawable.ic_fire
                "cold" -> R.drawable.ic_cold
                else -> 0
            }

            val radioButton = RadioButton(mContext).apply {
                id = rbId
                text = tag.label ?: tagKey
                textSize = 13f
                maxLines = 1
                gravity = Gravity.CENTER
                buttonDrawable = null
                background = ContextCompat.getDrawable(mContext, R.drawable.bg_rounded_stroke_16)
                setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
                setTypeface(typeRegular, Typeface.NORMAL)
                if (iconRes != 0) {
                    setCompoundDrawablesRelativeWithIntrinsicBounds(iconRes, 0, 0, 0)
//                    compoundDrawablePadding = 5.dpToPx(mContext)
                }
                val hPad = 12.dpToPx(mContext)
                val vPad = 10.dpToPx(mContext)
                setPadding(hPad, vPad, hPad, vPad)

                layoutParams = RadioGroup.LayoutParams(
                    0,
                    RadioGroup.LayoutParams.WRAP_CONTENT,
                    1f
                ).apply {
                    if (index < tags.lastIndex) {
                        marginEnd = 10.dpToPx(mContext)
                    }
                }
            }

            binding.rgLeads.addView(radioButton)

            if (idToCheck == null && !targetTagKey.isNullOrEmpty() && tagKey.equals(
                    targetTagKey,
                    ignoreCase = true
                )
            ) {
                idToCheck = rbId
            }
        }

        val defaultId = idToCheck ?: binding.rgLeads.getChildAt(0)?.id
        if (defaultId != null) {
            binding.rgLeads.check(defaultId)
        }
    }

    private fun renderDynamicFields(
        fields: List<LeadFormField>?,
        previousValues: Map<String, String>
    ) {
        if (fields.isNullOrEmpty()) {
            binding.llcDynamicFields.visibility = View.GONE
            return
        }

        binding.llcDynamicFields.visibility = View.VISIBLE

        val typeRegular = ResourcesCompat.getFont(mContext, R.font.sf_pro_regular)
        val typeMedium = ResourcesCompat.getFont(mContext, R.font.sf_pro_medium)
        val groupedFields = fields.groupBy { it.section?.trim().orEmpty() }

        groupedFields.forEach { (sectionKey, sectionFields) ->
            if (sectionKey.isNotEmpty()) {
                val sectionHeader = TextView(mContext).apply {
                    text = formatSectionTitle(sectionKey)
                    textSize = 17f
                    setTypeface(typeMedium, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
                    layoutParams = LinearLayoutCompat.LayoutParams(
                        LinearLayoutCompat.LayoutParams.MATCH_PARENT,
                        LinearLayoutCompat.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = 16.dpToPx(mContext)
                    }
                }
                binding.llcDynamicFields.addView(sectionHeader)
            }

            sectionFields.forEach { field ->
                val fieldKey = field.key.orEmpty()
                val labelText = if (field.required == true) {
                    "${field.label.orEmpty()}*"
                } else {
                    field.label.orEmpty()
                }

                val labelView = TextView(mContext).apply {
                    text = labelText
                    textSize = 13f
                    setTypeface(typeRegular, Typeface.NORMAL)
                    setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
                    layoutParams = LinearLayoutCompat.LayoutParams(
                        LinearLayoutCompat.LayoutParams.MATCH_PARENT,
                        LinearLayoutCompat.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = 16.dpToPx(mContext)
                    }
                }

                val editText = EditText(mContext).apply {
                    background =
                        ContextCompat.getDrawable(mContext, R.drawable.bg_rounded_stroke_16)
                    hint = field.label.orEmpty()
                    textSize = 13f
                    setTypeface(typeRegular, Typeface.NORMAL)
                    setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
                    val pad = 18.dpToPx(mContext)
                    setPadding(pad, pad, pad, pad)

                    when (field.type?.lowercase()) {
                        "email" -> {
                            inputType =
                                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                            maxLines = 1
                            isSingleLine = true
                        }

                        "phone" -> {
                            inputType = InputType.TYPE_CLASS_PHONE
                            maxLines = 1
                            isSingleLine = true
                        }

                        "number" -> {
                            inputType = InputType.TYPE_CLASS_NUMBER
                            maxLines = 1
                            isSingleLine = true
                        }

                        "textarea", "multiline" -> {
                            inputType =
                                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                            minLines = 3
                            maxLines = 5
                            gravity = Gravity.TOP or Gravity.START
                        }

                        else -> {
                            inputType = InputType.TYPE_CLASS_TEXT
                            maxLines = 1
                            isSingleLine = true
                        }
                    }

                    field.maxLength?.let { maxLen ->
                        if (maxLen > 0) {
                            filters = arrayOf(InputFilter.LengthFilter(maxLen))
                        }
                    }

                    val existingValue = previousValues[fieldKey]
                    if (!existingValue.isNullOrEmpty()) {
                        setText(existingValue)
                    }

                    layoutParams = LinearLayoutCompat.LayoutParams(
                        LinearLayoutCompat.LayoutParams.MATCH_PARENT,
                        LinearLayoutCompat.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = 8.dpToPx(mContext)
                    }
                }

                if (fieldKey.isNotEmpty()) {
                    dynamicEditTexts[fieldKey] = editText
                }

                binding.llcDynamicFields.addView(labelView)
                binding.llcDynamicFields.addView(editText)
            }
        }
    }

    private fun formatSectionTitle(sectionKey: String): String {
        return when (sectionKey.lowercase()) {
            "personal" -> "Personal Information"
            "additional" -> "Additional Information"
            else -> sectionKey
                .split("_", " ")
                .filter { it.isNotBlank() }
                .joinToString(" ") { word ->
                    word.replaceFirstChar { it.uppercase() }
                }
        }
    }

    private fun showLoader() {
        showProgressDialog(false)
    }

    private fun saveLeadData(bookAppointment: Boolean) {
        val leadData = prepareLeadData()

        if (bookAppointment) {
            val bundle = Bundle()
            bundle.putParcelable("lead_detail", leadData)
            bundle.putString("appointment_mode", "from_lead")
            findNavController().navigate(
                R.id.action_evaAddManualLead_to_evaBookAppointmentFragment,
                bundle
            )
        } else {
            saveOrUpdateLeadData(leadData)
        }
    }

    private fun saveOrUpdateLeadData(leadData: EvaLeadData) {
        val audioFile = recordService?.stopRecording()
        val audioFileName = if (leadDetail == null) {
            audioFile?.name
        } else {
            leadDetail!!.audioFilePath
        }
        leadData.audioFilePath = audioFileName
        if (leadDetail == null) {
            audioFile?.let {
                recordService?.saveRecordingIntoDb(it, "lead")
            }
            viewModel.saveLeadData(leadData)
        } else {
            leadData.id = leadDetail!!.id
            viewModel.updateLeadData(leadData)
        }
        findNavController().popBackStack()
    }

    private fun prepareLeadData(): EvaLeadData {
        val tagKey = dynamicTags[binding.rgLeads.checkedRadioButtonId] ?: ""

        var namesCommaSeparated = ""
        val selectedImages = selectedSlots.filterNotNull()
        if (selectedImages.isNotEmpty()) {
            val fileNames = selectedImages.mapNotNull { filePath ->
                val file = File(filePath)
                if (file.exists()) file.name else null
            }
            namesCommaSeparated = fileNames.joinToString(",")
            log.d("Files", namesCommaSeparated)
        }

        val currentFieldValues = dynamicEditTexts.mapValues {
            it.value.text?.toString()?.trim().orEmpty()
        }
        val mergedFieldMap = parseSavedFieldDetail(leadDetail?.fieldDetail).toMutableMap().apply {
            putAll(currentFieldValues)
        }
        val fieldDetailJson = if (mergedFieldMap.isNotEmpty()) gson.toJson(mergedFieldMap) else null

        val selectedQuickNotes = collectSelectedQuickNotes()
        val quickNoteJson =
            if (selectedQuickNotes.isNotEmpty()) gson.toJson(selectedQuickNotes) else null

        val selectedAnswers = collectSelectedAnswers()
        val answerJson = if (selectedAnswers.isNotEmpty()) gson.toJson(selectedAnswers) else null

        val firstName = currentFieldValues["first_name"] ?: leadDetail?.firstName.orEmpty()
        val lastName = currentFieldValues["last_name"] ?: leadDetail?.lastName.orEmpty()
        val email = currentFieldValues["email"]
            ?: firstFieldValueByType("email", currentFieldValues)
            ?: leadDetail?.email.orEmpty()
        val phone = currentFieldValues["phone_number"]
            ?: currentFieldValues["phone"]
            ?: firstFieldValueByType("phone", currentFieldValues)
            ?: leadDetail?.phone.orEmpty()
        val company = currentFieldValues["company_name"]
            ?: currentFieldValues["company"]
            ?: leadDetail?.companyName.orEmpty()
        val designation = currentFieldValues["job_title"]
            ?: currentFieldValues["designation"]
            ?: leadDetail?.designation.orEmpty()
        val notes = currentFieldValues["notes"] ?: leadDetail?.notes.orEmpty()
        val leadLocalId = leadDetail?.leadLocalId?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString()
        val timeStamp = System.currentTimeMillis()
        val captureTime = leadDetail?.captureAt ?: timeStamp.convertIntoDate("yyyy-MM-dd'T'HH:mm:ssXXX",
            TimeZone.getTimeZone("UTC"))
        val updatedTime = timeStamp.convertIntoDate("yyyy-MM-dd'T'HH:mm:ssXXX",
            TimeZone.getTimeZone("UTC"))

        return EvaLeadData(
            leadId = leadDetail?.leadId,
            leadLocalId = leadLocalId,
            leadUniqueId = leadDetail?.leadUniqueId ?: "",
            firstName = firstName,
            lastName = lastName,
            email = email,
            phone = phone,
            designation = designation,
            companyName = company,
            notes = notes,
            tag = tagKey,
            leadSource = leadDetail?.leadSource ?: leadMode,
            captureAt = captureTime,
            capturedBy = leadDetail?.capturedBy,
            createdAt = captureTime,
            updatedAt = updatedTime,
            timestamp = leadDetail?.timestamp ?: timeStamp,
            fieldDetail = fieldDetailJson,
            quickNoteJson = quickNoteJson,
            answerJson = answerJson,
            isSync = 0,
        )
    }

    private fun firstFieldValueByType(type: String, values: Map<String, String>): String? {
        val matchingKey = currentLeadForm?.leadForm?.fields
            ?.firstOrNull { it.type.equals(type, ignoreCase = true) }
            ?.key
        return matchingKey?.let { values[it] }
    }

    private fun collectSelectedQuickNotes(): List<LeadQuickNote> {
        val selected = mutableListOf<LeadQuickNote>()
        for (i in 0 until binding.llcQuickNote.childCount) {
            val block = binding.llcQuickNote.getChildAt(i) as? LinearLayoutCompat ?: continue
            for (j in 0 until block.childCount) {
                val optionsGroup = block.getChildAt(j) as? LinearLayoutCompat ?: continue
                for (k in 0 until optionsGroup.childCount) {
                    val checkBox = optionsGroup.getChildAt(k) as? CheckBox
                    if (checkBox?.isChecked == true) {
                        selected.add(
                            LeadQuickNote(
                                id = checkBox.tag?.toString(),
                                label = checkBox.text?.toString(),
                            )
                        )
                    }
                }
            }
        }
        return selected
    }

    private fun collectSelectedAnswers(): List<SavedQuestionAnswer> {
        val answers = mutableListOf<SavedQuestionAnswer>()
        for (i in 0 until binding.llcQuestionContainer.childCount) {
            val questionBlock =
                binding.llcQuestionContainer.getChildAt(i) as? LinearLayoutCompat ?: continue
            val questionInfo = questionBlock.tag as? LeadQuestion
            val questionText =
                questionInfo?.text ?: (questionBlock.getChildAt(0) as? TextView)?.text?.toString()
            val selectedOptions = mutableListOf<String>()

            for (j in 1 until questionBlock.childCount) {
                when (val optionsContainer = questionBlock.getChildAt(j)) {
                    is RadioGroup -> {
                        val selectedId = optionsContainer.checkedRadioButtonId
                        if (selectedId != -1) {
                            val radioButton = optionsContainer.findViewById<RadioButton>(selectedId)
                            radioButton?.text?.toString()?.takeIf { it.isNotBlank() }?.let {
                                selectedOptions.add(it)
                            }
                        }
                    }

                    is LinearLayoutCompat -> {
                        for (k in 0 until optionsContainer.childCount) {
                            val checkBox = optionsContainer.getChildAt(k) as? CheckBox
                            if (checkBox?.isChecked == true) {
                                checkBox.text?.toString()?.takeIf { it.isNotBlank() }?.let {
                                    selectedOptions.add(it)
                                }
                            }
                        }
                    }

                    is EditText -> {
                        val text = optionsContainer.text?.toString()?.trim()
                        if (!text.isNullOrEmpty()) {
                            selectedOptions.add(text)
                        }
                    }
                }
            }

            if (selectedOptions.isNotEmpty()) {
                answers.add(
                    SavedQuestionAnswer(
                        questionId = questionInfo?.id,
                        question = questionText,
                        answer = selectedOptions,
                    )
                )
            }
        }
        return answers
    }

    private fun parseSavedFieldDetail(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return try {
            val type = object : TypeToken<Map<String, String>>() {}.type
            gson.fromJson<Map<String, String>>(json, type).orEmpty()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun parseSavedQuickNotes(json: String?): List<LeadQuickNote> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val element = JsonParser.parseString(json)
            if (!element.isJsonArray) return emptyList()
            val result = mutableListOf<LeadQuickNote>()
            element.asJsonArray.forEach { item ->
                if (!item.isJsonObject) return@forEach
                val obj = item.asJsonObject
                if (obj.has("label") || obj.has("id")) {
                    result.add(
                        LeadQuickNote(
                            id = obj.get("id")?.takeIf { !it.isJsonNull }?.asString,
                            label = obj.get("label")?.takeIf { !it.isJsonNull }?.asString,
                        )
                    )
                } else if (obj.has("answer") && obj.get("answer").isJsonArray) {
                    obj.getAsJsonArray("answer").forEach { ans ->
                        if (!ans.isJsonNull) {
                            result.add(LeadQuickNote(label = ans.asString))
                        }
                    }
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseSavedAnswers(json: String?): List<SavedQuestionAnswer> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val type = object : TypeToken<List<SavedQuestionAnswer>>() {}.type
            gson.fromJson<List<SavedQuestionAnswer>>(json, type).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun getSelectedAnswers(container: LinearLayoutCompat): String {
        val sb = StringBuilder()

        for (i in 0 until container.childCount) {
            val questionBlock = container.getChildAt(i) as? LinearLayoutCompat ?: continue
            val questionText = (questionBlock.getChildAt(0) as? TextView)?.text.toString()
            val selectedOptions = mutableListOf<String>()

            for (j in 1 until questionBlock.childCount) {
                val optionsContainer = questionBlock.getChildAt(j)
                when (optionsContainer) {
                    is RadioGroup -> {
                        val selectedId = optionsContainer.checkedRadioButtonId
                        if (selectedId != -1) {
                            val radioButton = optionsContainer.findViewById<RadioButton>(selectedId)
                            selectedOptions.add(radioButton.text.toString())
                        }
                    }

                    is LinearLayoutCompat -> { // checkboxes
                        for (k in 0 until optionsContainer.childCount) {
                            val checkBox = optionsContainer.getChildAt(k) as? CheckBox
                            if (checkBox?.isChecked == true) selectedOptions.add(checkBox.text.toString())
                        }
                    }
                }
            }

            if (selectedOptions.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append("::") // separator between questions
                sb.append("$questionText=${selectedOptions.joinToString("|||")}")
            }
        }

        return sb.toString()
    }

    private fun validateLoginField(): Boolean {
        currentLeadForm?.leadForm?.fields?.forEach { field ->
            val value = dynamicEditTexts[field.key]?.text?.toString()?.trim()
            if (field.required == true && value.isNullOrEmpty()) {
                mContext.showToast("${field.label} is required", ToastType.ERROR)
                return false
            }
            if (field.type.equals("email", ignoreCase = true) && !value.isNullOrEmpty()) {
                if (!emailRegex.matches(value)) {
                    mContext.showToast("Email is invalid", ToastType.ERROR)
                    return false
                }
            }
        }

        if (!currentLeadForm?.leadForm?.tags.isNullOrEmpty() &&
            (binding.rgLeads.checkedRadioButtonId == -1 || binding.rgLeads.checkedRadioButtonId == 0)
        ) {
            mContext.showToast("Please select tag", ToastType.ERROR)
            return false
        }

        for (i in 0 until binding.llcQuestionContainer.childCount) {
            val questionBlock =
                binding.llcQuestionContainer.getChildAt(i) as? LinearLayoutCompat ?: continue
            val question = questionBlock.tag as? LeadQuestion ?: continue
            if (question.required == true) {
                var answered = false
                for (j in 1 until questionBlock.childCount) {
                    when (val container = questionBlock.getChildAt(j)) {
                        is RadioGroup -> answered = container.checkedRadioButtonId != -1
                        is LinearLayoutCompat -> {
                            for (k in 0 until container.childCount) {
                                if ((container.getChildAt(k) as? CheckBox)?.isChecked == true) {
                                    answered = true
                                    break
                                }
                            }
                        }

                        is EditText -> answered =
                            !container.text?.toString()?.trim().isNullOrEmpty()
                    }
                    if (answered) break
                }
                if (!answered) {
                    mContext.showToast("${question.text} is required", ToastType.ERROR)
                    return false
                }
            }
        }
        return true
    }

    private fun checkAudioPermission() {
        if (hasPermission(audioPermission)) {
            showProgressOfAudio()
        } else {
            requestPermission(audioPermission, 10023)
        }
    }

    override fun onPermissionResult(permission: Map<String, Boolean>, requestCode: Int) {
        if (permission[Manifest.permission.RECORD_AUDIO] == true) {
            this.showProgressOfAudio()
        }
    }

    companion object {
        private const val REQUEST_PERMISSION_CODE = 1001
    }
}
