package com.eva.lead.capture.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import com.eva.lead.capture.data.local.AppDatabase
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
import com.eva.lead.capture.domain.repository.AppDbRepository
import kotlinx.coroutines.flow.Flow

class AppDbRepositoryImpl(appDatabase: AppDatabase) : AppDbRepository {

    private val dao = appDatabase.appDao()

    override fun getAllExhibitors(): Flow<List<Exhibitor>> = dao.getAllExhibitors()

    override fun getExhibitorById(id: String): Flow<Exhibitor?> = dao.getExhibitorById(id)

    override fun getExhibitorByLicenseCode(licenseCode: String): Flow<Exhibitor?> =
        dao.getExhibitorByLicenseCode(licenseCode)

    override suspend fun insertExhibitor(exhibitor: Exhibitor) = dao.insertExhibitor(exhibitor)

    override suspend fun updateExhibitor(exhibitor: Exhibitor) = dao.updateExhibitor(exhibitor)

    override suspend fun insertLeadForm(leadForm: EvaLeadForm): Long = dao.insertLeadForm(leadForm)

    override fun getLeadForm(): Flow<EvaLeadForm?> = dao.getLeadForm()

    override suspend fun insertLead(lead: EvaLeadData): Long = dao.insertLead(lead)

    override suspend fun updateLead(lead: EvaLeadData): Int = dao.updateLead(lead)

    override fun getLeadById(leadId: String): Flow<EvaLeadData?> = dao.getLeadById(leadId)

    override fun getLeadByLocalId(leadLocalId: String): Flow<EvaLeadData?> =
        dao.getLeadByLocalId(leadLocalId)

    override fun getAllLeads(): Flow<List<EvaLeadData>?> = dao.getAllLeadData()

    override fun getLeadCount(): Flow<Int> = dao.getLeadCount()

    override fun getLeadTagCounts(): Flow<List<LeadTagCount>> = dao.getLeadTagCounts()

    override fun getLeadDailyCounts(): Flow<List<LeadDayCount>> = dao.getLeadDailyCounts()

    override fun getLeadSummaries(): Flow<List<LeadSummary>> = dao.getLeadSummaries()

    override suspend fun getLeadSummaryByLocalId(leadLocalId: String): LeadSummary? =
        dao.getLeadSummaryByLocalId(leadLocalId)

    override fun getUnsyncedLeads(): Flow<List<EvaLeadData>> = dao.getUnsyncedLeads()

    override fun getUnsyncedAppointments(): Flow<List<EvaLeadAppointment>> = dao.getUnsyncedAppointments()

    override suspend fun insertAppointment(appointment: EvaLeadAppointment): Long = dao.insertAppointment(appointment)

    override suspend fun updateAppointment(appointment: EvaLeadAppointment): Int = dao.updateAppoinment(appointment)

    override fun getAllApointments(): Flow<List<EvaLeadAppointment>?> = dao.getAllAppointments()

    override fun getAppointmentByLocalId(localId: String): Flow<EvaLeadAppointment?> =
        dao.getAppointmentByLocalId(localId)

    override suspend fun insertQuestionInfo(questionInfo: QuestionInfo): Long =
        dao.insertQuestionInfo(questionInfo)

    override suspend fun updateQuestionInfo(questionInfo: QuestionInfo) =
        dao.updateQuestionInfo(questionInfo)

    override suspend fun insertQuestionInfos(questionInfo: List<QuestionInfo>): List<Long> =
        dao.insertQuestionInfos(questionInfo)

    override fun getQuestionsWithOptions(type: String): Flow<List<QuestionInfo>?> =
        dao.getQuestionsWithOptions(type)

    override fun getActiveQuestions(type: String): Flow<List<QuestionInfo>?> =
        dao.getActiveQuestions(type)

    override suspend fun insertQuickNoteOption(note: QuickNote): Long =
        dao.insertQuickNoteOption(note)

    override suspend fun insertQuickNoteOptionList(note: List<QuickNote>): List<Long> =
        dao.insertQuickNoteOptionList(note)

    override suspend fun updateQuickNote(note: QuickNote): Int = dao.updateQuickNote(note)

    override suspend fun deleteQuickNote(note: QuickNote): Int = dao.deleteQuickNote(note)

    override fun getQuickNoteList(): Flow<List<QuickNote>?> = dao.getQuickNoteList()

    override fun getActiveQuickNotes(): Flow<List<QuickNote>?> = dao.getActiveQuickNotes()

    override suspend fun insertMediaFile(media: LeadAudioRecording): Long =
        dao.insertMediaFile(media)

    override fun getAllRecording(): Flow<List<LeadAudioRecording>> = dao.getAllRecording()

    override fun getRecordingById(id: String): Flow<LeadAudioRecording?> = dao.getRecordingById(id)

    override suspend fun getRecordingByFilePath(filePath: String): LeadAudioRecording? =
        dao.getRecordingByFilePath(filePath)

    override suspend fun updateRecordingTranscript(
        filePath: String,
        transcript: String,
        summary: String,
    ) = dao.updateRecordingTranscript(filePath, transcript, summary)

    override suspend fun updateRecordingAssignment(
        oldFilePath: String,
        newFilePath: String,
        type: String,
    ): Int = dao.updateRecordingAssignment(oldFilePath, newFilePath, type)

    override suspend fun insertDevice(device: DeviceInfo): Long = dao.insertDevice(device)

    override fun getAllDevices(): Flow<List<DeviceInfo>?> = dao.getAllDevices()
    override suspend fun executeRawQuery(query: String): Long {
        val rawQuery = SimpleSQLiteQuery(query)
        return dao.executeRawQuery(rawQuery)
    }

}