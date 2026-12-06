package com.algions.backend.dto.notifications;

public record OperationStatusResponse(
        boolean success,
        String message
) {
}
