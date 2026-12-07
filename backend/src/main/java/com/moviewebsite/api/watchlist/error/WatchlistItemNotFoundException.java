package com.moviewebsite.api.watchlist.error;

/** Thrown when removing a movie that is not present in the current user's watchlist. */
public class WatchlistItemNotFoundException extends RuntimeException {
    public WatchlistItemNotFoundException(long tmdbMovieId) {
        super("Movie " + tmdbMovieId + " was not found in your watchlist");
    }
}
