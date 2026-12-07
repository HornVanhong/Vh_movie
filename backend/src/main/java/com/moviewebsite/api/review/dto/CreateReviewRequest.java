package com.moviewebsite.api.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request payload for submitting a 1–5 star review on a movie. */
public record CreateReviewRequest(
        @NotNull(message = "rating is required")
        @Min(value = 1, message = "rating must be between 1 and 5")
        @Max(value = 5, message = "rating must be between 1 and 5")
        Integer rating,
        @Size(max = 2000, message = "content must not exceed 2000 characters")
        String content
) {
    public CreateReviewRequest {
        if (content != null) {
            String trimmed = content.trim();
            content = trimmed.isEmpty() ? null : trimmed;
        }
    }
}
