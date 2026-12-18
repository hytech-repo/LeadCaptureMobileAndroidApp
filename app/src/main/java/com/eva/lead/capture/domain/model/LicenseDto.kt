package com.eva.lead.capture.domain.model

import android.os.Parcelable
import com.google.gson.annotations.SerializedName
import kotlinx.parcelize.Parcelize

data class LicenseCodeRequest(
    val code: String,
    val method: String
)

data class LicenseRecoverRequest(
    @SerializedName("email")
    val email: String
)

data class LicenseActivateRequest(
    @SerializedName("activation_ticket")
    var activationTicket: String? = null,

    @SerializedName("device_uuid")
    var deviceUUID: String? = null,

    @SerializedName("device_name")
    var deviceName: String? = null,

    @SerializedName("device_info")
    var deviceInfo: String? = null
)

@Parcelize
data class LicenseVerificationData(
    @SerializedName("activation_ticket")
    var activationTicket: String? = null,

    @SerializedName("ticket_expires_at")
    var ticketExpiresAt: String? = null,

    @SerializedName("staff")
    var staff: Staff? = null,

    @SerializedName("exhibitor")
    var exhibitor: Exhibitor? = null,

    @SerializedName("booth")
    var booth: Booth? = null,

    @SerializedName("event")
    var event: Event? = null,

    @SerializedName("license")
    var license: License? = null,

    @SerializedName("notice")
    var notice: String? = null
): Parcelable

@Parcelize
data class LicenseActivationData(
    @SerializedName("session")
    var session: Session? = null,

    @SerializedName("staff")
    var staff: Staff? = null,

    @SerializedName("license")
    var license: License? = null,

    @SerializedName("exhibitor")
    var exhibitor: Exhibitor? = null,

    @SerializedName("booth")
    var booth: Booth? = null,

    @SerializedName("event")
    var event: Event? = null,

    @SerializedName("permissions")
    var permissions: List<String>? = null
): Parcelable

@Parcelize
data class License(
    @SerializedName("id")
    var id: Int? = null,

    @SerializedName("unique_code")
    var uniqueCode: String? = null,

    @SerializedName("code_last4")
    var codeLast4: String? = null,

    @SerializedName("type")
    var type: String? = null,

    @SerializedName("status")
    var status: String? = null,

    @SerializedName("valid_from")
    var validFrom: String? = null,

    @SerializedName("valid_to")
    var validTo: String? = null
): Parcelable