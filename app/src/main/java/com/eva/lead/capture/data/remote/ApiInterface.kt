package com.eva.lead.capture.data.remote

import com.eva.lead.capture.constants.NetworkConfig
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
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiInterface {

    @GET(NetworkConfig.API_APP_CONFIG)
    suspend fun fetchAppConfig(): ApiResponse<AppConfigResponse>

    @POST(NetworkConfig.API_LICENSE_VERIFY)
    suspend fun verifyLicenseCode(@Body request: LicenseCodeRequest): ApiResponse<LicenseVerificationData>

    @POST(NetworkConfig.API_LICENSE_ACTIVATE)
    suspend fun activateLicense(@Body request: LicenseActivateRequest): ApiResponse<LicenseActivationData>

    @POST(NetworkConfig.API_LICENSE_RECOVER)
    suspend fun recoverLicense(@Body request: LicenseRecoverRequest): ApiResponse<Any>

    @GET(NetworkConfig.API_LEAD_FORM)
    suspend fun fetchLeadForm(): ApiResponse<LeadFormData>

    @GET(NetworkConfig.API_GET_LEAD_LIST)
    suspend fun fetchAllLead(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("last_sync_timestamp") dateTime: String? = null
    ): ApiResponse<EvaLeadsData>

    @POST(NetworkConfig.API_APPOINTMENTS)
    suspend fun fetchAllAppointment(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("last_sync_timestamp") dateTime: String? = null
    ): ApiResponse<EvaAppointmentsData>

    @POST(NetworkConfig.API_GET_LEAD_LIST)
    suspend fun addLead(@Body request: EvaLeadsDetail): ApiResponse<EvaLeadsDetail>

    @POST(NetworkConfig.API_LEAD_UPDATE)
    suspend fun updateLead(
        @Path("leadId") leadUniqueId: String,
        @Body request: EvaLeadsDetail
    ): ApiResponse<EvaLeadsDetail>

    @POST(NetworkConfig.API_ATTENDEE_LOOKUP)
    suspend fun lookupAttendee(@Body request: AttendeeLookupRequest): ApiResponse<AttendeeLookupData>

    @GET(NetworkConfig.API_LEAD_DETAIL)
    suspend fun getLeadDetail(@Path("leadId") route: String): ApiResponse<Any>

    @POST(NetworkConfig.API_GET_SESSION)
    suspend fun getActiveSession(): ApiResponse<Any>

    @POST(NetworkConfig.API_LEAD_APPOINTMENT)
    suspend fun leadAppointment(
        @Path("leadId") leadUniqueId: String,
        @Body request: EvaAppointmentDetail
    ): ApiResponse<EvaAppointmentItem>

    @GET(NetworkConfig.API_S3_CREDENTIALS)
    suspend fun getS3Credentials(): ApiResponse<CredS3Response>

    @POST(NetworkConfig.API_LOGOUT)
    suspend fun attendeeLogout(): ApiResponse<Any>

}