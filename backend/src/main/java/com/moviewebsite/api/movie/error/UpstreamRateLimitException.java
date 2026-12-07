package com.moviewebsite.api.movie.error;

/** Thrown when TMDB rate-limits upstream requests (HTTP 429). */
public class UpstreamRateLimitException extends RuntimeException {

    private final Long retryAfterSeconds;

    public UpstreamRateLimitException(Long retryAfterSeconds) {
        super("Movie catalogue is temporarily busy; please try again shortly");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
