package com.eva.lead.capture.domain.model

import com.google.gson.annotations.SerializedName

data class EvaAppointmentsData(
    @SerializedName("appointments")
    var appointments: List<EvaAppointmentItem>? = null,

    @SerializedName("pagination")
    var pagination: LeadsPagination? = null,
)

data class EvaAppointmentItem(
    @SerializedName("appointment")
    var appointment: EvaAppointmentDetail? = null,
)

data class EvaAppointmentDetail(
    @SerializedName("id")
    var id: Int? = null,

    @SerializedName("unique_id")
    var uniqueId: String? = null,

    @SerializedName("lead")
    var lead: AppointmentLead? = null,

    @SerializedName("title")
    var title: String? = null,

    @SerializedName("subject")
    var subject: String? = null,

    @SerializedName("email")
    var email: String? = null,

    @SerializedName("start_date")
    var startDate: String? = null,

    @SerializedName("start_time")
    var startTime: String? = null,

    @SerializedName("end_at")
    var endAt: String? = null,

    @SerializedName("duration_minutes")
    var durationMinutes: Int? = null,

    @SerializedName("timezone")
    var timezone: String? = null,

    @SerializedName("meeting_type")
    var meetingType: String? = null,

    @SerializedName("meeting_resource")
    var meetingResource: String? = null,

    @SerializedName("location")
    var location: String? = null,

    @SerializedName("meeting_link")
    var meetingLink: String? = null,

    @SerializedName("notes")
    var notes: String? = null,

    @SerializedName("status")
    var status: String? = null,

    @SerializedName("cancelled_at")
    var cancelledAt: String? = null,

    @SerializedName("assigned_to")
    var assignedTo: AppointmentStaff? = null,

    @SerializedName("booked_by")
    var bookedBy: AppointmentStaff? = null,

    @SerializedName("assigned_to_staff_id")
    var assignedToStaffId: Int? = null,
)

data class AppointmentLead(
    @SerializedName("id")
    var id: Int? = null,

    @SerializedName("unique_id")
    var uniqueId: String? = null,

    @SerializedName("first_name")
    var firstName: String? = null,

    @SerializedName("last_name")
    var lastName: String? = null,

    @SerializedName("email")
    var email: String? = null,

    @SerializedName("phone")
    var phone: String? = null,

    @SerializedName("company_name")
    var companyName: String? = null,

    @SerializedName("job_title")
    var jobTitle: String? = null,

    @SerializedName("tag")
    var tag: String? = null,
)

data class AppointmentStaff(
    @SerializedName("staff_id")
    var staffId: String? = null,

    @SerializedName("name")
    var name: String? = null,

    @SerializedName("device_name")
    var deviceName: String? = null,
)
