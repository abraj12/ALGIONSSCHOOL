package com.algions.backend.dto.notices;

import com.algions.backend.entity.NotificationDeliveryStatus;

import java.time.Instant;
import java.util.UUID;

public record SchoolNoticeResponse(
        UUID id,
        String title,
        String summary,
        String message,
        String category,
        boolean important,
        Instant publishedAt,
        Instant expiresAt,
        String sourceLabel,
        NotificationDeliveryStatus notificationDeliveryStatus
) {
    public SchoolNoticeResponse(
            UUID id,
            String title,
            String summary,
            String message,
            String category,
            boolean important,
            Instant publishedAt,
            Instant expiresAt,
            String sourceLabel) {
        this(id, title, summary, message, category, important, publishedAt, expiresAt, sourceLabel, null);
    }
}
