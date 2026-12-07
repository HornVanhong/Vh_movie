package com.moviewebsite.api.common.dto;

import java.util.List;

/** Generic pagination wrapper for list endpoints. */
public record PagedResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {}
