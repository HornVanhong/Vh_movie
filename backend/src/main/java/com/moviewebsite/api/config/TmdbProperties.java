package com.moviewebsite.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Server-side TMDB client and cache configuration bound from {@code app.tmdb.*}. */
@ConfigurationProperties(prefix = "app.tmdb")
public record TmdbProperties(
        String baseUrl,
        String apiKey,
        int connectTimeoutMs,
        int readTimeoutMs,
        CacheProperties cache
) {
    /** Per-cache TTL configuration. */
    public record CacheProperties(
            long collectionsTtlMinutes,
            long genresTtlHours,
            long discoverTtlMinutes,
            long detailsTtlMinutes,
            long searchTtlMinutes
    ) {
        public CacheProperties {
            if (collectionsTtlMinutes <= 0) collectionsTtlMinutes = 10;
            if (genresTtlHours <= 0) genresTtlHours = 24;
            if (discoverTtlMinutes <= 0) discoverTtlMinutes = 5;
            if (detailsTtlMinutes <= 0) detailsTtlMinutes = 15;
            if (searchTtlMinutes <= 0) searchTtlMinutes = 2;
        }
    }

    public TmdbProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://api.themoviedb.org/3";
        }
        if (connectTimeoutMs <= 0) {
            connectTimeoutMs = 3000;
        }
        if (readTimeoutMs <= 0) {
            readTimeoutMs = 5000;
        }
        if (cache == null) {
            cache = new CacheProperties(10, 24, 5, 15, 2);
        }
    }

    @Override
    public String toString() {
        // Redact apiKey so configuration logging never leaks secrets.
        return "TmdbProperties[baseUrl=" + baseUrl
                + ", apiKey=***"
                + ", connectTimeoutMs=" + connectTimeoutMs
                + ", readTimeoutMs=" + readTimeoutMs
                + ", cache=" + cache + "]";
    }
}
