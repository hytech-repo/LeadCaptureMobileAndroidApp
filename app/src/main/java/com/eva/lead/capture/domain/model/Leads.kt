package com.eva.lead.capture.domain.model

import android.os.Parcelable
import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import kotlinx.parcelize.Parcelize

data class EvaLeadsData(
    @SerializedName("leads")
    var leads: List<EvaLeadsDetail>? = null,

    @SerializedName("pagination")
    var pagination: LeadsPagination? = null
)

data class EvaLeadsDetail(
    @SerializedName("id")
    var id: Int? = null,

    @SerializedName("unique_id")
    var uniqueId: String? = null,

    @SerializedName("first_name")
    var firstName: String? = null,

    @SerializedName("last_name")
    var lastName: String? = null,

    @SerializedName("email")
    var email: String? = null,

    @SerializedName("phone")
    var phone: String? = null,

    @SerializedName("job_title")
    var jobTitle: String? = null,

    @SerializedName("company_name")
    var companyName: String? = null,

    @SerializedName("website")
    var website: String? = null,

    @SerializedName("tag")
    var tag: String? = null,

    @SerializedName("source")
    var source: String? = null,

    @SerializedName("has_recording")
    var hasRecording: Boolean? = null,

    @SerializedName("recordings")
    var recordings: List<LeadRecording>? = null,

    @SerializedName("has_appointment")
    var hasAppointment: Boolean? = null,

    @SerializedName("appointment")
    var appointment: LeadAppointment? = null,

    @SerializedName("quick_notes")
    var quickNotes: List<LeadQuickNote>? = null,

    @SerializedName("notes")
    var notes: String? = null,

    @SerializedName("answers")
    var answers: List<LeadAnswer>? = null,

    @SerializedName("captured_at")
    var capturedAt: String? = null,

    @SerializedName("captured_by")
    var capturedBy: LeadCapturedBy? = null,

    @SerializedName("version")
    var version: Long? = null,

    @SerializedName("updated_at")
    var updatedAt: String? = null
)

data class LeadRecording(
    @SerializedName("url")
    var url: String? = null,

    @SerializedName("media_type")
    var mediaType: String? = null,

    @SerializedName("duration")
    var duration: Int? = null,

    @SerializedName("file_size")
    var fileSize: Long? = null,

    @SerializedName("original_name")
    var originalName: String? = null
)

data class LeadAppointment(
    @SerializedName("id")
    var id: Int? = null
)

@Parcelize
data class LeadQuickNote(
    @SerializedName("id")
    var id: String? = null,

    @SerializedName("label")
    var label: String? = null,

    @SerializedName("text")
    var text: String? = null
) : Parcelable

data class LeadAnswer(
    @SerializedName("question_id")
    var questionId: String? = null,

    @SerializedName("question_api_name")
    var questionApiName: String? = null,

    @SerializedName("question")
    var question: String? = null,

    @SerializedName("type")
    var type: String? = null,

    @SerializedName("answer")
    var answer: JsonElement? = null,

    @SerializedName("text")
    var text: String? = null
)

@Parcelize
data class SavedQuestionAnswer(
    @SerializedName("question_id")
    var questionId: String? = null,

    @SerializedName("question")
    var question: String? = null,

    @SerializedName("answer")
    var answer: List<String> = emptyList()
) : Parcelable

data class LeadCapturedBy(
    @SerializedName("staff_id")
    var staffId: String? = null,

    @SerializedName("name")
    var name: String? = null
)

data class LeadsPagination(
    @SerializedName("page")
    var page: String? = null,

    @SerializedName("limit")
    var limit: String? = null,

    @SerializedName("total_items")
    var totalItems: Int? = null,

    @SerializedName("total_pages")
    var totalPages: Int? = null,

    @SerializedName("is_completed")
    var isCompleted: Boolean? = null,

    @SerializedName("last_sync_timestamp")
    var lastSyncTimestamp: String? = null
)