package com.algions.backend.dto.attendance;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public record AttendanceSubmitRequest(
        LocalDate date,
        @NotEmpty @Size(max = 500) @Valid List<AttendanceRecordInput> records
) {
    public LocalDate dateOrToday(ZoneId zone) {
        return date != null ? date : LocalDate.now(zone);
    }
}
