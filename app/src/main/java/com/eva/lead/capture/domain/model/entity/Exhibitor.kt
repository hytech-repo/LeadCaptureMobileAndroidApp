package com.eva.lead.capture.domain.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "exhibitor",
    primaryKeys = ["license_unique_code", "user_unique_id", "exhibitor_unique_id"],
    indices = [Index(
        value = ["license_unique_code", "user_unique_id", "exhibitor_unique_id"],
        unique = true
    )]
)
data class Exhibitor(
//    @PrimaryKey(autoGenerate = false)
    var id: Int? = null,

    // License Detail
    @ColumnInfo("license_code")
    var licenseCode: String? = null,
    @ColumnInfo("license_id")
    val licenseId: Int? = null,
    @ColumnInfo("license_unique_code")
    var licenseUniqueCode: String = "",
    @ColumnInfo("license_last4")
    var licenseLast4: String? = null,
    @ColumnInfo("license_type")
    var licenseType: String? = null,
    @ColumnInfo("license_status")
    var licenseStatus: String? = null,
    @ColumnInfo("valid_from")
    var validFrom: String? = null,
    @ColumnInfo("valid_to")
    var validTo: String? = null,

    // Staff User detail
    @ColumnInfo("user_id")
    var userId: Int? = null,
    @ColumnInfo("user_unique_id")
    var userUniqueId: String = "",
    @ColumnInfo("firstName")
    var userFirstName: String? = null,
    @ColumnInfo("lastName")
    var userLastName: String? = null,
    @ColumnInfo("email")
    var userEmail: String? = null,

    // Exhibitor detail
    @ColumnInfo("exhibitor_Id")
    var exhibitorId: Int? = null,
    @ColumnInfo("exhibitor_unique_id")
    var exhibitorUniqueId: String = "",
    @ColumnInfo("exhibitor_title")
    var exhibitorTitle: String? = null,
    @ColumnInfo("exhibitor_logo")
    var exhibitorLogo: String? = null,
    @ColumnInfo("exhibitor_status")
    var exhibitorStatus: Int? = null,

    // booth details
    @ColumnInfo("booth_Id")
    var boothId: Int? = null,
    @ColumnInfo("booth_unique_id")
    var boothUniqueId: String? = null,
    @ColumnInfo("booth_number")
    var boothNumber: String? = null,
    @ColumnInfo("booth_name")
    var boothName: String? = null,
    @ColumnInfo("booth_description")
    var boothDesc: String? = null,
    @ColumnInfo("booth_tags")
    var boothTags: String? = null,
    @ColumnInfo("booth_logo")
    var boothLogo: String? = null,
    @ColumnInfo("booth_banner")
    var boothBanner: String? = null,
    @ColumnInfo("booth_videoFile")
    var boothVideoFile: String? = null,
    @ColumnInfo("booth_videoUrl")
    var boothVideoUrl: String? = null,
    @ColumnInfo("booth_videoType")
    var boothVideoType: String? = null,
    @ColumnInfo("booth_status")
    var boothStatus: Int? = null,

    // Event Details
    @ColumnInfo("event_Id")
    var eventId: Int? = null,
    @ColumnInfo("event_unique_id")
    var eventUniqueId: String? = null,
    @ColumnInfo("event_title")
    var eventName: String? = null,
    @ColumnInfo("event_description")
    var eventDesc: String? = null,
    @ColumnInfo("event_logo")
    var eventLogo: String? = null,
    @ColumnInfo("event_banner")
    var eventBanner: String? = null,
    @ColumnInfo("event_venue")
    var eventVenue: String? = null,
    @ColumnInfo("event_street")
    var eventStreet: String? = null,
    @ColumnInfo("event_city")
    var eventCity: String? = null,
    @ColumnInfo("event_state")
    var eventState: String? = null,
    @ColumnInfo("event_starts_at")
    var eventStartsAt: String? = null,
    @ColumnInfo("event_ends_at")
    var eventEndsAt: String? = null,
    @ColumnInfo("event_timezone")
    var eventTimeZone: String? = null,
    @ColumnInfo("event_tz_abbr")
    var eventTzAbbr: String? = null,
    @ColumnInfo("event_status")
    var eventStatus: Int? = null,
    @ColumnInfo("permissions")
    var permissions: String? = null
)

