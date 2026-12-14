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
import com.eva.lead.capture.domain.repository.PrefManager
import com.eva.lead.capture.utils.AppLogger
import com.eva.lead.capture.utils.EvaFileDownloader
import com.eva.lead.capture.utils.ResultWrapper
import com.eva.lead.capture.utils.getExternalFolderPath
import java.io.File
import kotlin.to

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

//            if (result is ResultWrapper.Success) {
//                val data = result.data
//                val pagination =
//            } else if (result is ResultWrapper.Error) {
//
//            }
        }
        return Result.success(workDataOf("result" to "completed"))
    }

    private suspend fun saveLeadIntoDb(leads: List<EvaLeadsDetail>) {
        val leadEntities = leads.map { lead -> lead.toLeadEntity() }
        appDatabase.appDao().insertLeads(leadEntities)
    }

    private fun saveLeadMediaFiles(leads: List<EvaLeadsDetail>) {
        val leadsFolder = mContext.getExternalFolderPath("leads")
        for ((_, uniqueId, _, _, _, _, _, _, _, _, _, recordings) in leads) {
            if (!leadsFolder.exists()) {
                leadsFolder.mkdirs()
            }
            if (!recordings.isNullOrEmpty()) {
                val leadIdFolder = File(leadsFolder, uniqueId)
                for ((fileUrl) in recordings) {
                    if (!fileUrl.isNullOrEmpty()) {
                        val fileName = fileUrl.substring(fileUrl.lastIndexOf("/"))
                        fileDownloader.downloadFile(fileUrl, leadIdFolder, fileName)
                    }
                }
            }
        }
    }
}