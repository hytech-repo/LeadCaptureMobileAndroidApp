package com.eva.lead.capture.domain.worker

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.data.local.AppDatabase
import com.eva.lead.capture.data.local.PrefManagerImpl
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.domain.mapper.toAddLeadRequest
import com.eva.lead.capture.domain.mapper.toCreateAppointmentRequest
import com.eva.lead.capture.domain.model.EvaAppointmentDetail
import com.eva.lead.capture.domain.model.EvaLeadsDetail
import com.eva.lead.capture.domain.model.LeadRecording
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.utils.AppLogger
import com.eva.lead.capture.utils.FileUtils
import com.eva.lead.capture.utils.ResultWrapper
import com.eva.lead.capture.utils.S3Manager
import kotlinx.coroutines.flow.firstOrNull
import java.io.File

class EvaLeadUploadWorker(
    private val mContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(mContext, workerParams) {

    private val authRepo = AuthRepositoryImpl(RetrofitClient.apiService)
    private val appDatabase = AppDatabase.getInstance(mContext)
    private val dao = appDatabase.appDao()
    private val prefManager = PrefManagerImpl(mContext)
    private val s3Manager = S3Manager.getInstance(mContext)
    private val log = AppLogger(mContext)

    override suspend fun doWork(): Result {
        val token = prefManager.get(AppConstants.USER_TOKEN, "")
        if (token.isBlank()) return Result.success()

        RetrofitClient.setAuthTokenProvider {
            prefManager.get(AppConstants.USER_TOKEN, "")
        }

        // 1. Always upload unsynced leads first so they receive lead_unique_id from server
        val leadFailure = uploadPendingLeads(token)

        // 2. Upload unsynced appointments once their lead_unique_id is resolved
        val appointmentNeedsRetry = uploadPendingAppointments()

        return if (leadFailure || appointmentNeedsRetry) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    private suspend fun uploadPendingLeads(token: String): Boolean {
        val unsyncedLeads = dao.getUnsyncedLeads().firstOrNull().orEmpty()
        if (unsyncedLeads.isEmpty()) return false

        if (!ensureS3Configured(token)) {
            log.d("LeadUploadWorker", "S3 configuration failed, retrying later")
            return true
        }

        var hasFailure = false
        for (lead in unsyncedLeads) {
            if (!uploadSingleLead(lead)) {
                hasFailure = true
            }
        }
        return hasFailure
    }

    private suspend fun uploadPendingAppointments(): Boolean {
        val unsyncedAppointments = dao.getUnsyncedAppointmentsList()
        if (unsyncedAppointments.isEmpty()) return false

        val staffId = resolveAssignedStaffId()
        var needsRetry = false
        for (appointment in unsyncedAppointments) {
            val leadUniqueId = resolveServerLeadUniqueId(appointment)
            if (leadUniqueId == null) {
                // Lead is not synced yet; wait until lead_unique_id is saved in lead_data
                needsRetry = true
                continue
            }
            if (!uploadSingleAppointment(appointment, leadUniqueId, staffId)) {
                needsRetry = true
            }
        }
        return needsRetry
    }

    private suspend fun resolveServerLeadUniqueId(appointment: EvaLeadAppointment): String? {
        val storedLeadId = appointment.leadId?.takeIf { it.isNotBlank() } ?: return null
        val leadByLocalId = dao.getLeadSummaryByLocalId(storedLeadId)
        if (leadByLocalId != null) {
            val uniqueId = leadByLocalId.leadUniqueId?.takeIf { it.isNotBlank() } ?: return null
            if (uniqueId != storedLeadId) {
                appointment.leadId = uniqueId
                dao.updateAppoinment(appointment)
            }
            return uniqueId
        }
        return if (dao.existsLeadWithUniqueId(storedLeadId) > 0) storedLeadId else null
    }

    private suspend fun resolveAssignedStaffId(): Int? {
        val licenseCode = prefManager.get(AppConstants.LICENSE_CODE, "")
        if (licenseCode.isBlank()) return null
        return dao.getExhibitorByLicenseCode(licenseCode).firstOrNull()?.userId
    }

    private suspend fun uploadSingleAppointment(
        appointment: EvaLeadAppointment,
        leadUniqueId: String,
        staffId: Int?,
    ): Boolean {
        val request = appointment.toCreateAppointmentRequest(staffId)

        return when (val result = authRepo.createLeadAppointment(leadUniqueId, request)) {
            is ResultWrapper.Success -> {
                markAppointmentAsSynced(appointment, result.data?.appointment)
                true
            }
            is ResultWrapper.Error -> {
                log.d(
                    "LeadUploadWorker",
                    "Appointment upload failed for ${appointment.appointmentLocalId}: ${result.exception.message}"
                )
                false
            }
            else -> false
        }
    }

    private suspend fun markAppointmentAsSynced(
        appointment: EvaLeadAppointment,
        serverAppointment: EvaAppointmentDetail?,
    ) {
        appointment.appointmentId = serverAppointment?.id ?: appointment.appointmentId
        appointment.serverId = serverAppointment?.uniqueId?.takeIf { it.isNotBlank() } ?: appointment.serverId
        appointment.status = serverAppointment?.status ?: appointment.status
        appointment.assignedToStaffId = serverAppointment?.assignedTo?.staffId ?: appointment.assignedToStaffId
        appointment.assignedToName = serverAppointment?.assignedTo?.name ?: appointment.assignedToName
        appointment.isSync = 1
        dao.updateAppoinment(appointment)
        log.d(
            "LeadUploadWorker",
            "Appointment synced: localId=${appointment.appointmentLocalId}, serverId=${appointment.serverId}"
        )
    }

    private suspend fun ensureS3Configured(token: String): Boolean {
        if (s3Manager.isConfigured()) return true
        val result = authRepo.getS3Credentials()
        return result is ResultWrapper.Success &&
            result.data != null &&
            s3Manager.configureFromResponse(result.data, token)
    }

    private suspend fun uploadSingleLead(lead: EvaLeadData): Boolean {
        val recordings = uploadLeadMedia(lead) ?: return false
        val request = lead.toAddLeadRequest(recordings)
        val existingUniqueId = lead.leadUniqueId?.takeIf { it.isNotBlank() }

        val result = if (existingUniqueId != null) {
            authRepo.updateLead(existingUniqueId, request)
        } else {
            authRepo.addLead(request)
        }

        return when (result) {
            is ResultWrapper.Success -> {
                markLeadAsSynced(lead, result.data)
                true
            }
            is ResultWrapper.Error -> {
                log.d("LeadUploadWorker", "Lead upload failed for ${lead.leadLocalId}: ${result.exception.message}")
                false
            }
            else -> false
        }
    }

    private suspend fun uploadLeadMedia(lead: EvaLeadData): List<LeadRecording>? {
        val leadFolder = FileUtils.getLeadFolder(mContext, lead.leadLocalId)
        val uploadedRecordings = mutableListOf<LeadRecording>()

        if (!uploadAudioRecording(leadFolder, lead.audioFilePath, uploadedRecordings)) {
            return null
        }
        if (!uploadImageRecordings(leadFolder, lead.imageFileNames, uploadedRecordings)) {
            return null
        }
        return uploadedRecordings
    }

    private suspend fun uploadAudioRecording(
        leadFolder: File,
        audioFilePath: String?,
        outRecordings: MutableList<LeadRecording>,
    ): Boolean {
        val audioFile = resolveLeadFile(leadFolder, audioFilePath) ?: return true
        val audioKey = buildS3Key(s3Manager.getS3StoragePath()?.leadAudio, audioFile.name)
        val uploadedUrl = s3Manager.uploadFileSync(audioFile, audioKey) ?: return false

        outRecordings.add(
            LeadRecording(
                url = uploadedUrl,
                mediaType = "Audio",
                duration = resolveAudioDurationSeconds(audioFile),
                fileSize = audioFile.length(),
                originalName = audioFile.name,
            )
        )
        return true
    }

    private suspend fun uploadImageRecordings(
        leadFolder: File,
        imageFileNames: String?,
        outRecordings: MutableList<LeadRecording>,
    ): Boolean {
        val names = imageFileNames?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        for (name in names) {
            val imageFile = resolveLeadFile(leadFolder, name) ?: continue
            val imageKey = buildS3Key(s3Manager.getS3StoragePath()?.leadImages, imageFile.name)
            val uploadedUrl = s3Manager.uploadFileSync(imageFile, imageKey) ?: return false

            outRecordings.add(
                LeadRecording(
                    url = uploadedUrl,
                    mediaType = "Image",
                    fileSize = imageFile.length(),
                    originalName = imageFile.name,
                )
            )
        }
        return true
    }

    private fun resolveLeadFile(leadFolder: File, pathOrName: String?): File? {
        if (pathOrName.isNullOrBlank()) return null
        val direct = File(pathOrName)
        if (direct.exists()) return direct
        val inFolder = File(leadFolder, pathOrName)
        return inFolder.takeIf { it.exists() }
    }

    private fun buildS3Key(basePath: String?, fileName: String): String {
        val cleanBase = basePath?.trim('/').orEmpty()
        return if (cleanBase.isEmpty()) fileName else "$cleanBase/$fileName"
    }

    private suspend fun resolveAudioDurationSeconds(audioFile: File): Int {
        val dbDuration = dao.getRecordingByFilePath(audioFile.absolutePath)?.duration
        if (dbDuration != null && dbDuration > 0L) return dbDuration.toInt()

        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(audioFile.absolutePath)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                (durationMs / 1000L).toInt()
            } finally {
                retriever.release()
            }
        }.getOrDefault(0)
    }

    private suspend fun markLeadAsSynced(lead: EvaLeadData, serverLead: EvaLeadsDetail?) {
        lead.leadId = serverLead?.id ?: lead.leadId
        val syncedUniqueId = serverLead?.uniqueId?.takeIf { it.isNotBlank() }
        if (syncedUniqueId != null) {
            lead.leadUniqueId = syncedUniqueId
            dao.updateAppointmentsLeadId(lead.leadLocalId, syncedUniqueId)
        }
        lead.isSync = 1
        dao.updateLead(lead)
        log.d("LeadUploadWorker", "Lead synced: localId=${lead.leadLocalId}, uniqueId=${lead.leadUniqueId}")
    }
}
