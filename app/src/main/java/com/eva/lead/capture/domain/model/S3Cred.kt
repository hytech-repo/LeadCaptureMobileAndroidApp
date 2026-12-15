package com.eva.lead.capture.domain.model

import com.google.gson.annotations.SerializedName

data class CredS3Request(
    @SerializedName("email")
    val email: String
)

data class CredS3Response(
    @SerializedName("data")
    val data: String,
    @SerializedName("paths")
    val paths: S3StoragePath?,
)

data class S3StoragePath(
    @SerializedName("lead_audio")
    var leadAudio: String? = null,
    @SerializedName("lead_images")
    var leadImages: String? = null,
    @SerializedName("avatars")
    var avatars: String? = null,
    @SerializedName("exhibitor_logo")
    var exhibitorLogo: String? = null,
    @SerializedName("event_logo")
    var eventLogo: String? = null,
    @SerializedName("event_banner")
    var eventBanner: String? = null,
    @SerializedName("booth_logo")
    var boothLogo: String? = null,
    @SerializedName("booth_banner")
    var boothBanner: String? = null,
    @SerializedName("booth_video")
    var boothVideo: String? = null,
)

data class S3ConfigModel(
    @SerializedName("key")
    val key: String,
    @SerializedName("secret")
    val secret: String,
    @SerializedName("region")
    val region: String,
    @SerializedName("bucket")
    val bucket: String,
    @SerializedName("CDN_CloudFrontUrl")
    val cloudFrontUrl: String,
)