package com.algions.backend.dto.notifications;

public record UpdateNotificationPreferencesRequest(
        boolean pushEnabled,
        boolean announcementsEnabled,
        boolean attendanceEnabled,
        boolean remindersEnabled
) {
}
