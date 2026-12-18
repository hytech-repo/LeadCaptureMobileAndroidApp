package com.eva.lead.capture.constants;

public class NetworkConfig {

    //    public static final String BASE_URL = BuildConfig.BASE_URL;
    public static final String API_APP_CONFIG = "/api/v1/app/config";
    public static final String API_LICENSE_VERIFY = "/api/v1/licenses/verify";
    public static final String API_LICENSE_ACTIVATE = "/api/v1/licenses/activate";
    public static final String API_LICENSE_RECOVER = "/api/v1/licenses/recover";
    public static final String API_LEAD_FORM = "/api/v1/lead-form";
    public static final String API_GET_LEAD_LIST = "/api/v1/leads";
    public static final String API_LEAD_DETAIL = "/api/v1/leads/{leadId}";
    public static final String API_GET_SESSION = "/api/v1/session";
    public static final String API_APPOINTMENTS = "/api/v1/appointments";
    public static final String API_LEAD_APPOINTMENT = "/api/v1/leads/{leadId}/appointment";
    public static final String API_S3_CREDENTIALS = "/api/v1/storage/credentials";
    public static final String API_LOGOUT = "/api/v1/logout";
    public static final String API_LEAD_UPDATE = "/api/v1/leads/{leadId}/update";
    public static final String API_ATTENDEE_LOOKUP = "/api/v1/attendees/lookup";
}
