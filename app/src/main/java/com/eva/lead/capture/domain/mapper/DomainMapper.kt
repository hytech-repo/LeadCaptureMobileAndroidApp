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
import com.google.gson.Gson
import com.google.gson.JsonElement
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private val mapperGson = Gson()

fun EvaLeadsDetail.toLeadEntity(): EvaLeadData {
    val (audioFileName, imageFileNames) = recordings.extractMediaNames()

    return EvaLeadData(
        leadId = id,
        leadUniqueId = uniqueId ?: "",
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
        fieldDetail = buildFieldDetailJson(),
        quickNoteJson = quickNotes?.takeIf { it.isNotEmpty() }?.let { mapperGson.toJson(it) },
        answerJson = buildAnswerJson(),
    )
}

private fun EvaLeadsDetail.buildFieldDetailJson(): String? {
    val fieldMap = linkedMapOf<String, String>().apply {
        firstName?.takeIf { it.isNotEmpty() }?.let { put("first_name", it) }
        lastName?.takeIf { it.isNotEmpty() }?.let { put("last_name", it) }
        email?.takeIf { it.isNotEmpty() }?.let { put("email", it) }
        phone?.takeIf { it.isNotEmpty() }?.let { put("phone_number", it) }
        companyName?.takeIf { it.isNotEmpty() }?.let { put("company_name", it) }
        jobTitle?.takeIf { it.isNotEmpty() }?.let { put("job_title", it) }
    }
    return if (fieldMap.isNotEmpty()) mapperGson.toJson(fieldMap) else null
}

private fun EvaLeadsDetail.buildAnswerJson(): String? {
    val savedAnswers = answers?.mapNotNull { it.toSavedQuestionAnswer() }
    return savedAnswers?.takeIf { it.isNotEmpty() }?.let { mapperGson.toJson(it) }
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
    val website = runCatching {
        fieldDetail?.let { JSONObject(it).optString("website").ifBlank { null } }
    }.getOrNull()

    return EvaLeadsDetail(
        source = leadSource?.ifBlank { null } ?: "manual",
        tag = tag?.ifBlank { null },
        firstName = firstName,
        lastName = lastName,
        email = email,
        phone = phone,
        companyName = companyName,
        jobTitle = designation,
        website = website,
        notes = notes,
        capturedAt = captureAt,
        quickNotes = buildQuickNoteList(quickNoteJson),
        answers = buildAnswerList(answerJson),
        recordings = uploadedRecordings?.takeIf { it.isNotEmpty() },
    )
}

private fun buildQuickNoteList(json: String?): List<LeadQuickNote>? {
    if (json.isNullOrBlank()) return null
    val array = runCatching { JSONArray(json) }.getOrNull() ?: return null
    val list = mutableListOf<LeadQuickNote>()
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val id = obj.optString("id").ifBlank { null }
        val text = obj.optString("label").ifBlank { null }
        if (id != null || text != null) {
            list.add(LeadQuickNote(id = id, text = if (id == null || id == "qn_4") text else null))
        }
    }
    return list.ifEmpty { null }
}

private fun buildAnswerList(json: String?): List<LeadAnswer>? {
    if (json.isNullOrBlank()) return null
    val array = runCatching { JSONArray(json) }.getOrNull() ?: return null
    val list = mutableListOf<LeadAnswer>()
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val questionId = obj.optString("question_id").ifBlank { null } ?: continue
        val ansArray = obj.optJSONArray("answer") ?: continue
        val answerText = (0 until ansArray.length())
            .mapNotNull { idx -> ansArray.optString(idx).ifBlank { null } }
            .joinToString(", ")
            .ifBlank { null } ?: continue
        list.add(LeadAnswer(questionId = questionId, text = answerText))
    }
    return list.ifEmpty { null }
}