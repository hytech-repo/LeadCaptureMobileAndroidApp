package com.eva.lead.capture.domain.model

import com.google.gson.annotations.SerializedName

data class AppConfigResponse(
    @SerializedName("app_versions")
    val appVersions: AppVersions,

    @SerializedName("support")
    val support: Support,

    @SerializedName("features")
    val features: Features,

    @SerializedName("branding")
    val branding: Branding,

    @SerializedName("legal")
    val legal: Legal
)

data class AppVersions(
    @SerializedName("ios")
    val ios: PlatformVersion,

    @SerializedName("android")
    val android: PlatformVersion
)

data class PlatformVersion(
    @SerializedName("min_supported_version")
    val minSupportedVersion: String,

    @SerializedName("latest_version")
    val latestVersion: String,

    @SerializedName("force_update")
    val forceUpdate: Boolean,

    @SerializedName("store_url")
    val storeUrl: String
)

data class Support(
    @SerializedName("message")
    val message: String,

    @SerializedName("email")
    val email: String
)

data class Features(
    @SerializedName("code_activation")
    val codeActivation: Boolean,

    @SerializedName("qr_activation")
    val qrActivation: Boolean,

    @SerializedName("license_recovery")
    val licenseRecovery: Boolean
)

data class Branding(
    @SerializedName("logo_url")
    val logoUrl: String,

    @SerializedName("primary_color")
    val primaryColor: String,

    @SerializedName("footer_text")
    val footerText: String
)

data class Legal(
    @SerializedName("privacy_url")
    val privacyUrl: String,

    @SerializedName("terms_url")
    val termsUrl: String
)