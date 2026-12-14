package com.eva.lead.capture.domain.mapper

import com.eva.lead.capture.domain.model.EvaLeadsDetail
import com.eva.lead.capture.domain.model.LeadAnswer
import com.eva.lead.capture.domain.model.SavedQuestionAnswer
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.google.gson.Gson
import com.google.gson.JsonElement

private val mapperGson = Gson()

fun EvaLeadsDetail.toLeadEntity(): EvaLeadData {
    val fieldMap = linkedMapOf<String, String>().apply {
        firstName?.takeIf { it.isNotEmpty() }?.let { put("first_name", it) }
        lastName?.takeIf { it.isNotEmpty() }?.let { put("last_name", it) }
        email?.takeIf { it.isNotEmpty() }?.let { put("email", it) }
        phone?.takeIf { it.isNotEmpty() }?.let { put("phone_number", it) }
        companyName?.takeIf { it.isNotEmpty() }?.let { put("company_name", it) }
        jobTitle?.takeIf { it.isNotEmpty() }?.let { put("job_title", it) }
//        notes?.takeIf { it.isNotEmpty() }?.let { put("notes", it) }
    }

    val fieldDetailJson = if (fieldMap.isNotEmpty()) mapperGson.toJson(fieldMap) else null
    val quickNoteJson = quickNotes?.takeIf { it.isNotEmpty() }?.let { mapperGson.toJson(it) }
    val savedAnswers = answers?.mapNotNull { it.toSavedQuestionAnswer() }
    val answerJson = savedAnswers?.takeIf { it.isNotEmpty() }?.let { mapperGson.toJson(it) }

    return EvaLeadData(
        leadId = id,
        leadUniqueId = uniqueId ?: "",
        leadLocalId = uniqueId?: "",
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
        capturedBy = capturedBy?.name,
        createdAt = capturedAt,
        updatedAt = updatedAt,
        fieldDetail = fieldDetailJson,
        quickNoteJson = quickNoteJson,
        answerJson = answerJson,
    )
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