package com.eva.lead.capture.ui.fragments.home

import android.content.Context
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.ui.base.BaseViewModel
import kotlinx.coroutines.flow.Flow

class EvaHomeViewModel(mcontext: Context) : BaseViewModel(mcontext) {

    fun getLeadList(): Flow<List<EvaLeadData>?> {
        return repositoryDb.getAllLeads()
    }

    fun checkExhibitor(licenseCode: String): Flow<Exhibitor?> {
        return repositoryDb.getExhibitorByLicenseCode(licenseCode)
    }
}