package com.eva.lead.capture.ui.fragments.login

import android.content.Context
import androidx.lifecycle.LiveData
import com.eva.lead.capture.domain.model.AppConfigResponse
import com.eva.lead.capture.domain.model.LicenseCodeRequest
import com.eva.lead.capture.domain.model.LicenseRecoverRequest
import com.eva.lead.capture.domain.model.LicenseVerificationData
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.repository.AuthRepository
import com.eva.lead.capture.ui.base.BaseViewModel
import com.eva.lead.capture.utils.ResultWrapper
import com.eva.lead.capture.utils.SingleLiveEvent
import kotlinx.coroutines.flow.Flow

class LoginViewModel(mContext: Context) : BaseViewModel(mContext) {
    private lateinit var authRepo: AuthRepository

    private val _login = SingleLiveEvent<LicenseVerificationData>()
    val login: LiveData<LicenseVerificationData> = _login

    private val _config = SingleLiveEvent<AppConfigResponse>()
    val config: LiveData<AppConfigResponse> = _config

    private val _recoverLicense = SingleLiveEvent<Any>()
    val recoverLicense: LiveData<Any> = _recoverLicense

//    private val _forgetpassword = SingleLiveEvent<ResultWrapper<Any>>()
//    val forgetPassword: LiveData<ResultWrapper<Any>> = _forgetpassword

    fun initRepository(authRepo: AuthRepository) {
        this.authRepo = authRepo
    }

    fun verifyLicenseCode(licenseCode: String) {
        val request = LicenseCodeRequest(licenseCode, "code")
        launchApi("", true, call = { authRepo.verifyLicenseCode(request) }) {
            _login.value = it
        }
    }

    fun recoverLicenseCode(email: String) {
        val request = LicenseRecoverRequest(email)
        launchApi("recover_license", showLoader = true, call = { authRepo.recoverLicense(request) }) {
            _recoverLicense.value = it ?: Any()
        }
    }

    fun checkExhibitor(licenseCode: String): Flow<Exhibitor?> {
        return repositoryDb.getExhibitorByLicenseCode(licenseCode)
    }

    fun fetchConfigFromServer() {
        launchApi("config", true, call = { authRepo.fetchAppConfig() }) {
            _config.value = it
        }
    }

}