package com.algions.backend.dto.attendance;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

public record QrCheckInRequest(
        @NotBlank String qrCode,
        LocalDate date
) {
    public LocalDate dateOrToday() {
        return date != null ? date : LocalDate.now();
    }
}
