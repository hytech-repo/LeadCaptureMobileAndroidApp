package com.eva.lead.capture.domain.model

import android.os.Parcelable
import com.google.gson.annotations.SerializedName
import kotlinx.parcelize.Parcelize

@Parcelize
data class Event(
    @SerializedName("id")
    var id: Int? = null,

    @SerializedName("unique_id")
    var uniqueId: String? = null,

    @SerializedName("external_id")
    var externalId: String? = null,

    @SerializedName("event_title")
    var eventTitle: String? = null,

    @SerializedName("description")
    var description: String? = null,

    @SerializedName("starts_at")
    var startDate: String? = null,

    @SerializedName("ends_at")
    var endDate: String? = null,

    @SerializedName("timezone")
    var timezone: EventTimezone? = null,

    @SerializedName("logo")
    var logo: String? = null,

    @SerializedName("banner_image")
    var bannerImage: String? = null,

    @SerializedName("venue_name")
    var venueName: String? = null,

    @SerializedName("street")
    var street: String? = null,

    @SerializedName("city")
    var city: String? = null,

    @SerializedName("state")
    var state: String? = null,

    @SerializedName("facebook")
    var facebook: String? = null,

    @SerializedName("twitter")
    var twitter: String? = null,

    @SerializedName("linkedin")
    var linkedin: String? = null,

    @SerializedName("youtube")
    var youtube: String? = null,

    @SerializedName("source_type")
    var sourceType: Int? = null,

    @SerializedName("status")
    var status: Int? = null,

    @SerializedName("organization_id")
    var orgId: Int? = null,

    @SerializedName("created_at")
    var createdAt: String? = null,

    @SerializedName("updated_at")
    var updatedAt: String? = null
): Parcelable

@Parcelize
data class EventTimezone(
    @SerializedName("id")
    var id: Int? = null,

    @SerializedName("name")
    var name: String? = null,

    @SerializedName("display_name")
    var displayName: String? = null,

    @SerializedName("abbrev")
    var abbrev: String? = null,

    @SerializedName("tz")
    var tz: String? = null,

    @SerializedName("offset_seconds")
    var offsetSeconds: Int? = null,

    @SerializedName("offset_label")
    var offsetLabel: String? = null,

    @SerializedName("status")
    var status: Int? = null,

    @SerializedName("created_at")
    var createdAt: String? = null,

    @SerializedName("updated_at")
    var updatedAt: String? = null
): Parcelable

@Parcelize
data class Staff(
    @SerializedName("id")
    var id: Int? = null,

    @SerializedName("unique_id")
    var uniqueId: String? = null,

    @SerializedName("first_name")
    var firstName: String? = null,

    @SerializedName("last_name")
    var lastName: String? = null,

    @SerializedName("email")
    var email: String? = null
): Parcelable

@Parcelize
data class Exhibitor(
    @SerializedName("id")
    var id: Int? = null,

    @SerializedName("unique_id")
    var uniqueId: String? = null,

    @SerializedName("exhibitor_title")
    var exhibitorTitle: String? = null,

    @SerializedName("logo")
    var logo: String? = null,

    @SerializedName("status")
    var status: Int? = null,

    @SerializedName("event_id")
    var eventId: Int? = null,

    @SerializedName("organization_id")
    var orgId: Int? = null
): Parcelable

@Parcelize
data class Booth(
    @SerializedName("id")
    var id: Int? = null,

    @SerializedName("unique_id")
    var uniqueId: String? = null,

    @SerializedName("booth_number")
    var boothNumber: String? = null,

    @SerializedName("booth_name")
    var boothName: String? = null,

    @SerializedName("booth_description")
    var boothDescription: String? = null,

    @SerializedName("booth_tags")
    var boothTags: String? = null,

    @SerializedName("logo")
    var logo: String? = null,

    @SerializedName("banner")
    var banner: String? = null,

    @SerializedName("status")
    var status: Int? = null,

    @SerializedName("video_file")
    var videoFile: String? = null,

    @SerializedName("video_url")
    var videoUrl: String? = null,

    @SerializedName("video_type")
    var videoType: String? = null,

    @SerializedName("exhibitor_id")
    var exhibitorId: Int? = null,

    @SerializedName("event_id")
    var eventId: Int? = null,

    @SerializedName("organization_id")
    var orgId: Int? = null
): Parcelable

@Parcelize
data class Session(
    @SerializedName("access_token")
    var accessToken: String? = null,

    @SerializedName("token_type")
    var tokenType: String? = null,

    @SerializedName("expires_in")
    var expiresIn: Long? = null,

    @SerializedName("refresh_token")
    var refreshToken: String? = null
): Parcelable
