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
import com.eva.lead.capture.domain.model.S3ConfigModel
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.worker.EvaLeadAppointmentSyncWorker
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
import com.github.mikephil.charting.formatter.ValueFormatter
import com.google.gson.Gson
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
    private var s3ConfigModel: S3ConfigModel? = null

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

        viewModel.fetchS3Credentials()
    }

    private fun decodeResponse(response: CredS3Response?) {
        response?.let {
            val data = it.data
            if (data.isNotEmpty()) {
                val token = prefManager.get(AppConstants.USER_TOKEN, "")
                val s3Manager = S3Manager.getInstance(mContext.applicationContext)
                val s3Data = s3Manager.decryptS3Data(data, token)
                s3ConfigModel = Gson().fromJson(s3Data, S3ConfigModel::class.java)
                if (s3ConfigModel != null) {
                    s3Manager.configure(s3ConfigModel!!, it.paths)
                }
            }
        }
    }

    private fun startWorker() {
        val leadSyncWorker = OneTimeWorkRequestBuilder<EvaLeadSyncWorker>()
            .build()
        val leadAppointmentWorker = OneTimeWorkRequestBuilder<EvaLeadAppointmentSyncWorker>()
            .build()

        val workManager = WorkManager.getInstance(mContext)
        workManager.beginUniqueWork("lead_sync", ExistingWorkPolicy.REPLACE, leadSyncWorker)
            .then(leadAppointmentWorker)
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
        val sortedLeads = leadList.filter { it.timestamp != null && it.timestamp!! > 0L }
            .sortedBy { it.timestamp }
        binding.tvLineLeadCount.text = "${leadList.size}"

        if (leadList.isNotEmpty()) {
            binding.cvTotolLeadGraph.visibility = View.VISIBLE
        }

        val dayLabelFormatter = SimpleDateFormat("dd MMM", Locale.getDefault())
        val calendar = Calendar.getInstance()
        val groupedByDay = sortedLeads.groupBy { lead ->
            calendar.timeInMillis = lead.timestamp!!
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            calendar.timeInMillis
        }.toSortedMap()

        val dayLabels = groupedByDay.keys.map { dayTimestamp ->
            dayLabelFormatter.format(Date(dayTimestamp))
        }
        val entries = groupedByDay.values.mapIndexed { index, leadsOnDay ->
            Entry(index.toFloat(), leadsOnDay.size.toFloat())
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
//            valueFormatter = object : ValueFormatter() {
//                override fun getFormattedValue(value: Float): String {
//                    return value.toInt().toString()
//                }
//            }
        }

        val lineData = LineData(dataSet)
        binding.lineChart.apply {
            data = lineData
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

    private fun showBarChart(leadList: List<EvaLeadData>) {
        val tagCounts = leadList.groupingBy { it.tag ?: "Unknown" }.eachCount()
        val barEntries = ArrayList<BarEntry>()
        val tags = arrayOf("hot", "medium", "cold")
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