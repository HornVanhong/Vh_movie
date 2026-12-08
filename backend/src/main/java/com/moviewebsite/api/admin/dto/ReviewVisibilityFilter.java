package com.moviewebsite.api.admin.dto;

import com.moviewebsite.api.review.domain.ReviewVisibility;

/** {@code visibility} query filter for the moderation list (FR-022). */
public enum ReviewVisibilityFilter {
    ALL,
    VISIBLE,
    HIDDEN;

    /** Null means "no filter". */
    public ReviewVisibility toVisibility() {
        return this == ALL ? null : ReviewVisibility.valueOf(name());
    }
}
