package com.algions.backend.dto.showcase;

public record ShowcaseCapabilitiesResponse(
        boolean showcaseMode,
        boolean pushConfigured,
        boolean hasRegisteredInstallation
) {
}
