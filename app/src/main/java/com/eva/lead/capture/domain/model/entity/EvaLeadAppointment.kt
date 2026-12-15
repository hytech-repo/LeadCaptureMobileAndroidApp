package com.eva.lead.capture.domain.model.entity

import android.os.Parcelable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import kotlinx.parcelize.Parcelize

@Parcelize
@Entity(
    tableName = "appointments",
    primaryKeys = ["appointment_localId"],
    indices = [
        Index(value = ["appointment_localId"], unique = true),
        Index(value = ["server_id"], unique = true)
    ]
)
data class EvaLeadAppointment(
//    @PrimaryKey(autoGenerate = true)
    var id: Int? = null,
    @ColumnInfo("appointment_id")
    var appointmentId: Int? = null,
    @ColumnInfo("appointment_localId")
    var appointmentLocalId: String = "",
    @ColumnInfo("server_id")
    var serverId: String? = null,
    @ColumnInfo("user_name")
    var userName: String? = null,
    @ColumnInfo("user_email")
    var userEmail: String? = null,
    @ColumnInfo("companyname")
    var companyName: String? = null,
    @ColumnInfo("appointment_date")
    var appointmentDate: String? = null,
    @ColumnInfo("appointment_time")
    var appointmentTime: String? = null,
    @ColumnInfo("title")
    var title: String? = null,
    @ColumnInfo("subject")
    var subject: String? = null,
    @ColumnInfo("appointment_mode")
    var appointmentMode: String? = null,
    @ColumnInfo("timestamp")
    var timestamp: Long? = null,
    @ColumnInfo("calendar_uri")
    var calendarUri: String? = null,
    @ColumnInfo("location")
    var location: String? = null,
    @ColumnInfo("end_at")
    var endAt: String? = null,
    @ColumnInfo("duration_minutes")
    var durationMinutes: Int? = null,
    @ColumnInfo("timezone")
    var timezone: String? = null,
    @ColumnInfo("meeting_resource")
    var meetingResource: String? = null,
    @ColumnInfo("meeting_link")
    var meetingLink: String? = null,
    @ColumnInfo("notes")
    var notes: String? = null,
    @ColumnInfo("status")
    var status: String? = null,
    @ColumnInfo("cancelled_at")
    var cancelledAt: String? = null,
    @ColumnInfo("lead_unique_id")
    var leadUniqueId: String? = null,
    @ColumnInfo("assigned_to_staff_id")
    var assignedToStaffId: String? = null,
    @ColumnInfo("assigned_to_name")
    var assignedToName: String? = null,
    @ColumnInfo("booked_by_staff_id")
    var bookedByStaffId: String? = null,
    @ColumnInfo("booked_by_name")
    var bookedByName: String? = null,
    @ColumnInfo("booked_by_device_name")
    var bookedByDeviceName: String? = null,
    @ColumnInfo("isDelete")
    var isDelete: Boolean = false,
    @ColumnInfo("is_sync", defaultValue = "1")
    var isSync: Int = 1,
): Parcelable
