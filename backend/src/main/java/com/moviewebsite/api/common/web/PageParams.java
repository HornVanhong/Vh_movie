package com.moviewebsite.api.common.web;

import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import org.springframework.data.domain.PageRequest;

/** Validates 1-based admin paging ({@code page} 1–500, {@code size} 1–50) per SPEC-006 §2.10. */
public final class PageParams {

    public static final int MAX_PAGE = 500;
    public static final int MAX_SIZE = 50;

    private PageParams() {}

    /** Returns a zero-based {@link PageRequest}; throws {@code 400 VALIDATION_ERROR} when out of range. */
    public static PageRequest of(int page, int size) {
        if (page < 1 || page > MAX_PAGE) {
            throw new InvalidMovieRequestException("VALIDATION_ERROR", "page must be between 1 and " + MAX_PAGE);
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidMovieRequestException("VALIDATION_ERROR", "size must be between 1 and " + MAX_SIZE);
        }
        return PageRequest.of(page - 1, size);
    }
}
