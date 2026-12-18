package com.eva.lead.capture.domain.mapper

import com.eva.lead.capture.domain.model.AppointmentLead
import com.eva.lead.capture.domain.model.EvaAppointmentDetail
import com.eva.lead.capture.domain.model.EvaLeadsDetail
import com.eva.lead.capture.domain.model.LeadAnswer
import com.eva.lead.capture.domain.model.LeadQuickNote
import com.eva.lead.capture.domain.model.LeadRecording
import com.eva.lead.capture.domain.model.SavedQuestionAnswer
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainMapperTest {

    @Test
    fun toLeadEntity_extractsMediaFieldDetailsAndAnswers() {
        val answersArray = JsonArray().apply {
            add("Enterprise")
            add("Cloud")
        }
        val detail = EvaLeadsDetail(
            id = 10,
            uniqueId = "L-0010",
            firstName = "Alice",
            lastName = "Smith",
            email = "alice@acme.com",
            phone = "+15551234567",
            jobTitle = "VP Sales",
            companyName = "Acme Corp",
            tag = "hot",
            source = "qr",
            recordings = listOf(
                LeadRecording(url = "https://cdn.example.com/audio/note.m4a", mediaType = "Audio"),
                LeadRecording(url = "https://cdn.example.com/images/card1.jpg", mediaType = "Image"),
                LeadRecording(url = "https://cdn.example.com/images/card2.png", mediaType = "Image"),
            ),
            quickNotes = listOf(LeadQuickNote(id = "qn_1", label = "Send Brochure")),
            answers = listOf(
                LeadAnswer(questionId = "q1", question = "Plan", answer = answersArray),
                LeadAnswer(questionId = "q2", question = "Budget", answer = JsonPrimitive("50k")),
            ),
        )

        val entity = detail.toLeadEntity()

        assertEquals(10, entity.leadId)
        assertEquals("L-0010", entity.leadLocalId)
        assertEquals("L-0010", entity.leadUniqueId)
        assertEquals("note.m4a", entity.audioFilePath)
        assertEquals("card1.jpg,card2.png", entity.imageFileNames)
        assertEquals("Alice", entity.fieldDetail?.get("first_name"))
        assertEquals("+15551234567", entity.fieldDetail?.get("phone_number"))
        assertEquals(listOf("Enterprise", "Cloud"), entity.answerJson?.get(0)?.answer)
        assertEquals(listOf("50k"), entity.answerJson?.get(1)?.answer)
    }

    @Test
    fun toAddLeadRequest_mapsQuickNotesAnswersAndRecordings() {
        val lead = EvaLeadData(
            leadLocalId = "local-1",
            leadUniqueId = "L-0010",
            tag = "hot",
            firstName = "Bob",
            lastName = "Lee",
            email = "bob@lee.io",
            phone = "9998887776",
            designation = "CTO",
            companyName = "Lee Labs",
            leadSource = "card",
            notes = "Follow up tomorrow",
            fieldDetail = mapOf("website" to "https://lee.io"),
            quickNoteJson = listOf(
                LeadQuickNote(id = "qn_1", label = "Demo"),
                LeadQuickNote(id = "qn_4", label = "Other", text = "Custom note"),
            ),
            answerJson = listOf(
                SavedQuestionAnswer(questionId = "q1", question = "Interest", answer = listOf("API", "SDK"))
            ),
        )
        val recordings = listOf(LeadRecording(url = "https://s3/audio.m4a", mediaType = "Audio"))

        val request = lead.toAddLeadRequest(recordings)

        assertEquals("card", request.source)
        assertEquals("https://lee.io", request.website)
        assertNull(request.quickNotes?.get(0)?.text)
        assertEquals("Custom note", request.quickNotes?.get(1)?.text)
        assertEquals("API, SDK", request.answers?.get(0)?.text)
        assertEquals(1, request.recordings?.size)
    }

    @Test
    fun toAppointmentEntity_setsIsDeleteWhenCancelled() {
        val detail = EvaAppointmentDetail(
            id = 5,
            uniqueId = "APT-5",
            lead = AppointmentLead(uniqueId = "L-5", firstName = "Eva", lastName = "Chen", companyName = "Eva Inc"),
            title = "Product Demo",
            startDate = "2026-12-20",
            startTime = "14:30",
            meetingType = "virtual",
            status = "cancelled",
        )

        val entity = detail.toAppointmentEntity()

        assertEquals("APT-5", entity.appointmentLocalId)
        assertEquals("Eva Chen", entity.userName)
        assertEquals("L-5", entity.leadId)
        assertTrue(entity.isDelete)
    }

    @Test
    fun toCreateAppointmentRequest_normalizesTimeAndVirtualPlatform() {
        val appointment = EvaLeadAppointment(
            appointmentLocalId = "local-apt",
            userName = "Mark",
            userEmail = "mark@example.com",
            appointmentDate = "2026-12-22",
            appointmentTime = "02:30 PM",
            appointmentMode = "virtual",
            meetingResource = "Google Meet",
            meetingLink = "https://meet.google.com/abc",
            location = "Hall A",
            durationMinutes = 30,
        )

        val request = appointment.toCreateAppointmentRequest(staffId = 77)

        assertEquals("14:30", request.startTime)
        assertEquals("virtual", request.meetingType)
        assertEquals("google_meet", request.meetingResource)
        assertEquals("https://meet.google.com/abc", request.meetingLink)
        assertNull(request.location)
        assertEquals(77, request.assignedToStaffId)
        assertFalse(request.title.isNullOrBlank())
    }
}
