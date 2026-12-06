package com.algions.backend.service;

import java.time.LocalDate;
import java.util.UUID;

public final class AttendanceNotificationEvents {

    private AttendanceNotificationEvents() {
    }

    public record ManualAttendanceSaved(
            UUID teacherId,
            UUID classId,
            String grade,
            String section,
            String subject,
            LocalDate date,
            int present,
            int absent,
            int late,
            int unmarked
    ) {
    }

    public record QrCheckInRecorded(
            UUID teacherId,
            UUID classId,
            String grade,
            String section,
            UUID studentId,
            String studentName,
            LocalDate date
    ) {
    }
}
