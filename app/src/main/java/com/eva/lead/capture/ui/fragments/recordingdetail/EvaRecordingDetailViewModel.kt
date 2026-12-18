package com.eva.lead.capture.ui.fragments.recordingdetail

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.LeadAudioRecording
import com.eva.lead.capture.ui.base.BaseViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class EvaRecordingDetailViewModel(mContext: Context) : BaseViewModel(mContext) {

    fun getRecordingDetail(id : String): Flow<LeadAudioRecording?> {
        return repositoryDb.getRecordingById(id)
    }

    fun getLeadList(): Flow<List<EvaLeadData>?> {
        return repositoryDb.getAllLeads()
    }

    fun updateLeadData(leadData: EvaLeadData) {
        viewModelScope.launch {
            repositoryDb.updateLead(leadData)
        }
    }

    suspend fun getRecordingByFilePath(filePath: String): LeadAudioRecording? {
        return repositoryDb.getRecordingByFilePath(filePath)
    }

    suspend fun saveTranscript(filePath: String, transcript: String, summary: String) {
        repositoryDb.updateRecordingTranscript(filePath, transcript, summary)
    }

    fun updateRecordingAssignment(oldFilePath: String, newFilePath: String, type: String) {
        viewModelScope.launch {
            repositoryDb.updateRecordingAssignment(oldFilePath, newFilePath, type)
        }
    }
}