package com.eva.lead.capture.ui.fragments.camera

import android.content.Context
import androidx.lifecycle.LiveData
import com.eva.lead.capture.domain.model.AttendeeLookupData
import com.eva.lead.capture.domain.model.AttendeeLookupRequest
import com.eva.lead.capture.domain.repository.AuthRepository
import com.eva.lead.capture.ui.base.BaseViewModel
import com.eva.lead.capture.utils.SingleLiveEvent

class EvaCameraViewModel(mContext: Context) : BaseViewModel(mContext) {

    private lateinit var authRepo: AuthRepository

    private val _attendeeLookup = SingleLiveEvent<AttendeeLookupData>()
    val attendeeLookup: LiveData<AttendeeLookupData> = _attendeeLookup

    fun initRepo(auth: AuthRepository) {
        this.authRepo = auth
    }

    fun lookupAttendee(uniqueId: String) {
        launchApi("attendee_lookup", call = {
            authRepo.lookupAttendee(AttendeeLookupRequest(uniqueId))
        }) {
            _attendeeLookup.value = it ?: AttendeeLookupData(attendee = null)
        }
    }
}
