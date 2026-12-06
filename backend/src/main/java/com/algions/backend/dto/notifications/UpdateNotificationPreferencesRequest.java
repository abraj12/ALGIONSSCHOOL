package com.algions.backend.dto.notifications;

import jakarta.validation.constraints.NotNull;

public record UpdateNotificationPreferencesRequest(
        @NotNull(message = "pushEnabled is required") Boolean pushEnabled,
        @NotNull(message = "announcementsEnabled is required") Boolean announcementsEnabled,
        @NotNull(message = "attendanceEnabled is required") Boolean attendanceEnabled,
        @NotNull(message = "remindersEnabled is required") Boolean remindersEnabled
) {
}
