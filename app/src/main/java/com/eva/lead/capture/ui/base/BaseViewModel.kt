package com.eva.lead.capture.ui.base

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eva.lead.capture.data.local.AppDatabase
import com.eva.lead.capture.data.repository.AppDbRepositoryImpl
import com.eva.lead.capture.domain.model.EvaApiFailure
import com.eva.lead.capture.domain.repository.AppDbRepository
import com.eva.lead.capture.utils.AppLogger
import com.eva.lead.capture.utils.ResultWrapper
import com.eva.lead.capture.utils.SingleLiveEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

open class BaseViewModel(mcontext: Context) : ViewModel() {

    protected val log: AppLogger = AppLogger(mcontext)
    val appDatabase = AppDatabase.getInstance(mcontext)
    protected val repositoryDb: AppDbRepository by lazy {
        AppDbRepositoryImpl(appDatabase)
    }

    protected val _failure: SingleLiveEvent<EvaApiFailure> by lazy { SingleLiveEvent() }

    val failure: LiveData<EvaApiFailure> get() = _failure

    private val _loading = MutableLiveData<Boolean>()
    val loading: LiveData<Boolean> = _loading

    protected fun launchViewModelScope(block: suspend CoroutineScope.() -> Unit) {
        viewModelScope.launch(Dispatchers.Default) {
            try {
                block()
            } catch (e: Exception) {
                _failure.postValue(EvaApiFailure("", e))
            }
        }
    }

    protected fun <T> launchApi(
        serviceName: String,
        showLoader: Boolean = false,
        call: suspend () -> ResultWrapper<T>,
        onSuccess: (T?) -> Unit
    ) {
        viewModelScope.launch {
            if (showLoader) _loading.value = true
            when (val result = call()) {
                is ResultWrapper.Success -> onSuccess(result.data)
                is ResultWrapper.Error  -> _failure.value =
                    EvaApiFailure(serviceName, result.exception)
                ResultWrapper.Loading   -> Unit
            }
            if (showLoader) _loading.value = false
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repositoryDb.executeRawQuery("delete from exhibitor")
            repositoryDb.executeRawQuery("delete from lead_data")
            repositoryDb.executeRawQuery("delete from appointments")
            repositoryDb.executeRawQuery("delete from lead_form")
            repositoryDb.executeRawQuery("delete from audio_recording")
            repositoryDb.executeRawQuery("delete from device_information")
            repositoryDb.executeRawQuery("delete from question_info where type != 'remote'")
        }
    }

}