package com.eva.lead.capture.domain.repository

import com.eva.lead.capture.domain.model.AppConfigResponse
import com.eva.lead.capture.domain.model.AttendeeLookupData
import com.eva.lead.capture.domain.model.AttendeeLookupRequest
import com.eva.lead.capture.domain.model.CredS3Response
import com.eva.lead.capture.domain.model.EvaAppointmentDetail
import com.eva.lead.capture.domain.model.EvaAppointmentItem
import com.eva.lead.capture.domain.model.EvaAppointmentsData
import com.eva.lead.capture.domain.model.EvaLeadsData
import com.eva.lead.capture.domain.model.EvaLeadsDetail
import com.eva.lead.capture.domain.model.LeadFormData
import com.eva.lead.capture.domain.model.LicenseActivateRequest
import com.eva.lead.capture.domain.model.LicenseActivationData
import com.eva.lead.capture.domain.model.LicenseCodeRequest
import com.eva.lead.capture.domain.model.LicenseRecoverRequest
import com.eva.lead.capture.domain.model.LicenseVerificationData
import com.eva.lead.capture.utils.ResultWrapper

interface AuthRepository {

    suspend fun fetchAppConfig(): ResultWrapper<AppConfigResponse>

    suspend fun verifyLicenseCode(request: LicenseCodeRequest): ResultWrapper<LicenseVerificationData>

    suspend fun activateLicense(request: LicenseActivateRequest): ResultWrapper<LicenseActivationData>

    suspend fun recoverLicense(request: LicenseRecoverRequest): ResultWrapper<Any>

    suspend fun fetchLeadForms(): ResultWrapper<LeadFormData>

    suspend fun getLeadDetail(id: String): ResultWrapper<Any>

    suspend fun getLeadList(page: Int, limit: Int, timestamp: String? = null): ResultWrapper<EvaLeadsData>

    suspend fun fetchAllAppointment(page: Int, limit: Int, timestamp: String? = null): ResultWrapper<EvaAppointmentsData>

    suspend fun addLead(request: EvaLeadsDetail): ResultWrapper<EvaLeadsDetail>

    suspend fun updateLead(leadUniqueId: String, request: EvaLeadsDetail): ResultWrapper<EvaLeadsDetail>

    suspend fun lookupAttendee(request: AttendeeLookupRequest): ResultWrapper<AttendeeLookupData>

    suspend fun createLeadAppointment(
        leadUniqueId: String,
        request: EvaAppointmentDetail
    ): ResultWrapper<EvaAppointmentItem>

    suspend fun checkActiveSession(): ResultWrapper<Any>

    suspend fun getS3Credentials(): ResultWrapper<CredS3Response>

    suspend fun attendeeLogout(): ResultWrapper<Any>
}