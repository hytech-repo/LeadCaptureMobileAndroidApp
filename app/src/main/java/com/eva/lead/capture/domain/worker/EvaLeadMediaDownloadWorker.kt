package com.eva.lead.capture.domain.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.eva.lead.capture.data.local.AppDatabase
import com.eva.lead.capture.domain.model.EvaLeadsDetail
import com.eva.lead.capture.domain.model.LeadRecording
import com.eva.lead.capture.domain.model.entity.LeadAudioRecording
import com.eva.lead.capture.utils.EvaFileDownloader
import com.eva.lead.capture.utils.FileUtils
import com.eva.lead.capture.utils.toTimestamp
import com.google.gson.Gson
import java.io.File

class EvaLeadMediaDownloadWorker(
    private val mContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(mContext, workerParams) {

    private val appDatabase = AppDatabase.getInstance(mContext)
    private val fileDownloader = EvaFileDownloader(mContext)

    override suspend fun doWork(): Result {
        val pendingFile = File(mContext.cacheDir, PENDING_MEDIA_FILE)
        if (!pendingFile.exists()) return Result.success()

        val leads = readPendingLeads(pendingFile)
        leads.forEach { lead ->
            downloadLeadMedia(lead)
        }
        pendingFile.delete()
        return Result.success()
    }

    private fun readPendingLeads(pendingFile: File): List<EvaLeadsDetail> {
        return runCatching {
            val json = pendingFile.readText()
            Gson().fromJson(json, Array<EvaLeadsDetail>::class.java)?.toList().orEmpty()
        }.getOrDefault(emptyList())
    }

    private suspend fun downloadLeadMedia(lead: EvaLeadsDetail) {
        val uniqueId = lead.uniqueId?.takeIf { it.isNotBlank() } ?: return
        val recordings = lead.recordings ?: return
        val leadFolder = FileUtils.getLeadFolder(mContext, uniqueId)

        recordings.forEach { recording ->
            downloadLeadRecording(lead, leadFolder, recording)
        }
    }

    private suspend fun downloadLeadRecording(
        lead: EvaLeadsDetail,
        leadFolder: File,
        recording: LeadRecording,
    ) {
        val fileUrl = recording.url?.takeIf { it.isNotBlank() } ?: return
        val fileName = fileUrl.substringAfterLast("/")
        val localFile = File(leadFolder, fileName).takeIf { it.exists() }
            ?: fileDownloader.downloadFileSync(fileUrl, leadFolder, fileName)
            ?: return

        val isAudio = recording.mediaType?.startsWith("audio", ignoreCase = true) == true ||
            FileUtils.isAudioFile(fileName)
        if (isAudio) {
            saveAudioRecordingToDb(lead, recording, localFile)
        }
    }

    private suspend fun saveAudioRecordingToDb(
        lead: EvaLeadsDetail,
        recording: LeadRecording,
        file: File,
    ) {
        val dao = appDatabase.appDao()
        if (dao.isRecordingExists(file.absolutePath) > 0) return

        val displayName = recording.originalName
            ?.substringBeforeLast(".")
            ?.takeIf { it.isNotBlank() }
            ?: file.nameWithoutExtension
        val recordingDate = lead.capturedAt?.toTimestamp()?.takeIf { it > 0L }
            ?: System.currentTimeMillis()

        dao.insertMediaFile(
            LeadAudioRecording(
                recordingName = displayName,
                fileName = file.name,
                filePath = file.absolutePath,
                type = "lead",
                recordingDate = recordingDate,
                duration = (recording.duration ?: 0).toLong(),
                isSync = 1,
            )
        )
    }

    companion object {
        const val PENDING_MEDIA_FILE = "pending_lead_media.json"
    }
}
