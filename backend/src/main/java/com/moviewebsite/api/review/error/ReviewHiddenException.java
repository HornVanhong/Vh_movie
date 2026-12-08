package com.moviewebsite.api.review.error;

/** Owner tried to edit a review hidden by a moderator; mapped to {@code 409 REVIEW_HIDDEN} (OQ-FRD-017). */
public class ReviewHiddenException extends RuntimeException {
    public ReviewHiddenException() {
        super("This review was hidden by a moderator and cannot be edited");
    }
}
