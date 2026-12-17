package com.eva.lead.capture.ui.activities

import android.os.Bundle
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.findNavController
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.eva.lead.capture.R
import com.eva.lead.capture.data.local.AppDatabase
import com.eva.lead.capture.data.repository.AppDbRepositoryImpl
import com.eva.lead.capture.databinding.ActivityEventHostBinding
import com.eva.lead.capture.domain.worker.EvaLeadUploadWorker
import com.eva.lead.capture.ui.base.BaseActivity
import com.eva.lead.capture.utils.AppLogger
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class EventHostActivity : BaseActivity() {

    private lateinit var binding: ActivityEventHostBinding
    private lateinit var log: AppLogger

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEventHostBinding.inflate(layoutInflater)
        log = AppLogger(this@EventHostActivity)
        setContentView(binding.root)

        this.initView()
        this.observeUnsyncedLeads()
    }

    private fun observeUnsyncedLeads() {
        val repository = AppDbRepositoryImpl(AppDatabase.getInstance(this))
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    repository.getUnsyncedLeads()
                        .distinctUntilChanged()
                        .collect { unsyncedLeads ->
                            if (unsyncedLeads.isNotEmpty()) {
                                startLeadUploadWorker()
                            }
                        }
                }
                launch {
                    repository.getUnsyncedAppointments()
                        .distinctUntilChanged()
                        .collect { unsyncedAppointments ->
                            if (unsyncedAppointments.isNotEmpty()) {
                                startLeadUploadWorker()
                            }
                        }
                }
            }
        }
    }

    private fun startLeadUploadWorker() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val uploadRequest = OneTimeWorkRequestBuilder<EvaLeadUploadWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniqueWork(
            "offline_lead_upload",
            ExistingWorkPolicy.KEEP,
            uploadRequest
        )
    }

    private fun initView() {
        val navController = findNavController(R.id.event_fragment_container)
        binding.bottomNav.setOnItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_home -> {
                    navController.navigate(R.id.homeFragment)
                    true
                }

                R.id.nav_add_lead -> {
                    navController.navigate(R.id.evaAddLeadFragment)
                    true
                }

                R.id.nav_appointment -> {
                    navController.navigate(R.id.evaAppointmentFragment)
                    true
                }

                R.id.nav_total_lead -> {
                    navController.navigate(R.id.evaLeadListFragment)
                    true
                }

                else -> false
            }
        }
    }

    fun showHideBottomNavBar(isShown: Boolean) {
        binding.cvBottomNavBar.visibility = if (isShown) View.VISIBLE else View.GONE
    }

    fun activeNavMenu(menuId: Int) {
        binding.bottomNav.menu.findItem(menuId).isChecked = true
    }


}