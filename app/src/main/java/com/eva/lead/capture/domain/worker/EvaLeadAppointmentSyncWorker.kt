package com.eva.lead.capture.domain.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.eva.lead.capture.data.local.AppDatabase
import com.eva.lead.capture.data.local.PrefManagerImpl
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.domain.mapper.toAppointmentEntity
import com.eva.lead.capture.domain.model.EvaAppointmentItem
import com.eva.lead.capture.domain.repository.PrefManager
import com.eva.lead.capture.utils.AppLogger
import com.eva.lead.capture.utils.EvaFileDownloader
import com.eva.lead.capture.utils.ResultWrapper

class EvaLeadAppointmentSyncWorker(
    private val mContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(mContext, workerParams) {

    val authRepo = AuthRepositoryImpl(RetrofitClient.apiService)
    val appDatabase = AppDatabase.getInstance(mContext)
    val prefManager: PrefManager = PrefManagerImpl(mContext)
    val fileDownloader: EvaFileDownloader = EvaFileDownloader(mContext)
    val log = AppLogger(mContext)

    override suspend fun doWork(): Result {
        var pageNo = 1
        var hasMore = true
        while (hasMore) {
            when (val result = authRepo.fetchAllAppointment(pageNo, 100)) {
                is ResultWrapper.Success -> {
                    val data = result.data
                    val appointments = data?.appointments
                    val pagination = data?.pagination

                    if (!appointments.isNullOrEmpty()) {
                        log.d("Appointment Sync", "saving appointments ${appointments.size} page $pageNo")
                        saveAppointmentsIntoDb(appointments)
                    }

                    if (pagination?.isCompleted == true || appointments.isNullOrEmpty()) {
                        log.d("Appointment Sync", "appointment sync completed $pageNo")
                        hasMore = false
                    } else {
                        pageNo++
                    }

                    setProgress(workDataOf("status" to "data saved"))
                }

                is ResultWrapper.Error -> {
                    log.d("Appointment Sync", "Appointment sync failed")
                    setProgress(workDataOf("status" to "failed"))
                    return Result.failure(workDataOf("result" to "failed"))
                }

                else -> {
                    hasMore = false
                }
            }
        }
        return Result.success(workDataOf("result" to "completed"))
    }

    private suspend fun saveAppointmentsIntoDb(items: List<EvaAppointmentItem>) {
        val entities = items.mapNotNull { it.appointment?.toAppointmentEntity() }
        if (entities.isNotEmpty()) {
            appDatabase.appDao().insertAppointments(entities)
        }
    }

}