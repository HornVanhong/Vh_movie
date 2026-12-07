package com.moviewebsite.api.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** Partial update payload for editing an owned review without erasing omitted fields. */
public class UpdateReviewRequest {

    @Min(value = 1, message = "rating must be between 1 and 5")
    @Max(value = 5, message = "rating must be between 1 and 5")
    private Integer rating;

    @Size(max = 2000, message = "content must not exceed 2000 characters")
    private String content;

    private boolean contentProvided;

    public UpdateReviewRequest() {}

    public UpdateReviewRequest(Integer rating, String content, boolean contentProvided) {
        this.rating = rating;
        this.content = normalizeContent(content);
        this.contentProvided = contentProvided;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.contentProvided = true;
        this.content = normalizeContent(content);
    }

    public boolean isContentProvided() {
        return contentProvided;
    }

    private String normalizeContent(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
