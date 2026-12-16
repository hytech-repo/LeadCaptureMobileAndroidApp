package com.eva.lead.capture.domain.model.entity

import android.os.Parcelable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.eva.lead.capture.domain.model.LeadQuickNote
import com.eva.lead.capture.domain.model.SavedQuestionAnswer
import kotlinx.parcelize.Parcelize

@Parcelize
@Entity(
    tableName = "lead_data",
    primaryKeys = ["lead_localId"],
    indices = [
        Index(value = ["lead_localId"], unique = true),
        Index(value = ["lead_unique_id"], unique = true)
    ]
)
data class EvaLeadData(
//    @PrimaryKey(autoGenerate = false)
    var id: Int? = null,
    @ColumnInfo("lead_id")
    var leadId: Int? = null,
    @ColumnInfo("lead_localId")
    var leadLocalId: String = "",
    @ColumnInfo("lead_unique_id")
    var leadUniqueId: String? = null,
    @ColumnInfo("tag")
    val tag: String? = null,
    @ColumnInfo("first_name")
    var firstName: String? = null,
    @ColumnInfo("last_name")
    var lastName: String? = null,
    @ColumnInfo("email")
    var email: String? = null,
    @ColumnInfo("phone")
    var phone: String? = null,
    @ColumnInfo("designation")
    var designation: String? = null,
    @ColumnInfo("company_name")
    var companyName: String? = null,
    @ColumnInfo("lead_source")
    var leadSource: String? = null,
    @ColumnInfo("notes")
    var notes: String? = null,
    @ColumnInfo("captured_at")
    var captureAt: String? = null,
    @ColumnInfo("captured_by")
    var capturedBy: String? = null,
    @ColumnInfo("timestamp")
    var timestamp: Long? = null,
    @ColumnInfo("audio_fileId")
    var audioFilePath: String? = null,
    @ColumnInfo("created_at")
    var createdAt: String? = null,
    @ColumnInfo("updated_at")
    var updatedAt: String? = null,
    @ColumnInfo("is_sync", defaultValue = "1")
    var isSync: Int = 1,
    @ColumnInfo("field_detail")
    var fieldDetail: Map<String, String>? = null,
    @ColumnInfo("quick_note_json")
    var quickNoteJson: List<LeadQuickNote>? = null,
    @ColumnInfo("answer_json")
    var answerJson: List<SavedQuestionAnswer>? = null,
    @ColumnInfo("images")
    var imageFileNames: String? = null,


//    @ColumnInfo("additional_info")
//    var additionalInfo: String? = null,
//    @ColumnInfo("quicknote")
//    var quickNote: String? = null,
//    @ColumnInfo("questionAnswer")
//    var questionAnswer: String? = null,
//    @ColumnInfo("is_deleted", defaultValue = "0")
//    var isDeleted: Int = 0,
//    @ColumnInfo("is_sync", defaultValue = "0")
//    var isSync: Int = 0
): Parcelable