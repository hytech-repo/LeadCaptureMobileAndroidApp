package com.eva.lead.capture.ui.fragments.home

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.eva.lead.capture.domain.model.CredS3Response
import com.eva.lead.capture.domain.model.LeadDayCount
import com.eva.lead.capture.domain.model.LeadFormData
import com.eva.lead.capture.domain.model.LeadTagCount
import com.eva.lead.capture.domain.model.entity.EvaLeadForm
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.repository.AuthRepository
import com.eva.lead.capture.ui.base.BaseViewModel
import com.eva.lead.capture.utils.SingleLiveEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class EvaHomeViewModel(mcontext: Context) : BaseViewModel(mcontext) {

    private lateinit var authRepo: AuthRepository

    private val _session = SingleLiveEvent<Any>()
    val session: LiveData<Any> = _session

    private val _s3Cred = SingleLiveEvent<CredS3Response>()
    val s3Cred: LiveData<CredS3Response> = _s3Cred

    fun initRepo(auth: AuthRepository) {
        this.authRepo = auth
    }

    fun getLeadCount(): Flow<Int> {
        return repositoryDb.getLeadCount().distinctUntilChanged()
    }

    fun getLeadTagCounts(): Flow<List<LeadTagCount>> {
        return repositoryDb.getLeadTagCounts().distinctUntilChanged()
    }

    fun getLeadDailyCounts(): Flow<List<LeadDayCount>> {
        return repositoryDb.getLeadDailyCounts().distinctUntilChanged()
    }

    fun checkExhibitor(licenseCode: String): Flow<Exhibitor?> {
        return repositoryDb.getExhibitorByLicenseCode(licenseCode)
    }

    fun fetchLeadForm() {
        launchApi("leadform", call = { authRepo.fetchLeadForms() }) {
            if (it != null) {
                saveLeadFormIntoDb(it)
            }
        }
    }

    fun checkActiveSession() {
        launchApi("session", call = { authRepo.checkActiveSession() }) {
            _session.value = it
        }
    }

    fun saveLeadFormIntoDb(response: LeadFormData) {
        viewModelScope.launch {
            val leadForm = EvaLeadForm(leadForm = response)
            repositoryDb.insertLeadForm(leadForm)
        }
    }

    fun fetchS3Credentials() {
        launchApi("", call = { authRepo.getS3Credentials() }) {
            _s3Cred.value = it
        }
    }
}