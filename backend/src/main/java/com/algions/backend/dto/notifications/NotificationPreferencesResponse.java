package com.algions.backend.dto.notifications;

import java.time.Instant;

public record NotificationPreferencesResponse(
        boolean pushEnabled,
        boolean announcementsEnabled,
        boolean attendanceEnabled,
        boolean remindersEnabled,
        Instant updatedAt
) {
}
