package com.moviewebsite.api.review.error;

/** Thrown when a user tries to create a second review for a movie they already reviewed. */
public class ReviewAlreadyExistsException extends RuntimeException {
    public ReviewAlreadyExistsException(long tmdbMovieId) {
        super("You have already reviewed movie " + tmdbMovieId);
    }
}
