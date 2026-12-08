package com.moviewebsite.api.review.domain;

/** Moderation state stored in {@code reviews.visibility} (Flyway V5, SPEC-006). */
public enum ReviewVisibility {
    VISIBLE,
    HIDDEN
}
