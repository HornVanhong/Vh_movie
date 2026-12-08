package com.moviewebsite.api.admin.dto;

import com.moviewebsite.api.review.domain.ReviewVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Hide or restore request (FR-023, FR-024); the reason is trimmed before validation. */
public record UpdateReviewVisibilityRequest(
        @NotNull(message = "visibility is required") ReviewVisibility visibility,
        @NotBlank(message = "reason is required")
        @Size(max = 500, message = "reason must not exceed 500 characters")
        String reason) {

    public UpdateReviewVisibilityRequest {
        if (reason != null) {
            reason = reason.trim();
        }
    }
}
