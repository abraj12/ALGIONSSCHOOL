package com.algions.backend.dto.notifications;

import com.algions.backend.entity.NotificationCategory;
import com.algions.backend.entity.NotificationDeliveryStatus;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        String title,
        String body,
        NotificationCategory category,
        boolean important,
        boolean read,
        Instant createdAt,
        Instant readAt,
        String referenceType,
        UUID referenceId,
        NotificationDeliveryStatus deliveryStatus
) {
}
