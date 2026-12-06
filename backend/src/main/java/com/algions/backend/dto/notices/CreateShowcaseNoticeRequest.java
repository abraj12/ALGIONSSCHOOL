package com.algions.backend.dto.notices;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateShowcaseNoticeRequest(
        @NotBlank(message = "Notice title is required")
        @Size(max = 140, message = "Title must not exceed 140 characters")
        String title,
        @NotBlank(message = "Notice summary is required")
        @Size(max = 300, message = "Summary must not exceed 300 characters")
        String summary,
        @NotBlank(message = "Notice message is required")
        @Size(max = 2000, message = "Message must not exceed 2000 characters")
        String message,
        @NotBlank(message = "Notice category is required")
        @Size(max = 40, message = "Category must not exceed 40 characters")
        String category,
        boolean important
) {
    public CreateShowcaseNoticeRequest {
        if (title != null) title = title.trim();
        if (summary != null) summary = summary.trim();
        if (message != null) message = message.trim();
        if (category != null) category = category.trim();
    }
}
