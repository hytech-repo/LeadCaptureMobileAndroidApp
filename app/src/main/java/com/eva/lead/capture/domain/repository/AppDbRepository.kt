package com.eva.lead.capture.domain.repository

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

interface AppDbRepository {

    fun getAllExhibitors(): Flow<List<Exhibitor>>

    fun getExhibitorById(id: String): Flow<Exhibitor?>

    fun getExhibitorByLicenseCode(licenseCode: String): Flow<Exhibitor?>

    suspend fun insertExhibitor(user: Exhibitor): Long

    suspend fun updateExhibitor(user: Exhibitor)

    suspend fun insertLeadForm(leadForm: EvaLeadForm): Long

    fun getLeadForm(): Flow<EvaLeadForm?>

    suspend fun insertLead(lead: EvaLeadData): Long
    suspend fun updateLead(lead: EvaLeadData): Int

    fun getLeadById(leadId: String): Flow<EvaLeadData?>

    fun getLeadByLocalId(leadLocalId: String): Flow<EvaLeadData?>

    fun getAllLeads(): Flow<List<EvaLeadData>?>

    fun getLeadCount(): Flow<Int>

    fun getLeadTagCounts(): Flow<List<LeadTagCount>>

    fun getLeadDailyCounts(): Flow<List<LeadDayCount>>

    fun getLeadSummaries(): Flow<List<LeadSummary>>

    suspend fun getLeadSummaryByLocalId(leadLocalId: String): LeadSummary?

    fun getUnsyncedLeads(): Flow<List<EvaLeadData>>

    fun getUnsyncedAppointments(): Flow<List<EvaLeadAppointment>>

    suspend fun insertAppointment(appointment: EvaLeadAppointment): Long

    suspend fun updateAppointment(appointment: EvaLeadAppointment): Int

    fun getAllApointments(): Flow<List<EvaLeadAppointment>?>

    fun getAppointmentByLocalId(localId: String): Flow<EvaLeadAppointment?>

    suspend fun insertQuestionInfo(questionInfo: QuestionInfo): Long

    suspend fun updateQuestionInfo(questionInfo: QuestionInfo)

    suspend fun insertQuestionInfos(questionInfo: List<QuestionInfo>): List<Long>

    fun getQuestionsWithOptions(type: String): Flow<List<QuestionInfo>?>
    fun getActiveQuestions(type: String): Flow<List<QuestionInfo>?>

    suspend fun insertQuickNoteOption(note: QuickNote): Long

    suspend fun insertQuickNoteOptionList(note: List<QuickNote>): List<Long>

    suspend fun updateQuickNote(note: QuickNote): Int

    suspend fun deleteQuickNote(note: QuickNote): Int

    fun getQuickNoteList(): Flow<List<QuickNote>?>

    fun getActiveQuickNotes(): Flow<List<QuickNote>?>

    suspend fun insertMediaFile(media: LeadAudioRecording): Long

    fun getAllRecording(): Flow<List<LeadAudioRecording>>

    fun getRecordingById(id: String): Flow<LeadAudioRecording?>

    suspend fun getRecordingByFilePath(filePath: String): LeadAudioRecording?

    suspend fun updateRecordingTranscript(filePath: String, transcript: String, summary: String)

    suspend fun updateRecordingAssignment(oldFilePath: String, newFilePath: String, type: String): Int

    suspend fun insertDevice(device: DeviceInfo): Long

    fun getAllDevices(): Flow<List<DeviceInfo>?>

//    suspend fun deleteUser(user: User)

    suspend fun executeRawQuery(query: String): Long

}