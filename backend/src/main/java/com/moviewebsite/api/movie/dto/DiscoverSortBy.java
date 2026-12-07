package com.moviewebsite.api.movie.dto;

import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import java.util.Arrays;

/** Allowlisted sort options for movie discovery filtering. */
public enum DiscoverSortBy {
    POPULARITY_DESC("popularity.desc"),
    VOTE_AVERAGE_DESC("vote_average.desc"),
    PRIMARY_RELEASE_DATE_DESC("primary_release_date.desc"),
    REVENUE_DESC("revenue.desc");

    private final String value;

    DiscoverSortBy(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static DiscoverSortBy fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return POPULARITY_DESC;
        }
        String normalized = raw.trim();
        return Arrays.stream(values())
                .filter(sort -> sort.value.equals(normalized))
                .findFirst()
                .orElseThrow(() -> new InvalidMovieRequestException(
                        "VALIDATION_ERROR", "Unsupported sortBy option: " + raw));
    }
}
