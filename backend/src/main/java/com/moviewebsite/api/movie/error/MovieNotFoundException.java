package com.moviewebsite.api.movie.error;

/** Thrown when the requested movie does not exist in TMDB. */
public class MovieNotFoundException extends RuntimeException {

    public MovieNotFoundException(long tmdbMovieId) {
        super("Movie " + tmdbMovieId + " was not found");
    }
}
