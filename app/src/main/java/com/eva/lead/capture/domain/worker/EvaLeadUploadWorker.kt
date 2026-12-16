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
import com.eva.lead.capture.domain.model.EvaLeadsDetail
import com.eva.lead.capture.domain.model.LeadRecording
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
    private val prefManager = PrefManagerImpl(mContext)
    private val s3Manager = S3Manager.getInstance(mContext)
    private val log = AppLogger(mContext)

    override suspend fun doWork(): Result {
        val token = prefManager.get(AppConstants.USER_TOKEN, "")
        if (token.isBlank()) return Result.success()

        RetrofitClient.setAuthTokenProvider {
            prefManager.get(AppConstants.USER_TOKEN, "")
        }

        val unsyncedLeads = appDatabase.appDao().getUnsyncedLeads().firstOrNull().orEmpty()
        if (unsyncedLeads.isEmpty()) return Result.success()

        if (!ensureS3Configured(token)) {
            log.d("LeadUploadWorker", "S3 configuration failed, retrying later")
            return Result.retry()
        }

        var hasFailure = false
        for (lead in unsyncedLeads) {
            if (!uploadSingleLead(lead)) {
                hasFailure = true
            }
        }

        return if (hasFailure) Result.retry() else Result.success()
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

        return when (val result = authRepo.addLead(request)) {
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
        val dbDuration = appDatabase.appDao().getRecordingByFilePath(audioFile.absolutePath)?.duration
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
        lead.leadUniqueId = serverLead?.uniqueId?.takeIf { it.isNotBlank() } ?: lead.leadUniqueId
        lead.isSync = 1
        appDatabase.appDao().updateLead(lead)
        log.d("LeadUploadWorker", "Lead synced: localId=${lead.leadLocalId}, uniqueId=${lead.leadUniqueId}")
    }
}
