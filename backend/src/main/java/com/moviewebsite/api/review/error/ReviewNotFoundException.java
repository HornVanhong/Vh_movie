package com.moviewebsite.api.review.error;

import java.util.UUID;

/** Thrown when a target review ID does not exist. */
public class ReviewNotFoundException extends RuntimeException {
    public ReviewNotFoundException(UUID reviewId) {
        super("Review " + reviewId + " was not found");
    }
}
