package com.eva.lead.capture.ui.fragments.profile

import android.content.Context
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.ui.base.BaseViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

class EvaUserProfileViewModel(mcontext: Context) : BaseViewModel(mcontext) {

    fun checkExhibitor(licenseCode: String): Flow<Exhibitor?> {
        return repositoryDb.getExhibitorByLicenseCode(licenseCode)
    }

    fun getLeadCount(): Flow<Int> {
        return repositoryDb.getLeadCount().distinctUntilChanged()
    }

//    fun clearAllData() {
//        viewModelScope.launch {
//            repositoryDb.executeRawQuery("delete from exhibitor")
//            repositoryDb.executeRawQuery("delete from lead_data")
//            repositoryDb.executeRawQuery("delete from audio_recording")
//            repositoryDb.executeRawQuery("delete from device_information")
//            repositoryDb.executeRawQuery("delete from question_info where type != 'remote'")
//        }
//    }

}