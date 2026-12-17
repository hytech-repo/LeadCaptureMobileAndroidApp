package com.eva.lead.capture.ui.fragments.appointmentdetail

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.ui.base.BaseViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class EvaAppointmentDetailViewModel(mcontext: Context) : BaseViewModel(mcontext) {

    fun getAppointmentByLocalId(localId: String): Flow<EvaLeadAppointment?> {
        return repositoryDb.getAppointmentByLocalId(localId)
    }

    fun cancelAppointment(appointment: EvaLeadAppointment, onDone: () -> Unit) {
        viewModelScope.launch {
            appointment.isDelete = true
            repositoryDb.updateAppointment(appointment)
            onDone()
        }
    }
}