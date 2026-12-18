package com.eva.lead.capture.ui.fragments.leadform

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.media.MediaPlayer
import android.net.Uri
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
import androidx.core.os.BundleCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.databinding.FragmentEvaLeadFormBinding
import com.eva.lead.capture.domain.model.LeadFormData
import com.eva.lead.capture.domain.model.LeadFormField
import com.eva.lead.capture.domain.model.LeadQuestion
import com.eva.lead.capture.domain.model.LeadQuickNote
import com.eva.lead.capture.domain.model.LeadTag
import com.eva.lead.capture.domain.model.QuickNote
import com.eva.lead.capture.domain.model.SavedQuestionAnswer
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.EvaLeadForm
import com.eva.lead.capture.services.EvaRecordAudioService
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.ui.dialog.EvaConfirmationDialog
import com.eva.lead.capture.ui.fragments.camera.CapturedBusinessCardData
import com.eva.lead.capture.utils.FileUtils
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.convertIntoDate
import com.eva.lead.capture.utils.formatDuration
import com.eva.lead.capture.utils.getDrawableStatus
import com.eva.lead.capture.utils.getExternalFolderPath
import com.eva.lead.capture.utils.observe
import com.eva.lead.capture.utils.showToast
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class EvaLeadFormFragment :
    BaseFragment<FragmentEvaLeadFormBinding, EvaLeadFormViewModel>(EvaLeadFormViewModel::class.java) {

    private lateinit var mContext: Context
    private val seekBarHandler = Handler(Looper.getMainLooper())
    private val emailRegex = Regex(AppConstants.EMAIL_REGEX)
    private val audioPermission = arrayOf(Manifest.permission.RECORD_AUDIO)

    private var recordService: EvaRecordAudioService? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isMuted = false

    private var userInfo: CapturedBusinessCardData? = null
    private var leadDetail: EvaLeadData? = null
    private var leadLocalId: String? = null
    private var leadMode: String = "manual"
    private var currentLeadForm: EvaLeadForm? = null

    private val selectedSlots = arrayOfNulls<String>(2)
    private var clickedImageSlot: Int = -1
    private var isBundleInitialized = false
    private var isMediaLoadedFromLead = false

    private val dynamicEditTexts = mutableMapOf<String, EditText>()
    private val dynamicTags = mutableMapOf<Int, String>()

    private val fontRegular by lazy { ResourcesCompat.getFont(mContext, R.font.sf_pro_regular) }
    private val fontMedium by lazy { ResourcesCompat.getFont(mContext, R.font.sf_pro_medium) }
    private val mediaAdapter by lazy { EvaAttachedMediaAdapter(mContext) }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            recordService = (service as EvaRecordAudioService.AudioBinder).getService()
            checkAudioPermission()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            recordService = null
        }
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        mContext = context
        TAG = "EvaAddManuallyFragment"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        parentFragmentManager.setFragmentResultListener("scan_result", this) { _, bundle ->
            val scanData = BundleCompat.getParcelable(bundle, "user_info", CapturedBusinessCardData::class.java)
            scanData?.let(::handleScanResult)
        }
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): FragmentEvaLeadFormBinding = FragmentEvaLeadFormBinding.inflate(inflater, container, false)

    override fun onStart() {
        super.onStart()
        mContext.bindService(
            Intent(mContext, EvaRecordAudioService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE,
        )
        if (recordService != null) checkAudioPermission()
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as EventHostActivity).showHideBottomNavBar(false)
    }

    override fun onStop() {
        super.onStop()
        if (mediaPlayer?.isPlaying == true) mediaPlayer?.stop()
        seekBarHandler.removeCallbacksAndMessages(null)
        recordService?.removeProgressCallback()
    }

    override fun onDestroyView() {
        mediaPlayer?.release()
        mediaPlayer = null
        super.onDestroyView()
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.initBundle()
        this.initViews()
        this.initObservers()
        this.initListeners()
    }

    private fun initBundle() {
        val args = arguments ?: return
        if (isBundleInitialized) return
        isBundleInitialized = true

        userInfo = BundleCompat.getParcelable(args, "user_info", CapturedBusinessCardData::class.java)
        leadMode = args.getString("lead_mode", "manual")
        leadLocalId = args.getString("lead_local_id")
        userInfo?.imagePath?.takeIf { it.isNotBlank() }?.let { selectedSlots[0] = it }
    }

    private fun initViews() {
        binding.incToolbar.apply {
            val editMode = leadLocalId.isNullOrBlank()
            tvTitle.text = if (!editMode) "Lead Details" else "Add Manually"
            llcbtn.visibility = View.GONE
            tvRecording.visibility = if (!editMode) View.GONE else View.VISIBLE
        }

        userInfo?.let(::randerInfo)
        binding.rvUploadMedia.apply {
            layoutManager = LinearLayoutManager(mContext, LinearLayoutManager.HORIZONTAL, false)
            adapter = mediaAdapter
        }
        mediaAdapter.setList(selectedSlots.toList())
    }

    private fun initObservers() {
        viewModel.apply {
            observe(loader) { showProgressDialog(false) }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                if (!leadLocalId.isNullOrBlank() && leadDetail == null) {
                    leadDetail = viewModel.getLeadByLocalId(leadLocalId!!).firstOrNull()
                }
                viewModel.fetchFormField().collect { form ->
                    currentLeadForm = form
                    updateFormUI()
                }
            }
        }
    }

    private fun initListeners() {
        mediaAdapter.onItemClickListener = { _, action, position ->
            when (action) {
                "add" -> {
                    clickedImageSlot = position
                    openCameraForClickedImage()
                }
                "remove" -> removeImageAt(position)
            }
        }
        binding.incAudio.apply {
            btnPlayPause.setOnClickListener {
                togglePlayPauseAudio()
            }
            btnVolume.setOnClickListener {
                toggleMute()
            }
            seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) mediaPlayer?.seekTo(progress)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }

        binding.incToolbar.ivBack.setOnClickListener {
            findNavController().popBackStack()
        }
        binding.btnSave.setOnClickListener {
            if (validateFormFields()) {
                takeConfirmationFromUser()
            }
        }
        binding.rgLeads.setOnCheckedChangeListener { group, checkedId ->
            updateTagSelectionStyle(group, checkedId)
        }
    }

    private fun handleScanResult(data: CapturedBusinessCardData) {
        if (data.qrCodes.isNotEmpty() || data.businessCardInfo.isNotEmpty()) {
            userInfo = data
            randerInfo(data)
        }
        if (data.imagePath.isNotBlank()) {
            val targetSlot = when {
                clickedImageSlot in selectedSlots.indices -> clickedImageSlot
                else -> selectedSlots.indexOfFirst { it.isNullOrEmpty() }.takeIf { it != -1 } ?: 0
            }
            selectedSlots[targetSlot] = data.imagePath
            clickedImageSlot = -1
            mediaAdapter.setList(selectedSlots.toList())
        }
    }

    private fun removeImageAt(position: Int) {
        if (position !in selectedSlots.indices) return
        selectedSlots[position]?.takeIf { it.isNotEmpty() }?.let { path ->
            File(path).takeIf { it.exists() }?.delete()
        }
        selectedSlots[position] = null
        mediaAdapter.setList(selectedSlots.toList())
    }

    private fun openCameraForClickedImage() {
        val bundle = Bundle().apply {
            putString("mode", "manual")
            putBoolean("send_fragment_result", true)
        }
        findNavController().navigate(R.id.action_evaAddManualLead_to_evaCameraFragment, bundle)
    }

    // --- Dynamic Form Rendering ---

    private fun updateFormUI() {
        val isInitialBuild = dynamicEditTexts.isEmpty()
        val previousFieldValues = collectFieldValues()
        val previousTagKey = dynamicTags[binding.rgLeads.checkedRadioButtonId]
        val previousQuickNotes = if (isInitialBuild) {
            leadDetail?.quickNoteJson.orEmpty()
        } else {
            collectSelectedQuickNotes()
        }
        val previousAnswers = if (isInitialBuild) {
            leadDetail?.answerJson.orEmpty()
        } else {
            collectSelectedAnswers()
        }

        clearDynamicContainers()

        val leadForm = currentLeadForm?.leadForm
        if (leadForm == null) {
            hideFormContainers()
            return
        }

        renderTags(leadForm.tags, previousTagKey)
        renderDynamicFields(leadForm.fields, previousFieldValues)
        renderQuickNotesSection(leadForm, previousQuickNotes)
        renderQuestionsSection(leadForm, previousAnswers)

        if (isInitialBuild) {
            userInfo?.let(::randerInfo)
            leadDetail?.let(::showLeadDetailOnUI)
        }
    }

    private fun clearDynamicContainers() {
        binding.llcDynamicFields.removeAllViews()
        dynamicEditTexts.clear()
        binding.llcQuickNote.removeAllViews()
        binding.llcQuestionContainer.removeAllViews()
    }

    private fun hideFormContainers() {
        binding.tvTag.visibility = View.GONE
        binding.rgLeads.visibility = View.GONE
        binding.llcDynamicFields.visibility = View.GONE
        binding.llcQuickNote.visibility = View.GONE
        binding.tvQuestions.visibility = View.GONE
        binding.llcQuestionContainer.visibility = View.GONE
    }

    private fun renderQuickNotesSection(
        leadForm: LeadFormData,
        savedQuickNotes: List<LeadQuickNote>,
    ) {
        val sortedQuickNotes = leadForm.quickNotes?.sortedBy { it.order ?: Int.MAX_VALUE }.orEmpty()
        if (sortedQuickNotes.isNotEmpty()) {
            binding.llcQuickNote.visibility = View.VISIBLE
            displayQuickNoteModel(sortedQuickNotes, savedQuickNotes)
        } else {
            binding.llcQuickNote.visibility = View.GONE
        }
    }

    private fun renderQuestionsSection(
        leadForm: LeadFormData,
        savedAnswers: List<SavedQuestionAnswer>,
    ) {
        val sortedQuestions = leadForm.questions
            ?.filter { it.enabled != false }
            ?.sortedBy { it.order ?: Int.MAX_VALUE }
            .orEmpty()
        val hasQuestions = sortedQuestions.isNotEmpty()
        binding.tvQuestions.visibility = if (hasQuestions) View.VISIBLE else View.GONE
        binding.llcQuestionContainer.visibility = if (hasQuestions) View.VISIBLE else View.GONE
        if (hasQuestions) {
            displayFormQuestions(sortedQuestions, savedAnswers)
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

        val targetTagKey = previousSelectedTagKey ?: leadDetail?.tag
        var idToCheck: Int? = null

        tags.forEachIndexed { index, tag ->
            val radioButton = createTagRadioButton(tag, index == tags.lastIndex)
            val tagKey = tag.key.orEmpty()
            dynamicTags[radioButton.id] = tagKey
            binding.rgLeads.addView(radioButton)

            if (idToCheck == null && !targetTagKey.isNullOrEmpty() && tagKey.equals(targetTagKey, ignoreCase = true)) {
                idToCheck = radioButton.id
            }
        }

        val defaultId = idToCheck ?: binding.rgLeads.getChildAt(0)?.id
        if (defaultId != null) binding.rgLeads.check(defaultId)
    }

    private fun createTagRadioButton(tag: LeadTag, isLast: Boolean): RadioButton {
        val tagKey = tag.key.orEmpty()
        val iconRes = when (tagKey.lowercase()) {
            "hot" -> R.drawable.ic_thunder
            "medium", "warm" -> R.drawable.ic_fire
            "cold" -> R.drawable.ic_cold
            else -> 0
        }
        val hPad = 12.dpToPx()
        val vPad = 10.dpToPx()

        return RadioButton(mContext).apply {
            id = View.generateViewId()
            text = tag.label ?: tagKey
            textSize = 13f
            maxLines = 1
            gravity = Gravity.CENTER
            buttonDrawable = null
            background = ContextCompat.getDrawable(mContext, R.drawable.bg_rounded_stroke_16)
            setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
            setTypeface(fontRegular, Typeface.NORMAL)
            if (iconRes != 0) {
                setCompoundDrawablesRelativeWithIntrinsicBounds(iconRes, 0, 0, 0)
            }
            setPadding(hPad, vPad, hPad, vPad)
            layoutParams = RadioGroup.LayoutParams(0, RadioGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (!isLast) marginEnd = 10.dpToPx()
            }
        }
    }

    private fun updateTagSelectionStyle(group: RadioGroup, checkedId: Int) {
        val defaultBg = ContextCompat.getDrawable(mContext, R.drawable.bg_rounded_stroke_16)
        for (i in 0 until group.childCount) {
            (group.getChildAt(i) as? RadioButton)?.background = defaultBg
        }
        val tagKey = dynamicTags[checkedId].orEmpty()
        group.findViewById<RadioButton>(checkedId)?.background = mContext.getDrawableStatus(tagKey)
    }

    private fun renderDynamicFields(
        fields: List<LeadFormField>?,
        previousValues: Map<String, String>,
    ) {
        if (fields.isNullOrEmpty()) {
            binding.llcDynamicFields.visibility = View.GONE
            return
        }

        binding.llcDynamicFields.visibility = View.VISIBLE
        fields.groupBy { it.section?.trim().orEmpty() }.forEach { (sectionKey, sectionFields) ->
            if (sectionKey.isNotEmpty()) {
                binding.llcDynamicFields.addView(createSectionHeader(sectionKey))
            }
            sectionFields.forEach { field ->
                val fieldKey = field.key.orEmpty()
                val editText = createFieldInput(field, previousValues[fieldKey])
                if (fieldKey.isNotEmpty()) dynamicEditTexts[fieldKey] = editText
                binding.llcDynamicFields.addView(createFieldLabel(field))
                binding.llcDynamicFields.addView(editText)
            }
        }
    }

    private fun createSectionHeader(sectionKey: String): TextView {
        return TextView(mContext).apply {
            text = formatSectionTitle(sectionKey)
            textSize = 17f
            setTypeface(fontMedium, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
            layoutParams = LinearLayoutCompat.LayoutParams(
                LinearLayoutCompat.LayoutParams.MATCH_PARENT,
                LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 16.dpToPx() }
        }
    }

    private fun createFieldLabel(field: LeadFormField): TextView {
        val labelText = if (field.required == true) "${field.label.orEmpty()}*" else field.label.orEmpty()
        return TextView(mContext).apply {
            text = labelText
            textSize = 13f
            setTypeface(fontRegular, Typeface.NORMAL)
            setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
            layoutParams = LinearLayoutCompat.LayoutParams(
                LinearLayoutCompat.LayoutParams.MATCH_PARENT,
                LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 16.dpToPx() }
        }
    }

    private fun createFieldInput(field: LeadFormField, existingValue: String?): EditText {
        val pad = 18.dpToPx()
        return EditText(mContext).apply {
            background = ContextCompat.getDrawable(mContext, R.drawable.bg_rounded_stroke_16)
            hint = field.label.orEmpty()
            textSize = 13f
            setTypeface(fontRegular, Typeface.NORMAL)
            setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
            setPadding(pad, pad, pad, pad)
            configureFieldInputType(this, field.type)
            field.maxLength?.takeIf { it > 0 }?.let { filters = arrayOf(InputFilter.LengthFilter(it)) }
            if (!existingValue.isNullOrEmpty()) setText(existingValue)
            layoutParams = LinearLayoutCompat.LayoutParams(
                LinearLayoutCompat.LayoutParams.MATCH_PARENT,
                LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 8.dpToPx() }
        }
    }

    private fun configureFieldInputType(editText: EditText, type: String?) {
        when (type?.lowercase()) {
            "email" -> {
                editText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                editText.maxLines = 1
                editText.isSingleLine = true
            }
            "phone" -> {
                editText.inputType = InputType.TYPE_CLASS_PHONE
                editText.maxLines = 1
                editText.isSingleLine = true
            }
            "number" -> {
                editText.inputType = InputType.TYPE_CLASS_NUMBER
                editText.maxLines = 1
                editText.isSingleLine = true
            }
            "textarea", "multiline" -> {
                editText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                editText.minLines = 3
                editText.maxLines = 5
                editText.gravity = Gravity.TOP or Gravity.START
            }
            else -> {
                editText.inputType = InputType.TYPE_CLASS_TEXT
                editText.maxLines = 1
                editText.isSingleLine = true
            }
        }
    }

    private fun formatSectionTitle(sectionKey: String): String {
        return when (sectionKey.lowercase()) {
            "personal" -> "Personal Information"
            "additional" -> "Additional Information"
            else -> sectionKey.split("_", " ")
                .filter { it.isNotBlank() }
                .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
        }
    }

    private fun displayQuickNoteModel(
        quickNotes: List<QuickNote>,
        savedQuickNotes: List<LeadQuickNote>,
    ) {
        val block = LinearLayoutCompat(mContext).apply {
            orientation = LinearLayoutCompat.VERTICAL
            setPadding(16, 8, 16, 16)
        }
        val titleView = TextView(mContext).apply {
            text = "Quick Note"
            textSize = 16f
            setTypeface(fontMedium, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
            setPadding(0, 16, 0, 16)
        }
        val optionsGroup = LinearLayoutCompat(mContext).apply {
            orientation = LinearLayoutCompat.VERTICAL
            setPadding(0, 16, 0, 16)
        }
        quickNotes.forEach { quickNote ->
            val isChecked = savedQuickNotes.any { saved ->
                (!saved.id.isNullOrEmpty() && saved.id == quickNote.id) ||
                    (!saved.label.isNullOrEmpty() && saved.label.equals(quickNote.label, ignoreCase = true))
            }
            optionsGroup.addView(createOptionCheckBox(quickNote.id, quickNote.label.orEmpty(), isChecked, 16))
        }
        block.addView(titleView)
        block.addView(optionsGroup)
        binding.llcQuickNote.addView(block)
    }

    private fun displayFormQuestions(
        questions: List<LeadQuestion>,
        savedAnswers: List<SavedQuestionAnswer>,
    ) {
        questions.forEach { questionInfo ->
            val selectedOptions = findSavedAnswerOptions(questionInfo, savedAnswers)
            val block = LinearLayoutCompat(mContext).apply {
                tag = questionInfo
                orientation = LinearLayoutCompat.VERTICAL
                setPadding(16, 8, 16, 16)
            }
            block.addView(buildQuestionTitle(questionInfo))
            block.addView(
                when (questionInfo.type?.lowercase()) {
                    "radio" -> buildRadioOptions(questionInfo, selectedOptions)
                    "checkbox" -> buildCheckboxOptions(questionInfo, selectedOptions)
                    else -> buildTextOption(questionInfo, selectedOptions)
                }
            )
            binding.llcQuestionContainer.addView(block)
        }
    }

    private fun buildQuestionTitle(questionInfo: LeadQuestion): TextView {
        val title = if (questionInfo.required == true) "${questionInfo.text.orEmpty()}*" else questionInfo.text.orEmpty()
        return TextView(mContext).apply {
            text = title
            textSize = 16f
            setTypeface(fontMedium, Typeface.BOLD)
            setPadding(0, 16, 0, 16)
            setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
        }
    }

    private fun buildRadioOptions(
        questionInfo: LeadQuestion,
        selectedOptions: List<String>,
    ): RadioGroup {
        val radioGroup = RadioGroup(mContext).apply {
            orientation = RadioGroup.VERTICAL
            setPadding(0, 16, 0, 16)
        }
        var idToCheck: Int? = null
        questionInfo.options.orEmpty().forEach { option ->
            val optionLabel = option.label.orEmpty()
            val radioButton = RadioButton(mContext).apply {
                id = View.generateViewId()
                tag = option.id
                text = optionLabel
                textSize = 14f
                buttonDrawable = ContextCompat.getDrawable(mContext, R.drawable.radio_btn_selector_2)
                setTextColor(ContextCompat.getColor(mContext, R.color.subheading_text_color))
                setTypeface(fontRegular, Typeface.NORMAL)
                setPadding(10, 20, 0, 20)
            }
            radioGroup.addView(radioButton)
            if (idToCheck == null && selectedOptions.any { it.equals(optionLabel, ignoreCase = true) }) {
                idToCheck = radioButton.id
            }
        }
        idToCheck?.let { radioGroup.check(it) }
        return radioGroup
    }

    private fun buildCheckboxOptions(
        questionInfo: LeadQuestion,
        selectedOptions: List<String>,
    ): LinearLayoutCompat {
        return LinearLayoutCompat(mContext).apply {
            orientation = LinearLayoutCompat.VERTICAL
            setPadding(0, 16, 0, 16)
            questionInfo.options.orEmpty().forEach { option ->
                val optionLabel = option.label.orEmpty()
                val isChecked = selectedOptions.any { it.contains(optionLabel, ignoreCase = true) }
                addView(createOptionCheckBox(option.id, optionLabel, isChecked, 20))
            }
        }
    }

    private fun buildTextOption(
        questionInfo: LeadQuestion,
        selectedOptions: List<String>,
    ): EditText {
        val pad = 16.dpToPx()
        return EditText(mContext).apply {
            background = ContextCompat.getDrawable(mContext, R.drawable.bg_rounded_stroke_16)
            hint = questionInfo.text.orEmpty()
            setText(selectedOptions.firstOrNull().orEmpty())
            textSize = 14f
            setTypeface(fontRegular, Typeface.NORMAL)
            setTextColor(ContextCompat.getColor(mContext, R.color.heading_text_color))
            setPadding(pad, pad, pad, pad)
        }
    }

    private fun createOptionCheckBox(
        tagValue: String?,
        label: String,
        checked: Boolean,
        verticalPaddingPx: Int,
    ): CheckBox {
        val subheadingColor = ContextCompat.getColor(mContext, R.color.subheading_text_color)
        return CheckBox(mContext).apply {
            tag = tagValue
            text = label
            textSize = 14f
            isChecked = checked
            setTypeface(fontRegular, Typeface.NORMAL)
            buttonDrawable = ContextCompat.getDrawable(mContext, R.drawable.checkbox_color_selector)
//            buttonTintList = ColorStateList.valueOf(subheadingColor)
            setTextColor(subheadingColor)
            setPadding(10, verticalPaddingPx, 0, verticalPaddingPx)
        }
    }

    // --- Populate / Restore Existing Lead & OCR ---

    private fun showLeadDetailOnUI(leadDetail: EvaLeadData) {
        binding.btnSave.text = "Update Lead"
        binding.incToolbar.tvRecording.visibility = View.GONE
        restoreDynamicFields(leadDetail)
        restoreSelectedTag(leadDetail.tag)
        restoreLeadImages(leadDetail)
        restoreLeadAudio(leadDetail)
    }

    private fun restoreDynamicFields(leadDetail: EvaLeadData) {
        val savedFieldMap = leadDetail.fieldDetail.orEmpty()
        dynamicEditTexts.forEach { (key, editText) ->
            editText.setText(savedFieldMap[key].orEmpty())
        }
        binding.etNote.setText(leadDetail.notes?:"")
    }

    private fun restoreSelectedTag(tag: String?) {
        val idToSelect = dynamicTags.entries.firstOrNull {
            it.value.equals(tag, ignoreCase = true)
        }?.key
        if (idToSelect != null) binding.rgLeads.check(idToSelect)
    }

    private fun restoreLeadImages(leadDetail: EvaLeadData) {
        if (isMediaLoadedFromLead) return
        isMediaLoadedFromLead = true
        val leadFolder = FileUtils.getLeadFolder(mContext, leadDetail.leadLocalId)
        val resolvedImages = resolveSavedImagePaths(leadDetail, leadFolder)
        for (i in selectedSlots.indices) {
            selectedSlots[i] = resolvedImages.getOrNull(i)
        }
        mediaAdapter.setList(selectedSlots.toList())
    }

    private fun resolveSavedImagePaths(leadDetail: EvaLeadData, leadFolder: File): List<String> {
        if (!leadDetail.imageFileNames.isNullOrBlank()) {
            return leadDetail.imageFileNames!!
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { fileName ->
                    val inLeadFolder = File(leadFolder, fileName)
                    val inLegacyFolder = File(mContext.getExternalFolderPath("clicked_image"), fileName)
                    when {
                        inLeadFolder.exists() -> inLeadFolder.absolutePath
                        inLegacyFolder.exists() -> inLegacyFolder.absolutePath
                        else -> null
                    }
                }
        }
        return leadFolder.listFiles()
            ?.filter { it.isFile && FileUtils.isImageFile(it.name) }
            ?.sortedBy { it.name }
            ?.map { it.absolutePath }
            .orEmpty()
    }

    private fun restoreLeadAudio(leadDetail: EvaLeadData) {
        val leadFolder = FileUtils.getLeadFolder(mContext, leadDetail.leadLocalId)
        val audioName = leadDetail.audioFilePath?.takeIf { it.isNotBlank() }
            ?: leadFolder.listFiles()?.firstOrNull { it.isFile && FileUtils.isAudioFile(it.name) }?.name
        if (!audioName.isNullOrBlank()) {
            loadAudioPlayer(audioName, leadDetail.leadLocalId)
        }
    }

    private fun randerInfo(data: CapturedBusinessCardData) {
        if (data.businessCardInfo.isNotEmpty()) {
            applyBusinessCardInfo(data.businessCardInfo)
        } else if (data.qrCodes.isNotEmpty()) {
            findEditTextByType("textarea", "multiline")?.setText(data.qrCodes.joinToString(", "))
        }
        if (data.imagePath.isNotBlank()) {
            mediaAdapter.setList(selectedSlots.toList())
        }
    }

    private fun applyBusinessCardInfo(info: Map<String, String>) {
        // 1. Direct match by LeadFormField.key (used by JSON QR codes and Attendee Lookup)
        info.forEach { (key, value) ->
            if (value.isBlank()) return@forEach
            val targetEditText = dynamicEditTexts[key]
                ?: dynamicEditTexts.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value
            targetEditText?.setText(value)
        }

        // 2. Fallback mapping by field label/type for OCR & attendee alias keys
        val firstName = info["first_name"]?.trim()
        val lastName = info["last_name"]?.trim()
        if (!firstName.isNullOrEmpty()) {
            setTextIfEmpty(findEditTextByLabel("first"), firstName)
        }
        if (!lastName.isNullOrEmpty()) {
            setTextIfEmpty(findEditTextByLabel("last"), lastName)
        }
        if (firstName.isNullOrEmpty() && lastName.isNullOrEmpty()) {
            val nameParts = info["name"]?.trim()?.split("\\s+".toRegex()).orEmpty()
            if (nameParts.isNotEmpty()) {
                setTextIfEmpty(findEditTextByLabel("first"), nameParts[0])
                if (nameParts.size >= 2) {
                    setTextIfEmpty(findEditTextByLabel("last"), nameParts.drop(1).joinToString(" "))
                }
            }
        }
        val fullName = info["name"]?.trim()
        if (!fullName.isNullOrEmpty() && findEditTextByLabel("first") == null && findEditTextByLabel("last") == null) {
            setTextIfEmpty(findEditTextByLabel("name"), fullName)
        }

        info["email"]?.takeIf { it.isNotBlank() }?.let {
            setTextIfEmpty(findEditTextByType("email"), it)
        }
        val phone = info["phone"]?.takeIf { it.isNotBlank() }
            ?: info["phone_number"]?.takeIf { it.isNotBlank() }
        if (!phone.isNullOrEmpty()) {
            setTextIfEmpty(findEditTextByType("phone"), phone)
        }
        val company = info["company"]?.takeIf { it.isNotBlank() }
            ?: info["company_name"]?.takeIf { it.isNotBlank() }
        if (!company.isNullOrEmpty()) {
            setTextIfEmpty(findEditTextByLabel("company", "organization"), company)
        }
        val jobTitle = info["job_title"]?.takeIf { it.isNotBlank() }
            ?: info["designation"]?.takeIf { it.isNotBlank() }
        if (!jobTitle.isNullOrEmpty()) {
            setTextIfEmpty(findEditTextByLabel("job", "title", "designation"), jobTitle)
        }
        val notes = info["notes"]?.takeIf { it.isNotBlank() } ?: info["note"]?.takeIf { it.isNotBlank() }
        if (!notes.isNullOrEmpty() && binding.etNote.text.isNullOrBlank()) {
            binding.etNote.setText(notes)
        }
        info["tag"]?.takeIf { it.isNotBlank() }?.let { restoreSelectedTag(it) }
    }

    private fun setTextIfEmpty(editText: EditText?, value: String) {
        if (editText != null && editText.text.isNullOrBlank()) {
            editText.setText(value)
        }
    }

    private fun findEditTextByType(vararg types: String): EditText? {
        val key = currentLeadForm?.leadForm?.fields
            ?.firstOrNull { field -> types.any { t -> field.type.equals(t, ignoreCase = true) } }
            ?.key
        return key?.let { dynamicEditTexts[it] }
    }

    private fun findEditTextByLabel(vararg labelKeywords: String): EditText? {
        val key = currentLeadForm?.leadForm?.fields
            ?.firstOrNull { field ->
                val label = field.label.orEmpty()
                labelKeywords.any { keyword -> label.contains(keyword, ignoreCase = true) }
            }
            ?.key
        return key?.let { dynamicEditTexts[it] }
    }

    // --- Audio Playback & Recording ---

    private fun loadAudioPlayer(audioFile: String, leadLocalId: String) {
        val leadFolder = FileUtils.getLeadFolder(mContext, leadLocalId)
        val inLeadFolder = File(leadFolder, audioFile)
        val inRecordingFolder = File(mContext.getExternalFolderPath("recording"), audioFile)
        val file = when {
            inLeadFolder.exists() -> inLeadFolder
            inRecordingFolder.exists() -> inRecordingFolder
            else -> null
        }

        val player = file?.let { MediaPlayer.create(mContext, Uri.fromFile(it)) }
        if (player == null) {
            binding.incAudio.audioPlayerContainer.visibility = View.GONE
            return
        }

        mediaPlayer?.release()
        mediaPlayer = player
        binding.incAudio.audioPlayerContainer.visibility = View.VISIBLE
        binding.incAudio.seekBar.max = player.duration
        binding.incAudio.tvTime.text = "00:00 / ${player.duration.toLong().formatDuration()}"
        player.setOnCompletionListener {
            binding.incAudio.btnPlayPause.setImageResource(R.drawable.ic_play)
        }
    }

    private fun togglePlayPauseAudio() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            binding.incAudio.btnPlayPause.setImageResource(R.drawable.ic_play)
        } else {
            player.start()
            binding.incAudio.btnPlayPause.setImageResource(R.drawable.ic_pause)
            updateSeekBar()
        }
    }

    private fun toggleMute() {
        val volume = if (isMuted) 1f else 0f
        val iconRes = if (isMuted) R.drawable.ic_speaker else R.drawable.ic_speaker_off
        mediaPlayer?.setVolume(volume, volume)
        binding.incAudio.btnVolume.setImageResource(iconRes)
        isMuted = !isMuted
    }

    private fun updateSeekBar() {
        val player = mediaPlayer ?: return
        binding.incAudio.seekBar.progress = player.currentPosition
        binding.incAudio.tvTime.text =
            "${player.currentPosition.toLong().formatDuration()} / ${player.duration.toLong().formatDuration()}"
        if (player.isPlaying) {
            seekBarHandler.postDelayed({ updateSeekBar() }, 500)
        }
    }

    private fun checkAudioPermission() {
        if (hasPermission(audioPermission)) {
            showProgressOfAudio()
        } else {
            requestPermission(audioPermission, AUDIO_PERMISSION_REQUEST_CODE)
        }
    }

    override fun onPermissionResult(permission: Map<String, Boolean>, requestCode: Int) {
        if (permission[Manifest.permission.RECORD_AUDIO] == true) {
            showProgressOfAudio()
        }
    }

    private fun showProgressOfAudio() {
        recordService?.setOnProgressListener { progress, _ ->
            val hrs = progress / 3600
            val mins = (progress % 3600) / 60
            val secs = progress % 60
            binding.incToolbar.tvRecording.text = if (hrs > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }
        if (leadLocalId.isNullOrBlank()) {
            recordService?.startRecording()
            if (recordService?.isRecordingPaused() == true) {
                recordService?.resumeRecording()
            }
        }
    }

    // --- Validation & Saving ---

    private fun takeConfirmationFromUser() {
        val bundle = Bundle().apply {
            putString("heading", mContext.getString(R.string.book_appointment_heading))
            putString("sub_heading", mContext.getString(R.string.eva_schedule_appointment_msg))
            putString("primary_btn_text", mContext.getString(R.string.eva_book_appointment))
            putString("seconday_btn_text", mContext.getString(R.string.save_lead))
            putInt("icon_bgcolor", R.color.status_blue)
            putInt("ivIcon", R.drawable.ic_appointment)
        }
        EvaConfirmationDialog().apply {
            arguments = bundle
            isCancelable = false
            onConfirmationListener = { isPrimaryBtnClicked ->
                saveLeadData(isPrimaryBtnClicked)
                dismiss()
            }
        }.show(requireActivity().supportFragmentManager, "EvaConfirmationAudioDialog")
    }

    private fun saveLeadData(bookAppointment: Boolean) {
        val leadData = prepareLeadData()
        if (bookAppointment) {
            val bundle = Bundle().apply {
                putParcelable("lead_detail", leadData)
                putString("appointment_mode", "from_lead")
            }
            findNavController().navigate(R.id.action_evaAddManualLead_to_evaBookAppointmentFragment, bundle)
        } else {
            saveOrUpdateLeadData(leadData)
        }
    }

    private fun saveOrUpdateLeadData(leadData: EvaLeadData) {
        val audioFile = recordService?.stopRecording()
        if (audioFile != null) {
            val movedAudio = FileUtils.moveFileToLeadFolder(mContext, audioFile, leadData.leadLocalId)
            leadData.audioFilePath = movedAudio.name
            recordService?.saveRecordingIntoDb(movedAudio, "lead")
        } else {
            leadData.audioFilePath = leadDetail?.audioFilePath
        }
        if (leadDetail == null) {
            viewModel.saveLeadData(leadData)
        } else {
            leadData.id = leadDetail!!.id
            viewModel.updateLeadData(leadData)
        }
        findNavController().popBackStack()
    }

    private fun prepareLeadData(): EvaLeadData {
        val leadLocalId = resolveLeadLocalId()
        val currentFieldValues = collectFieldValues()
        val now = System.currentTimeMillis()
        val captureTime = leadDetail?.captureAt ?: formatUtcTimestamp(now)

        return EvaLeadData(
            leadId = leadDetail?.leadId,
            leadLocalId = leadLocalId,
            leadUniqueId = leadDetail?.leadUniqueId?.takeIf { it.isNotBlank() },
            firstName = resolveSummaryByLabel(currentFieldValues, "first", defaultValue = leadDetail?.firstName),
            lastName = resolveSummaryByLabel(currentFieldValues, "last", defaultValue = leadDetail?.lastName),
            email = resolveSummaryByType(currentFieldValues, "email", defaultValue = leadDetail?.email),
            phone = resolveSummaryByType(currentFieldValues, "phone", defaultValue = leadDetail?.phone),
            designation = resolveSummaryByLabel(currentFieldValues, "job", "title", "designation", defaultValue = leadDetail?.designation),
            companyName = resolveSummaryByLabel(currentFieldValues, "company", "organization", defaultValue = leadDetail?.companyName),
            notes = binding.etNote.text?.toString()?:"",
            tag = dynamicTags[binding.rgLeads.checkedRadioButtonId].orEmpty(),
            leadSource = leadDetail?.leadSource ?: leadMode,
            captureAt = captureTime,
            capturedBy = leadDetail?.capturedBy,
            createdAt = captureTime,
            updatedAt = formatUtcTimestamp(now),
            timestamp = leadDetail?.timestamp ?: now,
            imageFileNames = moveAndCollectImageNames(leadLocalId),
            fieldDetail = buildFieldDetailMap(currentFieldValues),
            quickNoteJson = collectSelectedQuickNotes().takeIf { it.isNotEmpty() },
            answerJson = collectSelectedAnswers().takeIf { it.isNotEmpty() },
            isSync = 0,
        )
    }

    private fun resolveLeadLocalId(): String {
        return leadDetail?.leadLocalId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
    }

    private fun moveAndCollectImageNames(leadLocalId: String): String? {
        val imageNames = selectedSlots.indices.mapNotNull { index ->
            val path = selectedSlots[index] ?: return@mapNotNull null
            val sourceFile = File(path)
            if (!sourceFile.exists()) return@mapNotNull null

            val movedImage = FileUtils.moveFileToLeadFolder(mContext, sourceFile, leadLocalId)
            selectedSlots[index] = movedImage.absolutePath
            movedImage.name
        }
        return imageNames.takeIf { it.isNotEmpty() }?.joinToString(",")
    }

    private fun collectFieldValues(): Map<String, String> {
        return dynamicEditTexts.mapValues { it.value.text?.toString()?.trim().orEmpty() }
    }

    private fun buildFieldDetailMap(currentFieldValues: Map<String, String>): Map<String, String>? {
        val merged = leadDetail?.fieldDetail.orEmpty().toMutableMap().apply {
            putAll(currentFieldValues)
        }
        return merged.takeIf { it.isNotEmpty() }
    }

    private fun resolveSummaryByType(
        values: Map<String, String>,
        type: String,
        defaultValue: String? = null,
    ): String {
        val matchingKey = currentLeadForm?.leadForm?.fields
            ?.firstOrNull { it.type.equals(type, ignoreCase = true) }
            ?.key
        return matchingKey?.let { values[it] } ?: defaultValue.orEmpty()
    }

    private fun resolveSummaryByLabel(
        values: Map<String, String>,
        vararg labelKeywords: String,
        defaultValue: String? = null,
    ): String {
        val matchingKey = currentLeadForm?.leadForm?.fields
            ?.firstOrNull { field ->
                val label = field.label.orEmpty()
                labelKeywords.any { keyword -> label.contains(keyword, ignoreCase = true) }
            }
            ?.key
        return matchingKey?.let { values[it] } ?: defaultValue.orEmpty()
    }

    private fun formatUtcTimestamp(timeMillis: Long): String {
        return timeMillis.convertIntoDate("yyyy-MM-dd'T'HH:mm:ssXXX", TimeZone.getTimeZone("UTC"))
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
                        selected.add(LeadQuickNote(id = checkBox.tag?.toString(), label = checkBox.text?.toString()))
                    }
                }
            }
        }
        return selected
    }

    private fun collectSelectedAnswers(): List<SavedQuestionAnswer> {
        val answers = mutableListOf<SavedQuestionAnswer>()
        for (i in 0 until binding.llcQuestionContainer.childCount) {
            val questionBlock = binding.llcQuestionContainer.getChildAt(i) as? LinearLayoutCompat ?: continue
            val questionInfo = questionBlock.tag as? LeadQuestion
            val questionText = questionInfo?.text ?: (questionBlock.getChildAt(0) as? TextView)?.text?.toString()
            val selectedOptions = extractQuestionAnswers(questionBlock)
            if (selectedOptions.isNotEmpty()) {
                answers.add(SavedQuestionAnswer(questionId = questionInfo?.id, question = questionText, answer = selectedOptions))
            }
        }
        return answers
    }

    private fun extractQuestionAnswers(questionBlock: LinearLayoutCompat): List<String> {
        val selected = mutableListOf<String>()
        for (j in 1 until questionBlock.childCount) {
            when (val container = questionBlock.getChildAt(j)) {
                is RadioGroup -> {
                    val rb = container.checkedRadioButtonId.takeIf { it != -1 }?.let { container.findViewById<RadioButton>(it) }
                    rb?.text?.toString()?.takeIf { it.isNotBlank() }?.let(selected::add)
                }
                is LinearLayoutCompat -> {
                    for (k in 0 until container.childCount) {
                        val cb = container.getChildAt(k) as? CheckBox
                        if (cb?.isChecked == true) cb.text?.toString()?.takeIf { it.isNotBlank() }?.let(selected::add)
                    }
                }
                is EditText -> container.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(selected::add)
            }
        }
        return selected
    }

    private fun findSavedAnswerOptions(
        questionInfo: LeadQuestion,
        savedAnswers: List<SavedQuestionAnswer>,
    ): List<String> {
        val matched = savedAnswers.firstOrNull { saved ->
            (!saved.questionId.isNullOrEmpty() && saved.questionId == questionInfo.id) ||
                (!saved.question.isNullOrEmpty() && saved.question.equals(questionInfo.text, ignoreCase = true))
        }
        return matched?.answer.orEmpty()
    }

    private fun validateFormFields(): Boolean {
        val leadForm = currentLeadForm?.leadForm
        leadForm?.fields?.forEach { field ->
            val value = dynamicEditTexts[field.key]?.text?.toString()?.trim()
            if (field.required == true && value.isNullOrEmpty()) {
                mContext.showToast("${field.label} is required", ToastType.ERROR)
                return false
            }
            if (field.type.equals("email", ignoreCase = true) && !value.isNullOrEmpty() && !emailRegex.matches(value)) {
                mContext.showToast("Email is invalid", ToastType.ERROR)
                return false
            }
        }

        if (!leadForm?.tags.isNullOrEmpty() && binding.rgLeads.checkedRadioButtonId <= 0) {
            mContext.showToast("Please select tag", ToastType.ERROR)
            return false
        }

        return validateRequiredQuestions()
    }

    private fun validateRequiredQuestions(): Boolean {
        for (i in 0 until binding.llcQuestionContainer.childCount) {
            val questionBlock = binding.llcQuestionContainer.getChildAt(i) as? LinearLayoutCompat ?: continue
            val question = questionBlock.tag as? LeadQuestion ?: continue
            if (question.required == true && extractQuestionAnswers(questionBlock).isEmpty()) {
                mContext.showToast("${question.text} is required", ToastType.ERROR)
                return false
            }
        }
        return true
    }

    private fun Int.dpToPx(): Int = (this * mContext.resources.displayMetrics.density).toInt()

    companion object {
        private const val AUDIO_PERMISSION_REQUEST_CODE = 10023
    }
}
