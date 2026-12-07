package com.moviewebsite.api.movie.dto;

import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import java.util.Arrays;

/** Approved homepage movie collection identifiers mapped to TMDB endpoints. */
public enum CollectionType {
    TRENDING("trending", "/trending/movie/week"),
    POPULAR("popular", "/movie/popular"),
    TOP_RATED("top-rated", "/movie/top_rated"),
    UPCOMING("upcoming", "/movie/upcoming");

    private final String slug;
    private final String tmdbPath;

    CollectionType(String slug, String tmdbPath) {
        this.slug = slug;
        this.tmdbPath = tmdbPath;
    }

    public String slug() {
        return slug;
    }

    public String tmdbPath() {
        return tmdbPath;
    }

    public static CollectionType fromSlug(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidMovieRequestException("INVALID_COLLECTION", "Collection type is required");
        }
        String normalized = raw.trim().toLowerCase();
        return Arrays.stream(values())
                .filter(type -> type.slug.equals(normalized))
                .findFirst()
                .orElseThrow(() -> new InvalidMovieRequestException(
                        "INVALID_COLLECTION", "Unsupported movie collection: " + raw));
    }
}
