package com.eva.lead.capture.domain.model

import androidx.room.ColumnInfo

data class LeadSummary(
    @ColumnInfo(name = "lead_localId")
    val leadLocalId: String = "",
    @ColumnInfo(name = "lead_unique_id")
    val leadUniqueId: String? = null,
    @ColumnInfo(name = "tag")
    val tag: String? = null,
    @ColumnInfo(name = "first_name")
    val firstName: String? = null,
    @ColumnInfo(name = "last_name")
    val lastName: String? = null,
    @ColumnInfo(name = "email")
    val email: String? = null,
    @ColumnInfo(name = "designation")
    val designation: String? = null,
    @ColumnInfo(name = "company_name")
    val companyName: String? = null,
    @ColumnInfo(name = "timestamp")
    val timestamp: Long? = null,
    @ColumnInfo(name = "audio_fileId")
    val audioFilePath: String? = null,
    @ColumnInfo(name = "images")
    val imageFileNames: String? = null,
    @ColumnInfo(name = "is_sync")
    val isSync: Int = 1,
)

data class LeadTagCount(
    @ColumnInfo(name = "tag")
    val tag: String?,
    @ColumnInfo(name = "count")
    val count: Int,
)

data class LeadDayCount(
    @ColumnInfo(name = "day")
    val day: String,
    @ColumnInfo(name = "count")
    val count: Int,
)
