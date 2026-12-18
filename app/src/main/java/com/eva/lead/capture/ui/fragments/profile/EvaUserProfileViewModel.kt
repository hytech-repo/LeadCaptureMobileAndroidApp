package com.eva.lead.capture.ui.fragments.profile

import android.content.Context
import androidx.lifecycle.LiveData
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.repository.AuthRepository
import com.eva.lead.capture.ui.base.BaseViewModel
import com.eva.lead.capture.utils.SingleLiveEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull

class EvaUserProfileViewModel(mcontext: Context) : BaseViewModel(mcontext) {

    private lateinit var authRepo: AuthRepository

    private val _logout = SingleLiveEvent<Any>()
    val logout: LiveData<Any> = _logout

    fun initRepo(authRepo: AuthRepository) {
        this.authRepo = authRepo
    }

    fun checkExhibitor(licenseCode: String): Flow<Exhibitor?> {
        return repositoryDb.getExhibitorByLicenseCode(licenseCode)
    }

    fun getLeadCount(): Flow<Int> {
        return repositoryDb.getLeadCount().distinctUntilChanged()
    }

    suspend fun getOfflineDataCounts(): Pair<Int, Int> {
        val unsyncedLeads = repositoryDb.getUnsyncedLeads().firstOrNull()?.size ?: 0
        val unsyncedAppointments = repositoryDb.getUnsyncedAppointments().firstOrNull()?.size ?: 0
        return unsyncedLeads to unsyncedAppointments
    }

    fun logoutAttendee() {
        launchApi("logout", call = { authRepo.attendeeLogout() }) {
            _logout.value = it ?: true
        }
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