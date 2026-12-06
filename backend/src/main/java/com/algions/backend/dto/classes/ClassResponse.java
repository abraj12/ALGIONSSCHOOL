package com.algions.backend.dto.classes;

import java.util.List;
import java.util.UUID;

public record ClassResponse(
        UUID id,
        String grade,
        String section,
        String subject,
        String room,
        long studentCount,
        List<ScheduleSlotResponse> schedules
) {
}
