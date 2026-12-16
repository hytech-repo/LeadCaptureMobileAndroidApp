package com.eva.lead.capture.domain.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.local.AppDatabase
import com.eva.lead.capture.data.local.PrefManagerImpl
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.domain.mapper.toLeadEntity
import com.eva.lead.capture.domain.model.EvaLeadsDetail
import com.eva.lead.capture.domain.model.LeadRecording
import com.eva.lead.capture.domain.model.entity.LeadAudioRecording
import com.eva.lead.capture.domain.repository.PrefManager
import com.eva.lead.capture.utils.AppLogger
import com.eva.lead.capture.utils.EvaFileDownloader
import com.eva.lead.capture.utils.FileUtils
import com.eva.lead.capture.utils.ResultWrapper
import com.eva.lead.capture.utils.toTimestamp
import java.io.File

class EvaLeadSyncWorker(
    private val mContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(mContext, workerParams){

    val authRepo = AuthRepositoryImpl(RetrofitClient.apiService)
    val appDatabase = AppDatabase.getInstance(mContext)
    val prefManager: PrefManager = PrefManagerImpl(mContext)
    val fileDownloader: EvaFileDownloader = EvaFileDownloader(mContext)
    val log = AppLogger(mContext)

    override suspend fun doWork(): Result {
        var pageNo = 1
        var hasMore = true
        if (hasMore) {
            val result = authRepo.getLeadList(pageNo, 100)

            when (result) {
                is ResultWrapper.Success -> {
                    val data = result.data
                    val pagination = data?.pagination

                    if (!data?.leads.isNullOrEmpty()) {
                        log.d("Attendee Sync", "saving attendee ${data.leads!!.size} page $pageNo")
                        saveLeadIntoDb(data.leads!!)
                        saveLeadMediaFiles(data.leads!!)
                        pageNo++
                    }

                    if (pagination?.isCompleted == true) {
                        log.d("Attendee Sync", "lead sync completed ${pageNo}")
                        hasMore = false
                    }

                    setProgress(workDataOf("status" to "data saved"))
                }
                is ResultWrapper.Error -> {
                    log.d("Attendee Sync", "Attendee sync failed")
                    setProgress(workDataOf("status" to "failed"))
                    return Result.failure(workDataOf("result" to "failed"))
                }
                else -> {

                }
            }
        }
        return Result.success(workDataOf("result" to "completed"))
    }

    private suspend fun saveLeadIntoDb(leads: List<EvaLeadsDetail>) {
        val leadEntities = leads.map { lead -> lead.toLeadEntity() }
        appDatabase.appDao().insertLeads(leadEntities)
    }

    private suspend fun saveLeadMediaFiles(leads: List<EvaLeadsDetail>) {
        leads.forEach { lead ->
            val uniqueId = lead.uniqueId?.takeIf { it.isNotBlank() } ?: return@forEach
            val recordings = lead.recordings ?: return@forEach
            val leadFolder = FileUtils.getLeadFolder(mContext, uniqueId)

            recordings.forEach { recording ->
                downloadLeadRecording(lead, leadFolder, recording)
            }
        }
    }

    private suspend fun downloadLeadRecording(
        lead: EvaLeadsDetail,
        leadFolder: File,
        recording: LeadRecording,
    ) {
        val fileUrl = recording.url?.takeIf { it.isNotBlank() } ?: return
        val fileName = fileUrl.substringAfterLast("/")
        val downloadedFile = fileDownloader.downloadFileSync(fileUrl, leadFolder, fileName) ?: return

        val isAudio = recording.mediaType?.startsWith("audio", ignoreCase = true) == true ||
            FileUtils.isAudioFile(fileName)
        if (isAudio) {
            saveAudioRecordingToDb(lead, recording, downloadedFile)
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
}