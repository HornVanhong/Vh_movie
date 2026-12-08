package com.moviewebsite.api.admin.service;

import java.util.Map;
import com.moviewebsite.api.catalogue.service.CatalogueService;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import com.moviewebsite.api.admin.dto.AdminSummaryDto;
import com.moviewebsite.api.review.domain.ReviewVisibility;
import com.moviewebsite.api.review.repository.ReviewRepository;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import com.moviewebsite.api.watchlist.repository.WatchlistRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Summary counts for the admin overview (FR-018); never calls TMDB. */
@Service
public class AdminDashboardService {

    private final UserRepository userRepository;
    private final ReviewRepository reviewRepository;
    private final WatchlistRepository watchlistRepository;
    private final CatalogueService catalogueService;

    public AdminDashboardService(
            UserRepository userRepository,
            ReviewRepository reviewRepository,
            WatchlistRepository watchlistRepository,
            CatalogueService catalogueService) {
        this.userRepository = userRepository;
        this.reviewRepository = reviewRepository;
        this.watchlistRepository = watchlistRepository;
        this.catalogueService = catalogueService;
    }

    /** REPEATABLE_READ gives every count the same PostgreSQL snapshot (SPEC-006 §2.9). */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AdminSummaryDto summary() {
        Map<CatalogueMovieStatus, Long> movies = catalogueService.countsByStatus();
        return new AdminSummaryDto(
                userRepository.count(),
                userRepository.countByStatus(UserStatus.ACTIVE),
                userRepository.countByStatus(UserStatus.SUSPENDED),
                userRepository.countByRole(UserRole.ADMIN),
                reviewRepository.count(),
                reviewRepository.countByVisibility(ReviewVisibility.VISIBLE),
                reviewRepository.countByVisibility(ReviewVisibility.HIDDEN),
                watchlistRepository.count(),
                watchlistRepository.countDistinctUsers(),
                movies.get(CatalogueMovieStatus.PUBLISHED),
                movies.get(CatalogueMovieStatus.DRAFT),
                movies.get(CatalogueMovieStatus.ARCHIVED),
                Instant.now());
    }
}
