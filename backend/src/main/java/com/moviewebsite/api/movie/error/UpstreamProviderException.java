package com.moviewebsite.api.movie.error;

/** Thrown when TMDB fails with 5xx, timeout, malformed payload, or missing server configuration. */
public class UpstreamProviderException extends RuntimeException {

    public UpstreamProviderException(String message) {
        super(message);
    }
}
