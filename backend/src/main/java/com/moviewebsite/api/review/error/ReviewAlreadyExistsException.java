package com.moviewebsite.api.review.error;

/** Thrown when a user tries to create a second review for a movie they already reviewed. */
public class ReviewAlreadyExistsException extends RuntimeException {
    /** Catalogue entries: the ID is not echoed. */
    public ReviewAlreadyExistsException() {
        super("You have already reviewed this movie");
    }

    public ReviewAlreadyExistsException(long tmdbMovieId) {
        super("You have already reviewed movie " + tmdbMovieId);
    }
}
