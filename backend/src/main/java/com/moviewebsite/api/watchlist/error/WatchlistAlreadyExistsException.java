package com.moviewebsite.api.watchlist.error;

/** Thrown when adding a movie that already exists in the current user's watchlist. */
public class WatchlistAlreadyExistsException extends RuntimeException {
    /** Catalogue entries: the ID is not echoed. */
    public WatchlistAlreadyExistsException() {
        super("This movie is already in your watchlist");
    }

    public WatchlistAlreadyExistsException(long tmdbMovieId) {
        super("Movie " + tmdbMovieId + " is already in your watchlist");
    }
}
