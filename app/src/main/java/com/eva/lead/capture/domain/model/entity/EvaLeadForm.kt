package com.eva.lead.capture.domain.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.eva.lead.capture.domain.model.LeadFormData

@Entity(tableName = "lead_form")
data class EvaLeadForm(
    @PrimaryKey
    var id: Int = 1,
    @ColumnInfo("leadForm")
    var leadForm: LeadFormData? = null,
)