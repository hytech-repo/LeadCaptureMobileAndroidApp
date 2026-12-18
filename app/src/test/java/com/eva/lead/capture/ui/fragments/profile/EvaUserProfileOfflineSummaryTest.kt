package com.eva.lead.capture.ui.fragments.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class EvaUserProfileOfflineSummaryTest {

    @Test
    fun formatOfflineDataSummary_formatsSingularAndPluralCounts() {
        assertEquals(
            "1 lead",
            EvaUserProfileFragment.formatOfflineDataSummary(unsyncedLeads = 1, unsyncedAppointments = 0)
        )
        assertEquals(
            "2 leads and 1 appointment",
            EvaUserProfileFragment.formatOfflineDataSummary(unsyncedLeads = 2, unsyncedAppointments = 1)
        )
        assertEquals(
            "3 appointments",
            EvaUserProfileFragment.formatOfflineDataSummary(unsyncedLeads = 0, unsyncedAppointments = 3)
        )
        assertEquals(
            "",
            EvaUserProfileFragment.formatOfflineDataSummary(unsyncedLeads = 0, unsyncedAppointments = 0)
        )
    }
}
