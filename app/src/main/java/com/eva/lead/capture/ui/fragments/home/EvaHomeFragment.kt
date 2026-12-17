package com.eva.lead.capture.ui.fragments.home

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.databinding.FragmentEvaHomeBinding
import com.eva.lead.capture.domain.model.CredS3Response
import com.eva.lead.capture.domain.model.LeadDayCount
import com.eva.lead.capture.domain.model.LeadTagCount
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.worker.EvaLeadAppointmentSyncWorker
import com.eva.lead.capture.domain.worker.EvaLeadMediaDownloadWorker
import com.eva.lead.capture.domain.worker.EvaLeadSyncWorker
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.utils.RoundedBarChartRenderer
import com.eva.lead.capture.utils.S3Manager
import com.eva.lead.capture.utils.getExternalFolderPath
import com.eva.lead.capture.utils.hasInternet
import com.eva.lead.capture.utils.loadImageFromFile
import com.eva.lead.capture.utils.observe
import com.eva.lead.capture.utils.toColor
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

class EvaHomeFragment :
    BaseFragment<FragmentEvaHomeBinding, EvaHomeViewModel>(EvaHomeViewModel::class.java) {
    private lateinit var mContext: Context
    private var licenseCode: String? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "EvaHomeFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): FragmentEvaHomeBinding {
        return FragmentEvaHomeBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.initRepo()
        this.initView()
        this.initListener()
        this.initObserver()
        this.fetchDataFromServer()
    }

    private fun initRepo() {
        val token = prefManager.get(AppConstants.USER_TOKEN, "")
        val authRepository = AuthRepositoryImpl(RetrofitClient.apiService)
        RetrofitClient.setAuthTokenProvider { token }
        viewModel.initRepo(authRepository)
    }

    private fun initView() {
        binding.incToolbar.tvTitle.text = "Home"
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
        binding.cvTotalLead.setOnClickListener {
//            if (!leadList.isNullOrEmpty()) {
            findNavController().navigate(R.id.action_homeFragment_to_evaLeadListFragment)
//            }
        }
        binding.incToolbar.profileImageCard.setOnClickListener {
            findNavController().navigate(R.id.action_homeFragment_to_evaUserProfileFragment)
        }
    }

    private fun initObserver() {
        viewModel.apply {
            observe(session) { startWorker() }
            observe(s3Cred) { decodeResponse(it) }
            observe(failure) {
                if (it.serviceName == "session") {
                    clearDataAndMoveToLoginScreen()
                }
            }
        }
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
                    viewModel.getLeadCount().collect { count ->
                        showLeadInfoDetailOnUi(count)
                    }
                }
                launch {
                    viewModel.getLeadDailyCounts().collect { dailyCounts ->
                        if (dailyCounts.isNotEmpty()) {
                            showLineChart(dailyCounts)
                        }
                    }
                }
                launch {
                    viewModel.getLeadTagCounts().collect { tagCounts ->
                        if (tagCounts.isNotEmpty()) {
                            showBarChart(tagCounts)
                        }
                    }
                }
            }
        }
    }

    private fun showExhibitorDetail(exhibitor: Exhibitor) {
        binding.tvBoothName.text = exhibitor.boothName
        binding.tvBoothNumber.text = "Booth No: ${exhibitor.boothNumber}"
        binding.incToolbar.tvEventName.text = exhibitor.eventName
        binding.incToolbar.tvEventLocation.text = exhibitor.exhibitorTitle

        val boothLogo = exhibitor.boothLogo
        if (!boothLogo.isNullOrEmpty()) {
            val boothLogoFileName = boothLogo.substring(boothLogo.lastIndexOf("/"))
            val folder = mContext.getExternalFolderPath("images")
            val boothLogoFile = File(folder, boothLogoFileName)
            if (boothLogoFile.exists()) {
                binding.ivBoothLogo.loadImageFromFile(boothLogoFile, R.drawable.ic_logo_orange)
            }
        }

        val boothBanner = exhibitor.boothBanner
        if (!boothBanner.isNullOrEmpty()) {
            val boothBannerFileName = boothBanner.substring(boothBanner.lastIndexOf("/"))
            val folder = mContext.getExternalFolderPath("images")
            val boothBannerFile = File(folder, boothBannerFileName)
            if (boothBannerFile.exists()) {
                binding.ivBoothBanner.loadImageFromFile(boothBannerFile, R.drawable.img_event)
            }
        }

        viewModel.fetchS3Credentials()
    }

    private fun decodeResponse(response: CredS3Response?) {
        response ?: return
        val token = prefManager.get(AppConstants.USER_TOKEN, "")
        S3Manager.getInstance(mContext.applicationContext).configureFromResponse(response, token)
    }

    private fun startWorker() {
        val leadSyncWorker = OneTimeWorkRequestBuilder<EvaLeadSyncWorker>()
            .build()
        val leadAppointmentWorker = OneTimeWorkRequestBuilder<EvaLeadAppointmentSyncWorker>()
            .build()
        val leadMediaDownloadWorker = OneTimeWorkRequestBuilder<EvaLeadMediaDownloadWorker>()
            .build()

        val workManager = WorkManager.getInstance(mContext)
        workManager.beginUniqueWork("lead_sync", ExistingWorkPolicy.REPLACE, leadSyncWorker)
            .then(leadAppointmentWorker)
            .then(leadMediaDownloadWorker)
            .enqueue()
    }

    private fun fetchDataFromServer() {
        if (mContext.hasInternet()) {
            viewModel.checkActiveSession()
            viewModel.fetchLeadForm()
        }
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as EventHostActivity).showHideBottomNavBar(true)
    }

    private fun showLineChart(dailyCounts: List<LeadDayCount>) {
        binding.cvTotolLeadGraph.visibility = View.VISIBLE

        val dayLabels = dailyCounts.map { formatChartDayLabel(it.day) }
        val entries = dailyCounts.mapIndexed { index, dayCount ->
            Entry(index.toFloat(), dayCount.count.toFloat())
        }

        val dataSet = LineDataSet(entries, "Leads by Day").apply {
            color = R.color.color_bluish_purple.toColor(mContext)
            setCircleColor(R.color.color_bluish_purple.toColor(mContext))
            circleRadius = 3f
            lineWidth = 2f
            valueTextSize = 10f
            mode = LineDataSet.Mode.CUBIC_BEZIER
            setDrawFilled(true)
            fillColor = R.color.color_purple_light.toColor(mContext)
            fillAlpha = 50
        }

        binding.lineChart.apply {
            data = LineData(dataSet)
            description.text = "Leads by Day"
            axisRight.isEnabled = false
            axisLeft.axisMinimum = 0f
            axisLeft.granularity = 1f
            axisLeft.isGranularityEnabled = true
            axisLeft.setDrawGridLines(false)
            xAxis.setDrawGridLines(false)
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.granularity = 1f
            xAxis.isGranularityEnabled = true
            xAxis.valueFormatter = IndexAxisValueFormatter(dayLabels)
            axisRight.setDrawGridLines(false)
            legend.isEnabled = true
            invalidate()
        }
    }

    private fun formatChartDayLabel(rawDay: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val formatter = SimpleDateFormat("dd MMM", Locale.getDefault())
            val date = parser.parse(rawDay)
            if (date != null) formatter.format(date) else rawDay
        } catch (_: Exception) {
            rawDay
        }
    }

    private fun showBarChart(tagCounts: List<LeadTagCount>) {
        binding.cvTotalLeadBarChart.visibility = View.VISIBLE
        val countMap = tagCounts.associate { (it.tag ?: "unknown") to it.count }
        val tags = arrayOf("hot", "medium", "cold")
        val barEntries = tags.mapIndexed { index, tag ->
            BarEntry(index.toFloat(), (countMap[tag] ?: 0).toFloat())
        }

        val barDataSet = BarDataSet(barEntries, "Leads by Tag").apply {
            colors = listOf(
                R.color.toast_error_bg.toColor(mContext),
                R.color.status_yellow.toColor(mContext),
                R.color.status_blue.toColor(mContext),
                R.color.color_pinkish_red.toColor(mContext)
            )
        }

        val barData = BarData(barDataSet).apply {
            barWidth = 0.7f
        }
        binding.barChart.apply {
            renderer = RoundedBarChartRenderer(this, animator, viewPortHandler)
            data = barData
            description.text = ""
            xAxis.valueFormatter = IndexAxisValueFormatter(tags)
            xAxis.setDrawGridLines(false)
            xAxis.granularity = 1f
            axisLeft.setDrawGridLines(false)
            axisRight.setDrawGridLines(false)
            setVisibleXRangeMaximum(10f)
            isScaleXEnabled = false
            axisRight.isEnabled = false
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            invalidate()
        }
    }

    private fun showLeadInfoDetailOnUi(leadCount: Int) {
        val colorRes =
            if (leadCount > 0) R.color.color_lime_green else R.color.status_yellow
        val color = ContextCompat.getColor(mContext, colorRes)
        val bgColor = ColorUtils.setAlphaComponent(color, 15)
        binding.ivGroupIcon.imageTintList = ColorStateList.valueOf(color)
        binding.ivGroupIcon.backgroundTintList = ColorStateList.valueOf(bgColor)
        binding.tvLeadCount.setTextColor(color)
        binding.tvLineLeadCount.text = "$leadCount"
        binding.tvBarLeadCount.text = "$leadCount"
        if (leadCount > 0) {
            binding.tvLeadCount.text = "$leadCount"
            binding.tvNoLead.text = mContext.getString(R.string.doing_good_msg)
        } else {
            binding.tvLeadCount.text = "0"
            binding.tvNoLead.text = mContext.getString(R.string.no_lead_yet)
            binding.cvTotolLeadGraph.visibility = View.GONE
            binding.cvTotalLeadBarChart.visibility = View.GONE
        }
    }
}