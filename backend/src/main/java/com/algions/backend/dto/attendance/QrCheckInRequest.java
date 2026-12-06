package com.algions.backend.dto.attendance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.ZoneId;

public record QrCheckInRequest(
        @NotBlank @Size(max = 128) String qrCode,
        LocalDate date
) {
    public QrCheckInRequest {
        qrCode = qrCode == null ? null : qrCode.trim();
    }

    public LocalDate dateOrToday(ZoneId zone) {
        return date != null ? date : LocalDate.now(zone);
    }
}
