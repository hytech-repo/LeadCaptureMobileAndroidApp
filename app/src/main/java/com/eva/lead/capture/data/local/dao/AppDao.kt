package com.eva.lead.capture.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import com.eva.lead.capture.domain.model.LeadDayCount
import com.eva.lead.capture.domain.model.LeadSummary
import com.eva.lead.capture.domain.model.LeadTagCount
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.domain.model.entity.DeviceInfo
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.EvaLeadForm
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.model.entity.LeadAudioRecording
import com.eva.lead.capture.domain.model.entity.QuestionInfo
import com.eva.lead.capture.domain.model.entity.QuickNote
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    @Upsert/*(onConflict = OnConflictStrategy.IGNORE)*/
    suspend fun insertExhibitor(user: Exhibitor): Long

    @Update
    suspend fun updateExhibitor(user: Exhibitor)

    @Query("SELECT * FROM exhibitor ORDER BY id DESC")
    fun getAllExhibitors(): Flow<List<Exhibitor>>

    @Query("SELECT * FROM exhibitor WHERE user_unique_id = :userId")
    fun getExhibitorById(userId: String): Flow<Exhibitor?>

    @Query("SELECT * FROM exhibitor WHERE license_code = :licenseCode")
    fun getExhibitorByLicenseCode(licenseCode: String): Flow<Exhibitor?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeadForm(form: EvaLeadForm): Long

    @Query("SELECT * FROM lead_form LIMIT 1")
    fun getLeadForm(): Flow<EvaLeadForm?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLead(leadData: EvaLeadData): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLeads(leadData: List<EvaLeadData>): List<Long>

    @Update
    suspend fun updateLead(leadData: EvaLeadData): Int

    @Query("SELECT * FROM lead_data ORDER BY id DESC")
    fun getAllLeadData(): Flow<List<EvaLeadData>?>

    @Query("SELECT COUNT(*) FROM lead_data")
    fun getLeadCount(): Flow<Int>

    @Query("SELECT LOWER(tag) AS tag, COUNT(*) AS count FROM lead_data GROUP BY LOWER(tag)")
    fun getLeadTagCounts(): Flow<List<LeadTagCount>>

    @Query(
        """
        SELECT date(timestamp / 1000, 'unixepoch', 'localtime') AS day,
               COUNT(*) AS count
        FROM lead_data
        WHERE timestamp IS NOT NULL AND timestamp > 0
        GROUP BY day
        ORDER BY day ASC
        """
    )
    fun getLeadDailyCounts(): Flow<List<LeadDayCount>>

    @Query(
        """
        SELECT lead_localId, lead_unique_id, tag, first_name, last_name, email,
               designation, company_name, timestamp, audio_fileId, images, is_sync
        FROM lead_data
        ORDER BY lead_id DESC
        """
    )
    fun getLeadSummaries(): Flow<List<LeadSummary>>

    @Query("SELECT * FROM lead_data where lead_id = :leadId")
    fun getLeadById(leadId: String): Flow<EvaLeadData?>

    @Query(
        """
        SELECT lead_localId, lead_unique_id, tag, first_name, last_name, email,
               designation, company_name, timestamp, audio_fileId, images, is_sync
        FROM lead_data
        WHERE lead_localId = :leadLocalId
        LIMIT 1
        """
    )
    suspend fun getLeadSummaryByLocalId(leadLocalId: String): LeadSummary?

    @Query("SELECT * FROM lead_data WHERE lead_localId = :leadLocalId LIMIT 1")
    fun getLeadByLocalId(leadLocalId: String): Flow<EvaLeadData?>

    @Query("SELECT * FROM lead_data WHERE is_sync = 0 ORDER BY timestamp ASC")
    fun getUnsyncedLeads(): Flow<List<EvaLeadData>>

    @Query("SELECT COUNT(*) FROM lead_data WHERE lead_unique_id = :uniqueId")
    suspend fun existsLeadWithUniqueId(uniqueId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAppointment(appointment: EvaLeadAppointment): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppointments(appointments: List<EvaLeadAppointment>): List<Long>

    @Update
    suspend fun updateAppoinment(appointment: EvaLeadAppointment): Int

    @Query("select * from appointments where isDelete='0' ORDER BY rowid DESC")
    fun getAllAppointments(): Flow<List<EvaLeadAppointment>?>

    @Query("SELECT * FROM appointments WHERE appointment_localId = :localId LIMIT 1")
    fun getAppointmentByLocalId(localId: String): Flow<EvaLeadAppointment?>

    @Query("SELECT * FROM appointments WHERE is_sync = 0 ORDER BY timestamp ASC")
    fun getUnsyncedAppointments(): Flow<List<EvaLeadAppointment>>

    @Query("SELECT * FROM appointments WHERE is_sync = 0 ORDER BY timestamp ASC")
    suspend fun getUnsyncedAppointmentsList(): List<EvaLeadAppointment>

    @Query("UPDATE appointments SET lead_id = :leadUniqueId WHERE lead_id = :leadLocalId")
    suspend fun updateAppointmentsLeadId(leadLocalId: String, leadUniqueId: String)

    @Update
    suspend fun updateQuestionInfo(questionInfo: QuestionInfo)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuestionInfo(questionInfo: QuestionInfo): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuestionInfos(questionInfo: List<QuestionInfo>): List<Long>

    @Query("SELECT * FROM question_info WHERE type=:type AND is_deleted = 0")
    fun getQuestionsWithOptions(type: String): Flow<List<QuestionInfo>?>

    @Query("SELECT * FROM question_info WHERE type=:type AND status = 1 AND is_deleted = 0")
    fun getActiveQuestions(type: String): Flow<List<QuestionInfo>?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuickNoteOption(note: QuickNote): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuickNoteOptionList(note: List<QuickNote>): List<Long>

    @Update
    suspend fun updateQuickNote(note: QuickNote): Int

    @Delete
    suspend fun deleteQuickNote(note: QuickNote): Int

    @Query("SELECT * FROM quick_note where is_deleted = 0")
    fun getQuickNoteList(): Flow<List<QuickNote>?>

    @Query("SELECT * FROM quick_note where status = '1' AND is_deleted = 0")
    fun getActiveQuickNotes(): Flow<List<QuickNote>?>

    @Insert
    suspend fun insertMediaFile(media: LeadAudioRecording): Long

    @Query("SELECT COUNT(*) FROM audio_recording WHERE filePath = :filePath")
    suspend fun isRecordingExists(filePath: String): Int

    @Query("SELECT * FROM audio_recording WHERE filePath = :filePath LIMIT 1")
    suspend fun getRecordingByFilePath(filePath: String): LeadAudioRecording?

    @Query("UPDATE audio_recording SET transcript = :transcript, summary = :summary WHERE filePath = :filePath")
    suspend fun updateRecordingTranscript(filePath: String, transcript: String, summary: String)

    @Query("UPDATE audio_recording SET filePath = :newFilePath, type = :type WHERE filePath = :oldFilePath")
    suspend fun updateRecordingAssignment(oldFilePath: String, newFilePath: String, type: String): Int

    @Query("SELECT * FROM audio_recording ORDER BY id DESC")
    fun getAllRecording(): Flow<List<LeadAudioRecording>>

    @Query("SELECT * FROM audio_recording where id = :recordingId")
    fun getRecordingById(recordingId: String): Flow<LeadAudioRecording?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevice(device: DeviceInfo): Long

    @Query("SELECT * FROM device_information ORDER BY id DESC")
    fun getAllDevices(): Flow<List<DeviceInfo>?>

    @RawQuery
    suspend fun executeRawQuery(query: SupportSQLiteQuery): Long

}