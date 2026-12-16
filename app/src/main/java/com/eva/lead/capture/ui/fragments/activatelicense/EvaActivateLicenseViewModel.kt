package com.eva.lead.capture.ui.fragments.activatelicense

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.eva.lead.capture.domain.model.LicenseActivateRequest
import com.eva.lead.capture.domain.model.LicenseActivationData
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.repository.AuthRepository
import com.eva.lead.capture.ui.base.BaseViewModel
import com.eva.lead.capture.utils.SingleLiveEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class EvaActivateLicenseViewModel(mcontext: Context) : BaseViewModel(mcontext) {
    private lateinit var authRepo: AuthRepository

    private val _activateLicense = SingleLiveEvent<LicenseActivationData>()
    val activateLicense: LiveData<LicenseActivationData> = _activateLicense

    fun initRepository(authRepo: AuthRepository) {
        this.authRepo = authRepo
    }

    fun checkExhibitor(licenseCode: String): Flow<Exhibitor?> {
        return repositoryDb.getExhibitorByLicenseCode(licenseCode)
    }

    fun callLicenseActivateApi(request: LicenseActivateRequest) {
        launchApi("license_activate", call = { authRepo.activateLicense(request) }) {
            _activateLicense.value = it
        }
    }

    fun insertLicenseDetailIntoDB(response: LicenseActivationData) {

        viewModelScope.launch {
            val license = response.license
            val staff = response.staff
            val exhibitorObj = response.exhibitor
            val booth = response.booth
            val event = response.event

            val exhibitor = Exhibitor(
                licenseId = license?.id,
                licenseUniqueCode = license?.uniqueCode ?: "",
                licenseCode = license?.uniqueCode,
                licenseLast4 = license?.codeLast4,
                licenseType = license?.type,
                licenseStatus = license?.status,
                validFrom = license?.validFrom,
                validTo = license?.validTo,

                userId = staff?.id,
                userUniqueId = staff?.uniqueId ?: "",
                userFirstName = staff?.firstName,
                userLastName = staff?.lastName,
                userEmail = staff?.email,

                exhibitorId = exhibitorObj?.id,
                exhibitorUniqueId = exhibitorObj?.uniqueId ?: "",
                exhibitorTitle = exhibitorObj?.exhibitorTitle,
                exhibitorLogo = exhibitorObj?.logo,
                exhibitorStatus = exhibitorObj?.status,

                boothId = booth?.id,
                boothUniqueId = booth?.uniqueId,
                boothNumber = booth?.boothNumber,
                boothName = booth?.boothName,
                boothDesc = booth?.boothDescription,
                boothTags = booth?.boothTags,
                boothLogo = booth?.logo,
                boothBanner = booth?.banner,
                boothVideoFile = booth?.videoFile,
                boothVideoUrl = booth?.videoUrl,
                boothVideoType = booth?.videoType,
                boothStatus = booth?.status,

                eventId = event?.id,
                eventUniqueId = event?.uniqueId,
                eventName = event?.eventTitle,
                eventDesc = event?.description,
                eventLogo = event?.logo,
                eventBanner = event?.bannerImage,
                eventVenue = event?.venueName,
                eventStreet = event?.street,
                eventCity = event?.city,
                eventState = event?.state,
                eventStartsAt = event?.startDate,
                eventEndsAt = event?.endDate,
                eventTimeZone = event?.timezone?.name,
                eventTzAbbr = event?.timezone?.abbrev,
                eventStatus = event?.status,

                permissions = response.permissions?.joinToString(",")
            )
            repositoryDb.insertExhibitor(exhibitor)
        }

    }

}