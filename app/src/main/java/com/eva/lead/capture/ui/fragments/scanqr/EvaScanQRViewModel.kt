package com.eva.lead.capture.ui.fragments.scanqr

import android.content.Context
import androidx.lifecycle.LiveData
import com.eva.lead.capture.domain.model.EvaApiFailure
import com.eva.lead.capture.domain.model.LicenseCodeRequest
import com.eva.lead.capture.domain.model.LicenseVerificationData
import com.eva.lead.capture.domain.repository.AuthRepository
import com.eva.lead.capture.ui.base.BaseViewModel
import com.eva.lead.capture.utils.SingleLiveEvent

class EvaScanQRViewModel(mcontext: Context) : BaseViewModel(mcontext) {
    private lateinit var authRepo: AuthRepository

    private val _login = SingleLiveEvent<LicenseVerificationData>()
    val login: LiveData<LicenseVerificationData> = _login

    fun initRepository(authRepo: AuthRepository) {
        this.authRepo = authRepo
    }

    fun verifyLicenseCode(licenseCode: String) {
        val request = LicenseCodeRequest(licenseCode, "code")
        launchApi("verify_license", showLoader = true, call = { authRepo.verifyLicenseCode(request) }) {
            if (it != null) {
                _login.value = it
            } else {
                _failure.value = EvaApiFailure("verify_license", IllegalStateException("Invalid license response"))
            }
        }
    }
}
