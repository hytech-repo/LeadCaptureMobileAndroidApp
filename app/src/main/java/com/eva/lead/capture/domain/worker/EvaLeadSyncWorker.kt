package com.eva.lead.capture.domain.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.eva.lead.capture.data.local.AppDatabase
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.domain.mapper.toLeadEntity
import com.eva.lead.capture.domain.model.EvaLeadsDetail
import com.eva.lead.capture.utils.AppLogger
import com.eva.lead.capture.utils.ResultWrapper
import com.google.gson.Gson
import java.io.File

class EvaLeadSyncWorker(
    private val mContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(mContext, workerParams) {

    val authRepo = AuthRepositoryImpl(RetrofitClient.apiService)
    val appDatabase = AppDatabase.getInstance(mContext)
    val log = AppLogger(mContext)

    override suspend fun doWork(): Result {
        var pageNo = 1
        var hasMore = true
        val leadsWithMedia = mutableListOf<EvaLeadsDetail>()

        while (hasMore) {
            when (val result = authRepo.getLeadList(pageNo, 100)) {
                is ResultWrapper.Success -> {
                    val data = result.data
                    val leads = data?.leads.orEmpty()
                    val pagination = data?.pagination

                    if (leads.isNotEmpty()) {
                        log.d("Attendee Sync", "saving attendee ${leads.size} page $pageNo")
                        saveLeadIntoDb(leads)
                        leadsWithMedia.addAll(leads.filter { !it.recordings.isNullOrEmpty() })
                    }

                    if (pagination?.isCompleted == true || leads.isEmpty()) {
                        log.d("Attendee Sync", "lead sync completed $pageNo")
                        hasMore = false
                    } else {
                        pageNo++
                    }

                    setProgress(workDataOf("status" to "data saved"))
                }
                is ResultWrapper.Error -> {
                    log.d("Attendee Sync", "Attendee sync failed")
                    setProgress(workDataOf("status" to "failed"))
                    return Result.failure(workDataOf("result" to "failed"))
                }
                else -> {
                    hasMore = false
                }
            }
        }

        writePendingMediaQueue(leadsWithMedia)
        return Result.success(workDataOf("result" to "completed"))
    }

    private suspend fun saveLeadIntoDb(leads: List<EvaLeadsDetail>) {
        val leadEntities = leads.map { lead -> lead.toLeadEntity() }
        appDatabase.appDao().insertLeads(leadEntities)
    }

    private fun writePendingMediaQueue(leadsWithMedia: List<EvaLeadsDetail>) {
        val pendingFile = File(mContext.cacheDir, EvaLeadMediaDownloadWorker.PENDING_MEDIA_FILE)
        if (leadsWithMedia.isEmpty()) {
            pendingFile.delete()
        } else {
            pendingFile.writeText(Gson().toJson(leadsWithMedia))
        }
    }
}