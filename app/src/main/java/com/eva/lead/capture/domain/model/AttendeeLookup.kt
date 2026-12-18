package com.eva.lead.capture.domain.model

import com.google.gson.annotations.SerializedName

data class AttendeeLookupRequest(
    @SerializedName("unique_id")
    val uniqueId: String,
)

data class AttendeeLookupData(
    @SerializedName("attendee")
    val attendee: AttendeeLookupDetail? = null,
)

data class AttendeeLookupDetail(
    @SerializedName("unique_id")
    val uniqueId: String? = null,

    @SerializedName("first_name")
    val firstName: String? = null,

    @SerializedName("last_name")
    val lastName: String? = null,

    @SerializedName("email")
    val email: String? = null,

    @SerializedName("phone")
    val phone: String? = null,

    @SerializedName("company")
    val company: String? = null,

    @SerializedName("job_title")
    val jobTitle: String? = null,

    @SerializedName("registrant_id")
    val registrantId: String? = null,

    @SerializedName("external_id")
    val externalId: String? = null,
)
