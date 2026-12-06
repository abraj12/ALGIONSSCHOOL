package com.algions.backend.dto.notifications;

import java.time.Instant;
import java.util.UUID;

public record DeviceInstallationResponse(
        UUID id,
        String maskedInstallationId,
        String platform,
        String appVersion,
        boolean active,
        Instant updatedAt
) {
}
