package com.eva.lead.capture.domain.model

import com.google.gson.annotations.SerializedName

data class LeadFormData(
    @SerializedName("capture_methods")
    var captureMethods: List<CaptureMethod>? = null,

    @SerializedName("audio_recording")
    var audioRecording: AudioRecording? = null,

    @SerializedName("tags")
    var tags: List<LeadTag>? = null,

    @SerializedName("fields")
    var fields: List<LeadFormField>? = null,

    @SerializedName("quick_notes")
    var quickNotes: List<QuickNote>? = null,

    @SerializedName("questions")
    var questions: List<LeadQuestion>? = null
)

data class CaptureMethod(
    @SerializedName("key")
    var key: String? = null,

    @SerializedName("label")
    var label: String? = null,

    @SerializedName("enabled")
    var enabled: Boolean? = null,

    @SerializedName("order")
    var order: Int? = null
)

data class AudioRecording(
    @SerializedName("enabled")
    var enabled: Boolean? = null,

    @SerializedName("max_duration_seconds")
    var maxDurationSeconds: Int? = null,

    @SerializedName("format")
    var format: String? = null
)

data class LeadTag(
    @SerializedName("key")
    var key: String? = null,

    @SerializedName("label")
    var label: String? = null
)

data class LeadFormField(
    @SerializedName("key")
    var key: String? = null,

    @SerializedName("label")
    var label: String? = null,

    @SerializedName("type")
    var type: String? = null,

    @SerializedName("required")
    var required: Boolean? = null,

    @SerializedName("max_length")
    var maxLength: Int? = null,

    @SerializedName("section")
    var section: String? = null
)

data class QuickNote(
    @SerializedName("id")
    var id: String? = null,

    @SerializedName("label")
    var label: String? = null,

    @SerializedName("is_system")
    var isSystem: Boolean? = null,

    @SerializedName("order")
    var order: Int? = null
)

data class LeadQuestion(
    @SerializedName("id")
    var id: String? = null,

    @SerializedName("order")
    var order: Int? = null,

    @SerializedName("text")
    var text: String? = null,

    @SerializedName("type")
    var type: String? = null,

    @SerializedName("required")
    var required: Boolean? = null,

    @SerializedName("enabled")
    var enabled: Boolean? = null,

    @SerializedName("options")
    var options: List<QuestionOption>? = null
)

data class QuestionOption(
    @SerializedName("id")
    var id: String? = null,

    @SerializedName("label")
    var label: String? = null
)