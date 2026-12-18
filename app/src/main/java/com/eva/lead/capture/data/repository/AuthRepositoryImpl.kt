package com.eva.lead.capture.data.repository

import com.eva.lead.capture.data.remote.ApiInterface
import com.eva.lead.capture.data.remote.safeApiCall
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
import com.eva.lead.capture.domain.repository.AuthRepository
import com.eva.lead.capture.utils.ResultWrapper

class AuthRepositoryImpl(private val api: ApiInterface) : AuthRepository {
    override suspend fun fetchAppConfig(): ResultWrapper<AppConfigResponse> {
        return safeApiCall { api.fetchAppConfig() }
    }

    override suspend fun verifyLicenseCode(request: LicenseCodeRequest): ResultWrapper<LicenseVerificationData> {
        return safeApiCall { api.verifyLicenseCode(request) }
    }

    override suspend fun activateLicense(request: LicenseActivateRequest): ResultWrapper<LicenseActivationData> {
        return safeApiCall { api.activateLicense(request) }
    }

    override suspend fun recoverLicense(request: LicenseRecoverRequest): ResultWrapper<Any> {
        return safeApiCall { api.recoverLicense(request) }
    }

    override suspend fun fetchLeadForms(): ResultWrapper<LeadFormData> {
        return safeApiCall { api.fetchLeadForm() }
    }

    override suspend fun getLeadDetail(id: String): ResultWrapper<Any> {
        return safeApiCall { api.getLeadDetail(id) }
    }

    override suspend fun getLeadList(page: Int, limit: Int, timestamp: String?): ResultWrapper<EvaLeadsData> {
        return safeApiCall { api.fetchAllLead(page, limit, timestamp) }
    }

    override suspend fun fetchAllAppointment(
        page: Int,
        limit: Int,
        timestamp: String?
    ): ResultWrapper<EvaAppointmentsData> {
        return safeApiCall { api.fetchAllAppointment(page, limit, timestamp) }
    }

    override suspend fun addLead(request: EvaLeadsDetail): ResultWrapper<EvaLeadsDetail> {
        return safeApiCall { api.addLead(request) }
    }

    override suspend fun updateLead(
        leadUniqueId: String,
        request: EvaLeadsDetail
    ): ResultWrapper<EvaLeadsDetail> {
        return safeApiCall { api.updateLead(leadUniqueId, request) }
    }

    override suspend fun lookupAttendee(request: AttendeeLookupRequest): ResultWrapper<AttendeeLookupData> {
        return safeApiCall { api.lookupAttendee(request) }
    }

    override suspend fun createLeadAppointment(
        leadUniqueId: String,
        request: EvaAppointmentDetail
    ): ResultWrapper<EvaAppointmentItem> {
        return safeApiCall { api.leadAppointment(leadUniqueId, request) }
    }

    override suspend fun checkActiveSession(): ResultWrapper<Any> {
        return safeApiCall { api.getActiveSession() }
    }

    override suspend fun getS3Credentials(): ResultWrapper<CredS3Response> {
        return safeApiCall { api.getS3Credentials() }
    }

    override suspend fun attendeeLogout(): ResultWrapper<Any> {
        return safeApiCall { api.attendeeLogout() }
    }

}