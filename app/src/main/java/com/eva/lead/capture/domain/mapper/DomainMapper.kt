package com.eva.lead.capture.domain.mapper

import com.eva.lead.capture.domain.model.EvaAppointmentDetail
import com.eva.lead.capture.domain.model.EvaLeadsDetail
import com.eva.lead.capture.domain.model.LeadAnswer
import com.eva.lead.capture.domain.model.LeadQuickNote
import com.eva.lead.capture.domain.model.LeadRecording
import com.eva.lead.capture.domain.model.SavedQuestionAnswer
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.utils.FileUtils
import com.eva.lead.capture.utils.toTimestamp
import com.google.gson.JsonElement
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

fun EvaLeadsDetail.toLeadEntity(): EvaLeadData {
    val (audioFileName, imageFileNames) = recordings.extractMediaNames()

    return EvaLeadData(
        leadId = id,
        leadUniqueId = uniqueId?.takeIf { it.isNotBlank() },
        leadLocalId = uniqueId ?: "",
        firstName = firstName,
        lastName = lastName,
        email = email,
        phone = phone,
        designation = jobTitle,
        companyName = companyName,
        tag = tag,
        leadSource = source,
        notes = notes,
        captureAt = capturedAt,
        timestamp = capturedAt?.toTimestamp(),
        audioFilePath = audioFileName,
        imageFileNames = imageFileNames,
        capturedBy = capturedBy?.name,
        createdAt = capturedAt,
        updatedAt = updatedAt,
        fieldDetail = buildFieldDetailMap(),
        quickNoteJson = quickNotes?.takeIf { it.isNotEmpty() },
        answerJson = answers?.mapNotNull { it.toSavedQuestionAnswer() }?.takeIf { it.isNotEmpty() },
    )
}

private fun EvaLeadsDetail.buildFieldDetailMap(): Map<String, String>? {
    val fieldMap = linkedMapOf<String, String>().apply {
        firstName?.takeIf { it.isNotEmpty() }?.let { put("first_name", it) }
        lastName?.takeIf { it.isNotEmpty() }?.let { put("last_name", it) }
        email?.takeIf { it.isNotEmpty() }?.let { put("email", it) }
        phone?.takeIf { it.isNotEmpty() }?.let { put("phone_number", it) }
        companyName?.takeIf { it.isNotEmpty() }?.let { put("company_name", it) }
        jobTitle?.takeIf { it.isNotEmpty() }?.let { put("job_title", it) }
    }
    return fieldMap.ifEmpty { null }
}

private fun List<LeadRecording>?.extractMediaNames(): Pair<String?, String?> {
    val mediaEntries = orEmpty().mapNotNull { rec ->
        val fileName = rec.url?.substringAfterLast("/")?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        rec.mediaType to fileName
    }
    val audioName = mediaEntries.firstOrNull { (mediaType, name) ->
        mediaType?.startsWith("audio", ignoreCase = true) == true || FileUtils.isAudioFile(name)
    }?.second
    val imageNames = mediaEntries
        .filter { (mediaType, name) ->
            mediaType?.startsWith("image", ignoreCase = true) == true || FileUtils.isImageFile(name)
        }
        .map { it.second }
        .takeIf { it.isNotEmpty() }
        ?.joinToString(",")
    return audioName to imageNames
}

private fun LeadAnswer.toSavedQuestionAnswer(): SavedQuestionAnswer? {
    val parsedAnswers = parseAnswerList(answer)
    if (questionId.isNullOrEmpty() && question.isNullOrEmpty() && parsedAnswers.isEmpty()) {
        return null
    }
    return SavedQuestionAnswer(
        questionId = questionId,
        question = question,
        answer = parsedAnswers,
    )
}

private fun parseAnswerList(element: JsonElement?): List<String> {
    if (element == null || element.isJsonNull) return emptyList()
    return when {
        element.isJsonArray -> element.asJsonArray
            .mapNotNull { if (!it.isJsonNull) it.asString?.trim() else null }
            .filter { it.isNotEmpty() }
        element.isJsonPrimitive -> {
            val raw = element.asString?.trim().orEmpty()
            if (raw.isEmpty()) emptyList() else listOf(raw)
        }
        else -> emptyList()
    }
}

fun EvaAppointmentDetail.toAppointmentEntity(): EvaLeadAppointment {
    val fullName = listOfNotNull(lead?.firstName, lead?.lastName)
        .joinToString(" ")
        .trim()

    val parsedTimestamp = parseAppointmentTimestamp(startDate, startTime, timezone)

    return EvaLeadAppointment(
        appointmentId = id,
        appointmentLocalId = uniqueId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
        serverId = uniqueId,
        userName = fullName,
        userEmail = email ?: lead?.email,
        companyName = lead?.companyName,
        appointmentDate = startDate,
        appointmentTime = startTime,
        title = title,
        subject = subject ?: title,
        appointmentMode = meetingType,
        timestamp = parsedTimestamp,
        location = location,
        endAt = endAt,
        durationMinutes = durationMinutes,
        timezone = timezone,
        meetingResource = meetingResource,
        meetingLink = meetingLink,
        notes = notes,
        status = status,
        cancelledAt = cancelledAt,
        leadUniqueId = lead?.uniqueId,
        assignedToStaffId = assignedTo?.staffId,
        assignedToName = assignedTo?.name,
        bookedByStaffId = bookedBy?.staffId,
        bookedByName = bookedBy?.name,
        bookedByDeviceName = bookedBy?.deviceName,
        isDelete = !cancelledAt.isNullOrEmpty() || status.equals("cancelled", ignoreCase = true),
        isSync = 1,
    )
}

private fun parseAppointmentTimestamp(
    startDate: String?,
    startTime: String?,
    timezone: String?,
): Long? {
    if (startDate.isNullOrBlank() || startTime.isNullOrBlank()) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(timezone?.takeIf { it.isNotBlank() } ?: "UTC")
        }
        sdf.parse("$startDate $startTime")?.time
    } catch (_: Exception) {
        null
    }
}

fun EvaLeadData.toAddLeadRequest(
    uploadedRecordings: List<LeadRecording>? = null,
): EvaLeadsDetail {
    return EvaLeadsDetail(
        source = leadSource?.ifBlank { null } ?: "manual",
        tag = tag?.ifBlank { null },
        firstName = firstName,
        lastName = lastName,
        email = email,
        phone = phone,
        companyName = companyName,
        jobTitle = designation,
        website = fieldDetail?.get("website")?.ifBlank { null },
        notes = notes,
        capturedAt = captureAt,
        quickNotes = quickNoteJson?.toLeadQuickNoteRequestList(),
        answers = answerJson?.toLeadAnswerRequestList(),
        recordings = uploadedRecordings?.takeIf { it.isNotEmpty() },
    )
}

private fun List<LeadQuickNote>.toLeadQuickNoteRequestList(): List<LeadQuickNote>? {
    return mapNotNull { note ->
        val id = note.id?.ifBlank { null }
        val text = note.text?.ifBlank { null } ?: note.label?.ifBlank { null }
        if (id == null && text == null) return@mapNotNull null
        LeadQuickNote(id = id, text = if (id == null || id == "qn_4") text else null)
    }.ifEmpty { null }
}

private fun List<SavedQuestionAnswer>.toLeadAnswerRequestList(): List<LeadAnswer>? {
    return mapNotNull { saved ->
        val questionId = saved.questionId?.ifBlank { null } ?: return@mapNotNull null
        val answerText = saved.answer
            .mapNotNull { it.trim().ifBlank { null } }
            .joinToString(", ")
            .ifBlank { null } ?: return@mapNotNull null
        LeadAnswer(questionId = questionId, text = answerText)
    }.ifEmpty { null }
}