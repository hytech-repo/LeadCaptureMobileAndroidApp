package com.eva.lead.capture.ui.fragments.bookappointment

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.os.BundleCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.databinding.FragmentEvaBookAppointmentBinding
import com.eva.lead.capture.domain.model.LeadSummary
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.services.EvaRecordAudioService
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.ui.fragments.camera.CapturedBusinessCardData
import com.eva.lead.capture.utils.DeviceInfoUtil
import com.eva.lead.capture.utils.FileUtils
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.showToast
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class EvaBookAppointmentFragment :
    BaseFragment<FragmentEvaBookAppointmentBinding, EvaBookAppointmentViewModel>(
        EvaBookAppointmentViewModel::class.java
    ) {
    private lateinit var mContext: Context
    private lateinit var lastGeneratedDate: LocalDate
    private var isLoading = false
    private var leadDetail: EvaLeadData? = null
    private var selectedLeadSummary: LeadSummary? = null
    private var currentExhibitor: Exhibitor? = null
    private var reScheduleAppoinment: EvaLeadAppointment? = null
    private var recordService: EvaRecordAudioService? = null

    private var firstHour: Int = 10
    private var lastHour: Int = 20
    private var slotGap: Int = 60

    private var selectedDate: DateItem? = null
    private var selectedTimeSlot: String = ""
    private var selectedLeadUserName: String = ""
    private var appoinmentMode: String = ""

    private val appointmentDateListAdapter: AppointmentDateListAdapter by lazy {
        AppointmentDateListAdapter(mContext)
    }
    private val timeSlotAdapter: AppointmentTimeSlotAdapter by lazy {
        AppointmentTimeSlotAdapter(mContext)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "EvaRecordingDetailFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): FragmentEvaBookAppointmentBinding {
        return FragmentEvaBookAppointmentBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        lastGeneratedDate = LocalDate.now()
        this.initBundle()
        this.initView()
        this.initListener()
        this.loadCurrentExhibitor()
        this.loadLeadList()
        this.loadInitialDates()
    }

    private fun loadCurrentExhibitor() {
        val licenseCode = prefManager.get(AppConstants.LICENSE_CODE, "")
        if (licenseCode.isBlank()) return
        lifecycleScope.launch {
            currentExhibitor = viewModel.getExhibitorByLicenseCode(licenseCode).firstOrNull()
        }
    }

    override fun onStart() {
        super.onStart()
        val intent = Intent(mContext, EvaRecordAudioService::class.java)
//        mContext.startService(intent)
        mContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        if (recordService != null) {
            showProgressOfAudio()
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as EvaRecordAudioService.AudioBinder
            recordService = binder.getService()
            showProgressOfAudio()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            recordService = null
        }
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
            binding.incToolbar.tvRecording.visibility = View.VISIBLE
            binding.incToolbar.tvRecording.text = duration
        }
    }

    private fun loadLeadList() {
        lifecycleScope.launch {
            val leads = viewModel.getLeadSummaries().firstOrNull().orEmpty()
            if (leads.isNotEmpty()) {
                loadAdapterIntoLeadList(leads)
            }
        }
    }

    private fun loadAdapterIntoLeadList(leadList: List<LeadSummary>) {
        val leadsName = leadList.map { "${it.firstName.orEmpty()} ${it.lastName.orEmpty()}".trim() }
        val leadsNameWithCompany = leadList.map { "${it.firstName.orEmpty()} ${it.lastName.orEmpty()} (${it.companyName})".trim() }
        val leadAdapter = ArrayAdapter(
            mContext,
            R.layout.dropdown_text_item,
            leadsNameWithCompany.toMutableList()
        )
        binding.actvLeadDropDown.apply {
            setOnItemClickListener { _, _, position, _ ->
                selectedLeadUserName = leadsName[position]
                fetchAndBindLeadByLocalId(leadList[position].leadLocalId)
            }
            setAdapter(leadAdapter)
        }
    }

    private fun fetchAndBindLeadByLocalId(leadLocalId: String) {
        lifecycleScope.launch {
            val summary = viewModel.getLeadSummaryByLocalId(leadLocalId) ?: return@launch
            selectedLeadSummary = summary
            selectedLeadUserName = "${summary.firstName.orEmpty()} ${summary.lastName.orEmpty()}".trim()
            binding.etEmail.setText(summary.email.orEmpty())
            binding.etCompanyName.setText(summary.companyName.orEmpty())
        }
    }

    private fun initBundle() {
        if (arguments != null) {
            leadDetail = BundleCompat.getParcelable(arguments!!, "lead_detail", EvaLeadData::class.java)
            reScheduleAppoinment = BundleCompat.getParcelable(arguments!!, "appointment_detail", EvaLeadAppointment::class.java)
            appoinmentMode = arguments!!.getString("appointment_mode", "")
//            val argLeadLocalId = arguments!!.getString("lead_local_id").orEmpty()
//            if (leadDetail == null && argLeadLocalId.isNotBlank()) {
//                fetchAndBindLeadByLocalId(argLeadLocalId)
//            }
        }
    }


    private fun initView() {
        binding.actvLeadDropDown.setDropDownBackgroundResource(R.color.white)
        this.updateLeadsViewVisibility()
        this.initToolbar()
        this.showDateRecyclerView()
        this.showTimeSlotList()
    }

    private fun updateLeadsViewVisibility() {
        binding.llcLeadDropDown.visibility = if (leadDetail == null) View.VISIBLE else View.GONE
//        binding.llcCompany.visibility = if (leadDetail == null) View.VISIBLE else View.GONE
        if (leadDetail != null) {
            binding.etEmail.setText(leadDetail?.email?:"")
            binding.etCompanyName.setText(leadDetail?.companyName?: "")
        }

        if (reScheduleAppoinment != null) {
            binding.actvLeadDropDown.setText(reScheduleAppoinment?.userName)
            binding.etEmail.setText(reScheduleAppoinment?.userEmail)
            binding.etLocation.setText(reScheduleAppoinment?.location?: "")
            binding.etMeetingLink.setText(reScheduleAppoinment?.meetingLink?: "")
            binding.etCompanyName.setText(reScheduleAppoinment?.companyName?: "")
            binding.etSubject.setText(reScheduleAppoinment?.subject?: "")
            restoreMeetingPlatform(reScheduleAppoinment?.meetingResource)
            val isVirtual = reScheduleAppoinment?.appointmentMode == "virtual"
            binding.rbVirtual.isChecked = isVirtual
            binding.rbInPerson.isChecked = !isVirtual
            updateModeVisibility(!isVirtual)
        } else {
            updateModeVisibility(binding.rbInPerson.isChecked)
        }
    }

    private fun initToolbar() {
        binding.incToolbar.apply {
            tvTitle.text = "Book Appointment"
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

    override fun onResume() {
        super.onResume()
        (requireActivity() as EventHostActivity).showHideBottomNavBar(false)
    }

    private fun showDateRecyclerView() {
        appointmentDateListAdapter.onDateSelected = { selectedDate ->
            showTimeSlots(selectedDate)
        }
        binding.rvDatesList.apply {
            layoutManager = LinearLayoutManager(mContext, LinearLayoutManager.HORIZONTAL, false)
            adapter = appointmentDateListAdapter

            // Add the scroll listener for dynamic loading
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    super.onScrolled(recyclerView, dx, dy)

//                    val layoutManager = recyclerView.layoutManager as LinearLayoutManager
//                    val visibleItemCount = layoutManager.childCount
//                    val totalItemCount = layoutManager.itemCount
//                    val firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition()
//
//                    // Logic to detect when the user is near the end of the list
//                    val threshold = 5 // Load when 5 items remain
//                    if (!isLoading && (visibleItemCount + firstVisibleItemPosition) >= (totalItemCount - threshold) && firstVisibleItemPosition >= 0) {
//                        loadMoreDates()
//                    }
                }
            })
        }
    }

    private fun showTimeSlotList() {
        timeSlotAdapter.onTimeSelected = { timeSlot ->
            this.selectedTimeSlot = timeSlot
        }
        binding.rvTimeSlots.apply {
            layoutManager = GridLayoutManager(mContext, 3)
            adapter = timeSlotAdapter
        }
    }

    private fun loadInitialDates() {
        // Load the first chunk (e.g., 30 days)
        val initialList = generateNextDays(lastGeneratedDate, 15, true)
        appointmentDateListAdapter.setDateList(initialList)

        // Update the last generated date for the next chunk
        lastGeneratedDate = initialList.lastOrNull()?.let {
            LocalDate.parse(it.fullDate)
        } ?: LocalDate.now()

        val firstDate = initialList.firstOrNull()
        firstDate?.let {
            showTimeSlots(it)
        }
    }

    private fun generateTimeSlotsForDate(selectedDate: DateItem): List<String> {
        val slots = mutableListOf<String>()
        val now = java.time.LocalTime.now()
        val isToday = selectedDate.fullDate == LocalDate.now().toString()

        var hour = firstHour
        while (hour <= lastHour) {
            var minute = 0
            while (minute < 60) {
                val slotTime = java.time.LocalTime.of(hour, minute)
                // Skip past slots if today
                if (!isToday || slotTime.isAfter(now)) {
                    slots.add(formatTime(slotTime))
                }
                minute += slotGap
            }
            hour += 1
        }
        return slots
    }

    private fun formatTime(time: java.time.LocalTime): String {
        val formatter = DateTimeFormatter.ofPattern("hh:mm a")
        return time.format(formatter)
    }

    private fun initListener() {
        binding.rgMode.setOnCheckedChangeListener { _, checkBtnId ->
            updateModeVisibility(checkBtnId == R.id.rbInPerson)
        }
        binding.rgMeetingPlatform.setOnCheckedChangeListener { _, _ ->
            updateMeetingPlatformUI()
        }
        binding.tvPasteMeetingLink.setOnClickListener {
            pasteMeetingLinkFromClipboard()
        }
        binding.tvCreateMeetingLink.setOnClickListener {
            openMeetingCreationUrl()
        }
        binding.incToolbar.ivBack.setOnClickListener {
            findNavController().popBackStack()
        }
        binding.btnSave.setOnClickListener {
            if (validateUserInputs()) {
                saveAppointmentIntoDb()
            }
        }
    }

    private fun updateModeVisibility(isInPerson: Boolean) {
        binding.llcLocation.visibility = if (isInPerson) View.VISIBLE else View.GONE
        binding.llcVirtualMeeting.visibility = if (isInPerson) View.GONE else View.VISIBLE
        if (!isInPerson) {
            updateMeetingPlatformUI()
        }
    }

    private fun selectedMeetingPlatformOption(): MeetingPlatformOption {
        return when (binding.rgMeetingPlatform.checkedRadioButtonId) {
            R.id.rbGoogleMeet -> MeetingPlatformOption.GOOGLE_MEET
            R.id.rbTeams -> MeetingPlatformOption.TEAMS
            R.id.rbOther -> MeetingPlatformOption.OTHER
            else -> MeetingPlatformOption.ZOOM
        }
    }

    private fun updateMeetingPlatformUI() {
        val option = selectedMeetingPlatformOption()
        binding.etMeetingLink.hint = option.hint
        if (option.createActionLabel != null) {
            binding.tvCreateMeetingLink.visibility = View.VISIBLE
            binding.tvCreateMeetingLink.text = option.createActionLabel
        } else {
            binding.tvCreateMeetingLink.visibility = View.GONE
        }
    }

    private fun restoreMeetingPlatform(resource: String?) {
        val radioId = when (resource?.trim()?.lowercase()) {
            "google meet", "google_meet" -> R.id.rbGoogleMeet
            "teams" -> R.id.rbTeams
            "other" -> R.id.rbOther
            else -> R.id.rbZoom
        }
        binding.rgMeetingPlatform.check(radioId)
    }

    private fun pasteMeetingLinkFromClipboard() {
        val clipboard = mContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val pastedText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
        if (!pastedText.isNullOrEmpty()) {
            binding.etMeetingLink.setText(pastedText)
            binding.etMeetingLink.setSelection(pastedText.length)
        } else {
            mContext.showToast(R.string.eva_nothing_to_paste_msg, ToastType.INFO)
        }
    }

    private fun openMeetingCreationUrl() {
        mContext.showToast(R.string.eva_copy_create_meeting_msg, ToastType.INFO)
        val url = selectedMeetingPlatformOption().createUrl ?: return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            mContext.showToast("No browser app found", ToastType.ERROR)
        }
    }

    private fun saveAppointmentIntoDb() {
        val appointment = buildAppointmentEntity()
        val leadToSave = prepareLeadIfFromLeadFlow()

        viewModel.saveLeadAndAppointment(leadToSave, appointment) {
            mContext.showToast(R.string.eva_appointment_success, ToastType.SUCCESS)
            findNavController().popBackStack()
        }
    }

    private fun buildAppointmentEntity(): EvaLeadAppointment {
        val isInPerson = binding.rbInPerson.isChecked
        val duration = reScheduleAppoinment?.durationMinutes ?: slotGap
        val startTimestamp = parseSelectedStartTimestamp()
        val leadName = resolveLeadFullName()
        val subjectText = binding.etSubject.text?.toString()?.trim().orEmpty()

        return EvaLeadAppointment(
            appointmentLocalId = reScheduleAppoinment?.appointmentLocalId?.takeIf { it.isNotBlank() }
                ?: UUID.randomUUID().toString(),
            serverId = reScheduleAppoinment?.serverId,
            appointmentId = reScheduleAppoinment?.appointmentId,
            leadId = resolveAppointmentLeadId(),
            userName = leadName,
            userEmail = binding.etEmail.text?.toString()?.trim().orEmpty(),
            companyName = resolveCompanyName(),
            appointmentDate = selectedDate?.fullDate,
            appointmentTime = formatSlotTo24Hour(selectedTimeSlot),
            title = if (leadName.isNotBlank()) "Meeting with $leadName" else subjectText.ifBlank { "Appointment" },
            subject = subjectText,
            appointmentMode = if (isInPerson) "in_person" else "virtual",
            timestamp = startTimestamp,
            endAt = formatEndAtUtc(startTimestamp, duration),
            durationMinutes = duration,
            timezone = TimeZone.getDefault().id,
            location = if (isInPerson) binding.etLocation.text?.toString()?.trim() else null,
            meetingResource = if (isInPerson) null else selectedMeetingPlatformOption().label,
            meetingLink = if (isInPerson) null else binding.etMeetingLink.text?.toString()?.trim()?.takeIf { it.isNotEmpty() },
            bookedByStaffId = currentExhibitor?.userUniqueId,
            bookedByName = resolveExhibitorFullName(),
            bookedByDeviceName = DeviceInfoUtil.getDeviceName(),
            assignedToStaffId = currentExhibitor?.userUniqueId,
            assignedToName = resolveExhibitorFullName(),
            isSync = 0,
        )
    }

    private fun resolveAppointmentLeadId(): String? {
        return leadDetail?.leadUniqueId?.takeIf { it.isNotBlank() }
            ?: selectedLeadSummary?.leadUniqueId?.takeIf { it.isNotBlank() }
            ?: leadDetail?.leadLocalId?.takeIf { it.isNotBlank() }
            ?: selectedLeadSummary?.leadLocalId?.takeIf { it.isNotBlank() }
            ?: reScheduleAppoinment?.leadId?.takeIf { it.isNotBlank() }
    }

    private fun resolveLeadFullName(): String {
        val fromLead = leadDetail?.let { "${it.firstName.orEmpty()} ${it.lastName.orEmpty()}".trim() }
            ?: selectedLeadSummary?.let { "${it.firstName.orEmpty()} ${it.lastName.orEmpty()}".trim() }
        return fromLead?.takeIf { it.isNotBlank() }
            ?: selectedLeadUserName.takeIf { it.isNotBlank() }
            ?: reScheduleAppoinment?.userName.orEmpty()
    }

    private fun resolveCompanyName(): String {
        return leadDetail?.companyName?.takeIf { it.isNotBlank() }
            ?: selectedLeadSummary?.companyName?.takeIf { it.isNotBlank() }
            ?: binding.etCompanyName.text?.toString()?.trim().orEmpty()
    }

    private fun resolveExhibitorFullName(): String? {
        return currentExhibitor?.let {
            "${it.userFirstName.orEmpty()} ${it.userLastName.orEmpty()}".trim().ifBlank { null }
        }
    }

    private fun parseSelectedStartTimestamp(): Long {
        val fullDateTimeString = "${selectedDate?.fullDate} $selectedTimeSlot"
        val formatter = SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }
        return runCatching { formatter.parse(fullDateTimeString)?.time }
            .getOrNull() ?: System.currentTimeMillis()
    }

    private fun formatSlotTo24Hour(slot: String): String {
        return runCatching {
            val input = SimpleDateFormat("hh:mm a", Locale.US)
            val output = SimpleDateFormat("HH:mm", Locale.US)
            val parsed = input.parse(slot.trim()) ?: return slot
            output.format(parsed)
        }.getOrDefault(slot)
    }

    private fun formatEndAtUtc(startTimestamp: Long, durationMinutes: Int): String {
        val endMillis = startTimestamp + durationMinutes * 60_000L
        val utcFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return utcFormat.format(Date(endMillis))
    }

    private fun prepareLeadIfFromLeadFlow(): EvaLeadData? {
        if (appoinmentMode != "from_lead") return null
        val audioFile = recordService?.stopRecording()
        return leadDetail?.also { lead ->
            if (audioFile != null) {
                val movedAudio = FileUtils.moveFileToLeadFolder(mContext, audioFile, lead.leadLocalId)
                lead.audioFilePath = movedAudio.name
                recordService?.saveRecordingIntoDb(movedAudio, "lead")
            }
        }
    }

    private fun validateUserInputs(): Boolean {
        val userEmail = binding.etEmail.text
        if (userEmail.isNullOrBlank()) {
            mContext.showToast("Opps! Email is empty", ToastType.ERROR)
            return false
        }
        if (binding.rbInPerson.isChecked && binding.etLocation.text.isNullOrBlank()) {
            mContext.showToast("Please enter location", ToastType.ERROR)
            return false
        }
        if (binding.rbVirtual.isChecked && binding.etMeetingLink.text.isNullOrBlank()) {
            mContext.showToast("Please enter meeting link", ToastType.ERROR)
            return false
        }
        if (selectedTimeSlot.isEmpty()) {
            mContext.showToast("Opps! you forgot appointment time", ToastType.ERROR)
            return false
        }

        return true
    }

    private fun loadMoreDates() {
        if (isLoading) return
        isLoading = true

        // 💡 FIX: Access the current list using the new public getter
        val combinedList = appointmentDateListAdapter.currentList.toMutableList()

        // Generate the next chunk of dates (e.g., 15 more days)
        // We start one day after the last date we loaded
        val newDates = generateNextDays(lastGeneratedDate.plusDays(1), 15, false)

        // Add the new dates
        combinedList.addAll(newDates)

        // Re-set the full list in the adapter
        appointmentDateListAdapter.setDateList(combinedList)

        // Update the starting point for the next load
        lastGeneratedDate = newDates.lastOrNull()?.let {
            LocalDate.parse(it.fullDate)
        } ?: lastGeneratedDate.plusDays(15)

        Log.d(
            "Scrolling",
            "Loaded ${newDates.size} new dates. Total: ${appointmentDateListAdapter.itemCount}"
        )

        isLoading = false
    }

    private fun generateNextDays(
        startDate: LocalDate,
        count: Int,
        selectFirst: Boolean
    ): List<DateItem> {
        val dates = mutableListOf<DateItem>()
        var currentDate = startDate

        val numberFormatter = DateTimeFormatter.ofPattern("d")
        val dayNameFormatter = DateTimeFormatter.ofPattern("EEE")
        val fullDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

        for (i in 0 until count) {
            val dateItem = DateItem(
                dayNumber = currentDate.format(numberFormatter),
                dayName = currentDate.format(dayNameFormatter),
                fullDate = currentDate.format(fullDateFormatter),
                isSelected = (selectFirst && i == 0)
            )
            dates.add(dateItem)
            currentDate = currentDate.plusDays(1)
        }
        return dates
    }

    private fun showTimeSlots(selectedDate: DateItem) {
        this.selectedDate = selectedDate
        val slots = generateTimeSlotsForDate(selectedDate)
        timeSlotAdapter.setSlotList(slots)
        binding.rvTimeSlots.visibility = if (slots.isNotEmpty()) View.VISIBLE else View.GONE
        binding.tvNoSlots.visibility = if (slots.isNotEmpty()) View.GONE else View.VISIBLE
    }

    private enum class MeetingPlatformOption(
        val label: String,
        val hint: String,
        val createActionLabel: String?,
        val createUrl: String?,
    ) {
        ZOOM(
            label = "Zoom",
            hint = "https://zoom.us/j/123456789",
            createActionLabel = "Create a Zoom meeting ↗",
            createUrl = "https://zoom.us/meeting/schedule",
        ),
        GOOGLE_MEET(
            label = "Google Meet",
            hint = "https://meet.google.com/xxx-xxxx-xxx",
            createActionLabel = "Create a Google Meet ↗",
            createUrl = "https://meet.google.com/new",
        ),
        TEAMS(
            label = "Teams",
            hint = "https://teams.microsoft.com/l/meetup-join/...",
            createActionLabel = "Create a Teams meeting ↗",
            createUrl = "https://teams.microsoft.com/",
        ),
        OTHER(
            label = "Other",
            hint = "Enter meeting link",
            createActionLabel = null,
            createUrl = null,
        ),
    }

    companion object {
        fun newInstance() = EvaBookAppointmentFragment()
    }

}