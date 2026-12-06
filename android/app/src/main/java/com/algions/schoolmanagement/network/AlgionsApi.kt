package com.algions.schoolmanagement.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface AlgionsApi {

    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @GET("api/v1/classes")
    suspend fun getMyClasses(): Response<List<ClassDto>>

    @GET("api/v1/classes/{classId}/roster")
    suspend fun getRoster(
        @Path("classId") classId: String,
        @Query("date") date: String? = null,
    ): Response<List<StudentAttendanceDto>>

    @POST("api/v1/classes/{classId}/attendance")
    suspend fun submitAttendance(
        @Path("classId") classId: String,
        @Body request: AttendanceSubmitRequest,
    ): Response<AttendanceSummaryDto>

    @POST("api/v1/classes/{classId}/attendance/qr-checkin")
    suspend fun qrCheckIn(
        @Path("classId") classId: String,
        @Body request: QrCheckInRequest,
    ): Response<QrCheckInResponseDto>

    @GET("api/v1/classes/{classId}/attendance/history")
    suspend fun getHistory(
        @Path("classId") classId: String,
        @Query("days") days: Int = 7,
    ): Response<List<AttendanceHistoryItemDto>>

    @POST("api/v1/devices/fcm-installations")
    suspend fun registerInstallation(
        @Body request: RegisterInstallationRequest,
    ): Response<DeviceRegistrationResponse>

    @HTTP(method = "DELETE", path = "api/v1/devices/fcm-installations", hasBody = true)
    suspend fun unregisterInstallation(
        @Body request: UnregisterInstallationRequest,
    ): Response<OperationStatusDto>

    @GET("api/v1/notifications")
    suspend fun getNotifications(
        @Query("filter") filter: String = "ALL",
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
    ): Response<NotificationPageDto>

    @GET("api/v1/notifications/unread-count")
    suspend fun getUnreadNotificationCount(): Response<UnreadCountDto>

    @GET("api/v1/notifications/{notificationId}")
    suspend fun getNotification(
        @Path("notificationId") notificationId: String,
    ): Response<NotificationDto>

    @PATCH("api/v1/notifications/{notificationId}/read")
    suspend fun markNotificationRead(
        @Path("notificationId") notificationId: String,
    ): Response<NotificationDto>

    @PATCH("api/v1/notifications/read-all")
    suspend fun markAllNotificationsRead(): Response<OperationStatusDto>

    @GET("api/v1/notices")
    suspend fun getSchoolNotices(): Response<List<SchoolNoticeDto>>

    @GET("api/v1/notices/{noticeId}")
    suspend fun getSchoolNotice(
        @Path("noticeId") noticeId: String,
    ): Response<SchoolNoticeDto>

    @GET("api/v1/notifications/preferences")
    suspend fun getNotificationPreferences(): Response<NotificationPreferencesDto>

    @PUT("api/v1/notifications/preferences")
    suspend fun updateNotificationPreferences(
        @Body request: UpdateNotificationPreferencesRequest,
    ): Response<NotificationPreferencesDto>

    @GET("api/v1/showcase/notification-capabilities")
    suspend fun getShowcaseNotificationCapabilities(): Response<ShowcaseCapabilitiesDto>

    @POST("api/v1/showcase/notifications/test")
    suspend fun sendShowcaseTestPush(): Response<NotificationDto>

    @POST("api/v1/showcase/notifications/reminder")
    suspend fun sendShowcaseDemoReminder(): Response<NotificationDto>

    @POST("api/v1/showcase/notices")
    suspend fun createShowcaseNotice(
        @Body request: CreateShowcaseNoticeRequest,
    ): Response<SchoolNoticeDto>
}
