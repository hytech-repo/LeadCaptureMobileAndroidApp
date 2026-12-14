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
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.worker.EvaLeadSyncWorker
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.utils.RoundedBarChartRenderer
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
import com.github.mikephil.charting.formatter.ValueFormatter
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class EvaHomeFragment :
    BaseFragment<FragmentEvaHomeBinding, EvaHomeViewModel>(EvaHomeViewModel::class.java) {
    private lateinit var mContext: Context
    private var leadList: List<EvaLeadData>? = mutableListOf()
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
        RetrofitClient.setAuthTokenProvider { token }
        val authRepository = AuthRepositoryImpl(RetrofitClient.apiService)
        viewModel.initRepo(authRepository)
    }

    private fun initView() {
        binding.incToolbar.tvTitle.text = "Home"
        licenseCode = prefManager.get(AppConstants.LICENSE_CODE, "")
    }

    private fun initListener() {
        binding.cvTotalLead.setOnClickListener {
//            if (!leadList.isNullOrEmpty()) {
            findNavController().navigate(R.id.action_homeFragment_to_evaLeadListFragment)
//            }
        }
        binding.incToolbar.ivUserImage.setOnClickListener {
            findNavController().navigate(R.id.action_homeFragment_to_evaUserProfileFragment)
        }
    }

    private fun initObserver() {
        viewModel.apply {
            observe(session) { startWorker() }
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
                    viewModel.getLeadList().collect {
                        leadList = it
                        if (!it.isNullOrEmpty()) {
                            showLeadInfoDetailOnUi(it)
                            showChartInfo()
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
                binding.ivBoothLogo.loadImageFromFile(boothLogoFile)
            }
        }

        val boothBanner = exhibitor.boothBanner
        if (!boothBanner.isNullOrEmpty()) {
            val boothBannerFileName = boothBanner.substring(boothBanner.lastIndexOf("/"))
            val folder = mContext.getExternalFolderPath("images")
            val boothBannerFile = File(folder, boothBannerFileName)
            if (boothBannerFile.exists()) {
                binding.ivBoothBanner.loadImageFromFile(boothBannerFile)
            }
        }
    }

    private fun startWorker() {
        val leadSyncWorker = OneTimeWorkRequestBuilder<EvaLeadSyncWorker>()
            .build()

        val workManager = WorkManager.getInstance(mContext)
        workManager.beginUniqueWork("lead_sync", ExistingWorkPolicy.REPLACE, leadSyncWorker)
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

    private fun showChartInfo() {
        if (!leadList.isNullOrEmpty()) {
            this.showLineChart(leadList!!)
            this.showBarChart(leadList!!)
        }
    }

    private fun showLineChart(leadList: List<EvaLeadData>) {
        val sortedLeads = leadList.filter { it.timestamp != null }.sortedBy { it.timestamp }
        binding.tvLineLeadCount.text = "${leadList.size}"

        if (leadList.isNotEmpty()) {
            binding.cvTotolLeadGraph.visibility = View.VISIBLE
        }

//        val hourFormatter = SimpleDateFormat("yyyy-MM-dd HH:00", Locale.getDefault())
        val hourLabelFormatter = SimpleDateFormat("HH:00", Locale.getDefault())

        val calendar = Calendar.getInstance()
        val groupedByHour = sortedLeads.groupBy { lead ->
            calendar.timeInMillis = lead.timestamp!!
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            calendar.timeInMillis
        }

        val entries = groupedByHour.entries.map { (hourTimestamp, leadsAtHour) ->
            Entry(hourTimestamp.toFloat(), leadsAtHour.size.toFloat())
        }.sortedBy { it.x }

        val dataSet = LineDataSet(entries, "Leads by Hour").apply {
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

        val lineData = LineData(dataSet)
        binding.lineChart.apply {
            data = lineData
            description.text = "Time in hour"
            axisRight.isEnabled = false
            axisLeft.axisMinimum = 0f
            axisLeft.setDrawGridLines(false)
            xAxis.setDrawGridLines(false)
            xAxis.position = XAxis.XAxisPosition.BOTTOM
//            xAxis.labelRotationAngle = -45f
            xAxis.granularity = 60 * 60 * 1000f
            axisRight.setDrawGridLines(false)
            legend.isEnabled = true

            xAxis.valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String {
                    return hourLabelFormatter.format(Date(value.toLong()))
                }
            }
            invalidate()
        }
    }

    private fun showBarChart(leadList: List<EvaLeadData>) {
        val tagCounts = leadList.groupingBy { it.tag ?: "Unknown" }.eachCount()
        val barEntries = ArrayList<BarEntry>()
        val tags = arrayOf("hot", "medium", "cold", "appointment")
        binding.tvBarLeadCount.text = "${leadList.size}"
        if (leadList.isNotEmpty()) {
            binding.cvTotalLeadBarChart.visibility = View.VISIBLE
        }

        tags.forEachIndexed { index, tag ->
            val count = tagCounts[tag]?.toFloat() ?: 0f
            barEntries.add(BarEntry(index.toFloat(), count))
        }

        val barDataSet = BarDataSet(barEntries, "Leads by Tag")
        barDataSet.colors = listOf(
            R.color.toast_error_bg.toColor(mContext),   // hot
            R.color.status_yellow.toColor(mContext),  // warm
            R.color.status_blue.toColor(mContext),  // cold
            R.color.color_pinkish_red.toColor(mContext)  // appointment
        )

        val barData = BarData(barDataSet)
        barData.barWidth = 0.7f
        binding.barChart.apply {
            renderer = RoundedBarChartRenderer(this, animator, viewPortHandler)
            data = barData
            description.text = ""
            xAxis.valueFormatter =
                IndexAxisValueFormatter(tags)
            xAxis.setDrawGridLines(false)
            xAxis.granularity = 1f
            axisLeft.setDrawGridLines(false)
            axisRight.setDrawGridLines(false)
            setVisibleXRangeMaximum(10f)
            isScaleXEnabled = false
            axisRight.isEnabled = false
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            invalidate() // refresh
        }
    }

    private fun showLeadInfoDetailOnUi(leadInfo: List<EvaLeadData>) {
        val colorRes =
            if (leadInfo.isNotEmpty()) R.color.color_lime_green else R.color.status_yellow
        val color = ContextCompat.getColor(mContext, colorRes)
        val bgColor = ColorUtils.setAlphaComponent(color, 15)
        binding.ivGroupIcon.imageTintList = ColorStateList.valueOf(color)
        binding.ivGroupIcon.backgroundTintList = ColorStateList.valueOf(bgColor)
        binding.tvLeadCount.setTextColor(color)
        if (leadInfo.isNotEmpty()) {
            binding.tvLeadCount.text = "${leadInfo.size}"
            binding.tvNoLead.text = mContext.getString(R.string.doing_good_msg)
        } else {
            binding.tvNoLead.text = mContext.getString(R.string.no_lead_yet)
        }
    }
}