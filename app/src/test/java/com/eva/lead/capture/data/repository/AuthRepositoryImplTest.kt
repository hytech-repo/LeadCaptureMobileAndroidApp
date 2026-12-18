package com.eva.lead.capture.data.repository

import com.eva.lead.capture.data.remote.ApiInterface
import com.eva.lead.capture.data.remote.ApiResponse
import com.eva.lead.capture.domain.model.AppConfigResponse
import com.eva.lead.capture.domain.model.AttendeeLookupData
import com.eva.lead.capture.domain.model.AttendeeLookupDetail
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
import com.eva.lead.capture.domain.model.WebServiceFailure
import com.eva.lead.capture.utils.ResultWrapper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AuthRepositoryImplTest {

    @Test
    fun verifyLicenseCode_returnsSuccessData() = runBlocking {
        val expected = LicenseVerificationData(activationTicket = "ticket-123")
        val fakeApi = FakeApiInterface().apply {
            verifyLicenseHandler = { req ->
                assertEquals("EVA-101", req.code)
                assertEquals("code", req.method)
                ApiResponse(status = true, statusCode = 200, data = expected, message = "Verified")
            }
        }
        val repo = AuthRepositoryImpl(fakeApi)

        val result = repo.verifyLicenseCode(LicenseCodeRequest("EVA-101", "code"))

        assertTrue(result is ResultWrapper.Success)
        assertEquals("ticket-101".replace("101", "123"), (result as ResultWrapper.Success).data?.activationTicket)
    }

    @Test
    fun recoverLicense_handlesEmptyListDataResponse() = runBlocking {
        val fakeApi = FakeApiInterface().apply {
            recoverLicenseHandler = { req ->
                assertEquals("user@example.com", req.email)
                ApiResponse(
                    status = true,
                    statusCode = 200,
                    data = emptyList<Any>(),
                    message = "Please check your email for your license code."
                )
            }
        }
        val repo = AuthRepositoryImpl(fakeApi)

        val result = repo.recoverLicense(LicenseRecoverRequest("user@example.com"))

        assertTrue(result is ResultWrapper.Success)
    }

    @Test
    fun recoverLicense_returnsErrorWhenStatusFalse() = runBlocking {
        val fakeApi = FakeApiInterface().apply {
            recoverLicenseHandler = {
                ApiResponse(status = false, statusCode = 400, data = null, message = "Email not found")
            }
        }
        val repo = AuthRepositoryImpl(fakeApi)

        val result = repo.recoverLicense(LicenseRecoverRequest("missing@example.com"))

        assertTrue(result is ResultWrapper.Error)
        assertEquals("Email not found", (result as ResultWrapper.Error).exception.message)
    }

    @Test
    fun lookupAttendee_returnsAttendeeDetails() = runBlocking {
        val attendee = AttendeeLookupDetail(
            uniqueId = "A-0003",
            firstName = "James",
            lastName = "Anderson",
            email = "anderson@uog.com",
        )
        val fakeApi = FakeApiInterface().apply {
            lookupAttendeeHandler = { req ->
                assertEquals("A-0003", req.uniqueId)
                ApiResponse(
                    status = true,
                    statusCode = 200,
                    data = AttendeeLookupData(attendee = attendee),
                    message = "Attendee found."
                )
            }
        }
        val repo = AuthRepositoryImpl(fakeApi)

        val result = repo.lookupAttendee(AttendeeLookupRequest("A-0003"))

        assertTrue(result is ResultWrapper.Success)
        val data = (result as ResultWrapper.Success).data
        assertEquals("James", data?.attendee?.firstName)
        assertEquals("Anderson", data?.attendee?.lastName)
        assertEquals("anderson@uog.com", data?.attendee?.email)
    }

    @Test
    fun lookupAttendee_mapsUnknownHostToNoNetworkFailure() = runBlocking {
        val fakeApi = FakeApiInterface().apply {
            lookupAttendeeHandler = { throw UnknownHostException("offline") }
        }
        val repo = AuthRepositoryImpl(fakeApi)

        val result = repo.lookupAttendee(AttendeeLookupRequest("A-0003"))

        assertTrue(result is ResultWrapper.Error)
        assertTrue((result as ResultWrapper.Error).exception is WebServiceFailure.NoNetworkFailure)
    }

    @Test
    fun updateLead_forwardsLeadUniqueIdAndPayload() = runBlocking {
        val updated = EvaLeadsDetail(id = 42, uniqueId = "L-0042", firstName = "Updated")
        val fakeApi = FakeApiInterface().apply {
            updateLeadHandler = { leadId, body ->
                assertEquals("L-0042", leadId)
                assertEquals("Updated", body.firstName)
                ApiResponse(status = true, statusCode = 200, data = updated, message = "Updated")
            }
        }
        val repo = AuthRepositoryImpl(fakeApi)

        val result = repo.updateLead("L-0042", EvaLeadsDetail(firstName = "Updated"))

        assertTrue(result is ResultWrapper.Success)
        assertEquals("L-0042", (result as ResultWrapper.Success).data?.uniqueId)
    }

    @Test
    fun addLead_mapsSocketTimeoutToNetworkTimeOutFailure() = runBlocking {
        val fakeApi = FakeApiInterface().apply {
            addLeadHandler = { throw SocketTimeoutException("timeout") }
        }
        val repo = AuthRepositoryImpl(fakeApi)

        val result = repo.addLead(EvaLeadsDetail(firstName = "Jane"))

        assertTrue(result is ResultWrapper.Error)
        assertTrue((result as ResultWrapper.Error).exception is WebServiceFailure.NetworkTimeOutFailure)
    }

    private class FakeApiInterface : ApiInterface {
        var verifyLicenseHandler: (LicenseCodeRequest) -> ApiResponse<LicenseVerificationData> =
            { error("verifyLicenseHandler not configured") }
        var recoverLicenseHandler: (LicenseRecoverRequest) -> ApiResponse<Any> =
            { error("recoverLicenseHandler not configured") }
        var lookupAttendeeHandler: (AttendeeLookupRequest) -> ApiResponse<AttendeeLookupData> =
            { error("lookupAttendeeHandler not configured") }
        var addLeadHandler: (EvaLeadsDetail) -> ApiResponse<EvaLeadsDetail> =
            { error("addLeadHandler not configured") }
        var updateLeadHandler: (String, EvaLeadsDetail) -> ApiResponse<EvaLeadsDetail> =
            { _, _ -> error("updateLeadHandler not configured") }

        override suspend fun fetchAppConfig(): ApiResponse<AppConfigResponse> = error("unused")
        override suspend fun verifyLicenseCode(request: LicenseCodeRequest) = verifyLicenseHandler(request)
        override suspend fun activateLicense(request: LicenseActivateRequest): ApiResponse<LicenseActivationData> = error("unused")
        override suspend fun recoverLicense(request: LicenseRecoverRequest) = recoverLicenseHandler(request)
        override suspend fun fetchLeadForm(): ApiResponse<LeadFormData> = error("unused")
        override suspend fun fetchAllLead(page: Int, limit: Int, dateTime: String?): ApiResponse<EvaLeadsData> = error("unused")
        override suspend fun fetchAllAppointment(page: Int, limit: Int, dateTime: String?): ApiResponse<EvaAppointmentsData> = error("unused")
        override suspend fun addLead(request: EvaLeadsDetail) = addLeadHandler(request)
        override suspend fun updateLead(leadUniqueId: String, request: EvaLeadsDetail) = updateLeadHandler(leadUniqueId, request)
        override suspend fun lookupAttendee(request: AttendeeLookupRequest) = lookupAttendeeHandler(request)
        override suspend fun getLeadDetail(route: String): ApiResponse<Any> = error("unused")
        override suspend fun getActiveSession(): ApiResponse<Any> = error("unused")
        override suspend fun leadAppointment(leadUniqueId: String, request: EvaAppointmentDetail): ApiResponse<EvaAppointmentItem> = error("unused")
        override suspend fun getS3Credentials(): ApiResponse<CredS3Response> = error("unused")
        override suspend fun attendeeLogout(): ApiResponse<Any> = error("unused")
    }
}
