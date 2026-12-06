package com.algions.backend.dto.notifications;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterInstallationRequest(
        @NotBlank(message = "Installation ID is required")
        @Size(max = 255, message = "Installation ID is too long")
        String installationId,
        @Size(max = 30) String platform,
        @Size(max = 50) String appVersion
) {
    public RegisterInstallationRequest {
        if (installationId != null) {
            installationId = installationId.trim();
        }
        platform = (platform == null || platform.isBlank()) ? "ANDROID" : platform.trim().toUpperCase(java.util.Locale.ROOT);
        if (appVersion != null) {
            appVersion = appVersion.trim();
        }
    }
}
