package com.eva.lead.capture.ui.fragments.leadlist

import android.content.Context
import com.eva.lead.capture.domain.model.LeadSummary
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.ui.base.BaseViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull

class EvaLeadListViewModel(mcontext: Context) : BaseViewModel(mcontext) {

    fun getLeadSummaries(): Flow<List<LeadSummary>> {
        return repositoryDb.getLeadSummaries().distinctUntilChanged()
    }

    suspend fun getLeadsForExport(): List<EvaLeadData>? {
        return repositoryDb.getAllLeads().firstOrNull()
    }
}