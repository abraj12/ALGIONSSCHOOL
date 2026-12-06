package com.algions.backend.dto.attendance;

import jakarta.validation.constraints.NotBlank;

public record QrCheckInRequest(
        @NotBlank String qrCode
) {
}
