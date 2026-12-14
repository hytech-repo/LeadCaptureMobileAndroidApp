package com.eva.lead.capture.domain.model

import com.google.gson.annotations.SerializedName

data class AppConfigResponse(
    @SerializedName("app_versions")
    var appVersions: AppVersions? = null,

    @SerializedName("support")
    var support: Support? = null,

    @SerializedName("features")
    var features: Features? = null,

    @SerializedName("branding")
    var branding: Branding? = null,

    @SerializedName("legal")
    var legal: Legal? = null
)

data class AppVersions(
    @SerializedName("ios")
    var ios: PlatformVersion? = null,

    @SerializedName("android")
    var android: PlatformVersion? = null
)

data class PlatformVersion(
    @SerializedName("min_supported_version")
    var minSupportedVersion: String? = null,

    @SerializedName("latest_version")
    var latestVersion: String? = null,

    @SerializedName("force_update")
    var forceUpdate: Boolean? = null,

    @SerializedName("store_url")
    var storeUrl: String? = null
)

data class Support(
    @SerializedName("message")
    var message: String? = null,

    @SerializedName("email")
    var email: String? = null
)

data class Features(
    @SerializedName("code_activation")
    var codeActivation: Boolean = true,

    @SerializedName("qr_activation")
    var qrActivation: Boolean = true,

    @SerializedName("license_recovery")
    var licenseRecovery: Boolean = true
)

data class Branding(
    @SerializedName("logo_url")
    var logoUrl: String? = null,

    @SerializedName("primary_color")
    var primaryColor: String? = null,

    @SerializedName("footer_text")
    var footerText: String? = null
)

data class Legal(
    @SerializedName("privacy_url")
    var privacyUrl: String? = null,

    @SerializedName("terms_url")
    var termsUrl: String? = null
)