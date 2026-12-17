package com.eva.lead.capture.ui.fragments.bookappointment

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.eva.lead.capture.domain.model.LeadSummary
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.ui.base.BaseViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class EvaBookAppointmentViewModel(val mcontext: Context) : BaseViewModel(mcontext) {

    fun getLeadSummaries(): Flow<List<LeadSummary>> {
        return repositoryDb.getLeadSummaries()
    }

    suspend fun getLeadSummaryByLocalId(leadLocalId: String): LeadSummary? {
        return repositoryDb.getLeadSummaryByLocalId(leadLocalId)
    }

    fun getExhibitorByLicenseCode(licenseCode: String): Flow<Exhibitor?> {
        return repositoryDb.getExhibitorByLicenseCode(licenseCode)
    }

    fun saveLeadData(leadData: EvaLeadData) {
        viewModelScope.launch {
            repositoryDb.insertLead(leadData)
        }
    }

    fun saveLeadAndAppointment(
        leadData: EvaLeadData?,
        appointment: EvaLeadAppointment,
        callback: (() -> Unit)? = null,
    ) {
        viewModelScope.launch {
            if (leadData != null) {
                repositoryDb.insertLead(leadData)
            }
            repositoryDb.insertAppointment(appointment)
            callback?.invoke()
        }
    }

    fun saveAppointment(appointment: EvaLeadAppointment, callback: (() -> Unit)? = null) {
        viewModelScope.launch {
            repositoryDb.insertAppointment(appointment)
            callback?.invoke()
        }
    }

    fun updateAppointment(appointment: EvaLeadAppointment, callback: (() -> Unit)? = null) {
        viewModelScope.launch {
            repositoryDb.updateAppointment(appointment)
            callback?.invoke()
        }
    }
}