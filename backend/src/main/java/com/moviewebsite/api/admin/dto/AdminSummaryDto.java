package com.moviewebsite.api.admin.dto;

import java.time.Instant;

/** Dashboard counts of application-owned data only (FR-018). */
public record AdminSummaryDto(
        long totalUsers,
        long activeUsers,
        long suspendedUsers,
        long adminUsers,
        long totalReviews,
        long visibleReviews,
        long hiddenReviews,
        long watchlistItems,
        long usersWithWatchlistItems,
        long publishedMovies,
        long draftMovies,
        long archivedMovies,
        Instant generatedAt) {}
