package com.eva.lead.capture.ui.fragments.leadlist

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.databinding.FragmentEvaLeadListBinding
import com.eva.lead.capture.domain.model.LeadSummary
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.utils.FileUtils
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.showToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EvaLeadListFragment :
    BaseFragment<FragmentEvaLeadListBinding, EvaLeadListViewModel>(EvaLeadListViewModel::class.java) {
    private lateinit var mContext: Context
    private var tags: MutableList<String> = mutableListOf()
    private var leadList: List<LeadSummary>? = mutableListOf()

    private val leadListAdapter: EvaLeadListAdapter by lazy {
        EvaLeadListAdapter(mContext)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "EvaLeadListFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): FragmentEvaLeadListBinding {
        return FragmentEvaLeadListBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.initView()
        this.initListener()
        this.fetchLeadList()
    }

    private fun initView() {
        binding.incToolbar.apply {
            tvTitle.text = "Lead list"
            ivBack.visibility = View.GONE
            llcbtn.visibility = View.VISIBLE
            profileImageCard.visibility = View.VISIBLE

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
        this.initRecyclerView()
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as EventHostActivity).activeNavMenu(R.id.nav_total_lead)
        (requireActivity() as EventHostActivity).showHideBottomNavBar(false)
    }

    private fun initListener() {
        leadListAdapter.onItemClickListener = { data, position ->
            navigateToNextScreen(data, position)
        }
        binding.incToolbar.llcbtn.setOnClickListener {
            exportLeadsToMail()
        }
        binding.incToolbar.ivBack.setOnClickListener {
            findNavController().popBackStack()
        }
        binding.etSearch.doOnTextChanged { text, start, before, count ->
            if (!leadList.isNullOrEmpty()) {
                val filterList = leadList!!.filter {
                    it.firstName?.lowercase()?.contains(text?.toString()?.lowercase() ?: "") == true
                            || it.lastName?.lowercase()
                        ?.contains(text?.toString()?.lowercase() ?: "") == true
                            || it.companyName?.lowercase()
                        ?.contains(text?.toString()?.lowercase() ?: "") == true
                            || it.designation?.lowercase()
                        ?.contains(text?.toString()?.lowercase() ?: "") == true
                            || it.email?.lowercase()
                        ?.contains(text?.toString()?.lowercase() ?: "") == true

                }
                showLeadListOnUI(filterList)
            }

        }
        binding.rgTags.setOnCheckedChangeListener { rg, checkBtnId ->
            tags = mutableListOf(
                if (checkBtnId == R.id.cbAll) {
                    "all"
                } else if (checkBtnId == R.id.cbHotLead) {
                    "hot"
                } else if (checkBtnId == R.id.cbMediumLead) {
                    "medium"
                } else {
                    "cold"
                }
            )
            filterListAccordingToTags()
        }
//        binding.cbAll.setOnCheckedChangeListener { btn, isChecked ->
//            if (isChecked) {
//                enableOtherCheckBox(!isChecked)
//                tags = mutableListOf("all")
//            } else {
//                tags.remove("all")
//            }
//            filterListAccordingToTags()
//        }
//        binding.cbHotLead.setOnClickListener {
//            if (binding.cbHotLead.isChecked) {
//                binding.cbAll.isChecked = false
//                tags.add("hot")
//            } else {
//                tags.remove("hot")
//            }
//            filterListAccordingToTags()
//        }
//        binding.cbMediumLead.setOnClickListener {
//            if (binding.cbMediumLead.isChecked) {
//                binding.cbAll.isChecked = false
//                tags.add("warm")
//            } else {
//                tags.remove("warm")
//            }
//            filterListAccordingToTags()
//        }
//        binding.cbColdLead.setOnClickListener {
//            if (binding.cbColdLead.isChecked) {
//                binding.cbAll.isChecked = false
//                tags.add("cold")
//            } else {
//                tags.remove("cold")
//            }
//            filterListAccordingToTags()
//        }

        binding.incToolbar.profileImageCard.setOnClickListener {
            findNavController().navigate(R.id.action_evaLeadListFragment_to_evaUserProfileFragment)
        }
    }

    private fun exportLeadsToMail() {
        lifecycleScope.launch {
            val leads = viewModel.getLeadsForExport()
            if (leads.isNullOrEmpty()) {
                mContext.showToast("No leads to export", ToastType.INFO)
                return@launch
            }
            showProgressDialog(false)
            val zipFile = withContext(Dispatchers.IO) {
                FileUtils.createZipFileOfLeads(mContext, leads)
            }
            hideProgressDialog()
            if (zipFile == null) {
                mContext.showToast("Failed to create export ZIP", ToastType.ERROR)
                return@launch
            }
            shareExportedZip(zipFile)
        }
    }

    private fun shareExportedZip(zipFile: java.io.File) {
        val uri = FileProvider.getUriForFile(
            mContext,
            "${mContext.applicationContext.packageName}.fileprovider",
            zipFile
        )
        val uris = arrayListOf(uri)

        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "application/zip"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, "Exported Leads from EVA Lead Capture")
            putExtra(
                Intent.EXTRA_TEXT,
                "Hi \n\n Please find attached the zipped lead folders along with the CSV file containing all lead details."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            mContext.startActivity(Intent.createChooser(intent, "Send Leads Email using:"))
        } catch (e: ActivityNotFoundException) {
            mContext.showToast("No email app found", ToastType.ERROR)
        }
    }

    private fun navigateToNextScreen(
        data: LeadSummary,
        position: Int
    ) {
        val bundle = Bundle()
        bundle.putString("lead_local_id", data.leadLocalId)
        findNavController().navigate(R.id.action_evaLeadListFragment_to_evaAddManualLead, bundle)
    }

    private fun showLeadListOnUI(record: List<LeadSummary>?) {
        binding.rvLeadList.visibility = if (record.isNullOrEmpty()) View.GONE else View.VISIBLE
        binding.tvNoLeads.visibility = if (record.isNullOrEmpty()) View.VISIBLE else View.GONE
        leadListAdapter.setLeadDataList(record)
        if (!record.isNullOrEmpty()) {
            binding.tvLeadCounts.visibility = View.VISIBLE
            binding.tvLeadCounts.text = "${record?.size ?: 0} Leads"
        }
    }

    private fun filterListAccordingToTags() {
        if (!leadList.isNullOrEmpty()) {
            val filterList = if (tags.isNotEmpty()) {
                if (tags.size == 3) {
                    leadList!!.filter { it.tag == tags[0] || it.tag == tags[1] || it.tag == tags[2] }
                } else if (tags.size == 2) {
                    leadList!!.filter { it.tag == tags[0] || it.tag == tags[1] }
                } else {
                    if (tags[0] != "all") {
                        leadList!!.filter { it.tag == tags[0] }
                    } else {
                        leadList
                    }
                }
            } else {
                leadList
            }
            showLeadListOnUI(filterList)
        }

    }

    private fun enableOtherCheckBox(isEnable: Boolean) {
//        binding.cbHotLead.isEnabled = isEnable
        binding.cbHotLead.isChecked = false
//        binding.cbMediumLead.isEnabled = isEnable
        binding.cbMediumLead.isChecked = false
//        binding.cbColdLead.isEnabled = isEnable
        binding.cbColdLead.isChecked = false
    }

    private fun initRecyclerView() {
        binding.rvLeadList.apply {
            layoutManager = LinearLayoutManager(mContext)
            adapter = leadListAdapter
        }
    }

    private fun fetchLeadList() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.getLeadSummaries().collect {
                        leadList = it
                        leadListAdapter.setLeadDataList(it)
                        showLeadListOnUI(leadList)
                    }
                }
            }
        }
    }

    companion object {
        fun newInstance() = EvaLeadListFragment()
    }
}