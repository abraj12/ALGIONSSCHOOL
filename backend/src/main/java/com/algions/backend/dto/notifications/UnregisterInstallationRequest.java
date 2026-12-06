package com.algions.backend.dto.notifications;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UnregisterInstallationRequest(
        @NotBlank(message = "Installation ID is required")
        @Size(max = 255, message = "Installation ID is too long")
        String installationId
) {
    public UnregisterInstallationRequest {
        if (installationId != null) {
            installationId = installationId.trim();
        }
    }
}
