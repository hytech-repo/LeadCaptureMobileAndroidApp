package com.eva.lead.capture.domain.repository

import com.eva.lead.capture.domain.model.AppConfigResponse
import com.eva.lead.capture.domain.model.EvaLeadsData
import com.eva.lead.capture.domain.model.LeadFormData
import com.eva.lead.capture.domain.model.LicenseActivateRequest
import com.eva.lead.capture.domain.model.LicenseActivationData
import com.eva.lead.capture.domain.model.LicenseCodeRequest
import com.eva.lead.capture.domain.model.LicenseVerificationData
import com.eva.lead.capture.utils.ResultWrapper

interface AuthRepository {

    suspend fun fetchAppConfig(): ResultWrapper<AppConfigResponse>

    suspend fun verifyLicenseCode(request: LicenseCodeRequest): ResultWrapper<LicenseVerificationData>

    suspend fun activateLicense(request: LicenseActivateRequest): ResultWrapper<LicenseActivationData>

    suspend fun fetchLeadForms(): ResultWrapper<LeadFormData>

    suspend fun getLeadDetail(id: String): ResultWrapper<Any>

    suspend fun getLeadList(page: Int, limit: Int, timestamp: String? = null): ResultWrapper<EvaLeadsData>

    suspend fun addLead(): ResultWrapper<Any>

    suspend fun fetchLeadAppointment(id: String): ResultWrapper<Any>

    suspend fun checkActiveSession(): ResultWrapper<Any>
}